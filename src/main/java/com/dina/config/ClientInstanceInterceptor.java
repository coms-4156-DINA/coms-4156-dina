package com.dina.config;

import com.dina.repository.ClientTrackingRepository;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Resolves and tracks distinct simultaneous client instances using the
 * {@code X-Client-Instance-Id} header (falling back to client origin host).
 */
@Component
public final class ClientInstanceInterceptor implements HandlerInterceptor {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Multi-instance client tracking
    // -------------------------------------------------------------------------

    /** HTTP header identifying a distinct client process or session. */
    public static final String HEADER_CLIENT_INSTANCE_ID =
            "X-Client-Instance-Id";

    /** Optional human-readable client name header. */
    public static final String HEADER_CLIENT_NAME = "X-Client-Name";

    /** Request attribute storing the resolved client instance ID. */
    public static final String ATTR_CLIENT_INSTANCE_ID =
            "dina.clientInstanceId";

    /** Forwarded-for header set by Cloud Run / reverse proxies. */
    private static final String HEADER_FORWARDED_FOR = "X-Forwarded-For";

    /** Optional tracking repository provider (absent in sliced MVC tests). */
    private final ObjectProvider<ClientTrackingRepository> repositoryProvider;

    /**
     * Constructs interceptor with lazy repository provider.
     *
     * @param repositoryProvider provider resolving client tracking store
     */
    @SuppressFBWarnings(
            value = "EI_EXPOSE_REP2",
            justification = "Spring ObjectProvider singleton dependency"
    )
    public ClientInstanceInterceptor(
            final ObjectProvider<ClientTrackingRepository> repositoryProvider
    ) {
        this.repositoryProvider = repositoryProvider;
    }

    /**
     * Resolves an explicit or fallback client instance ID for a request.
     *
     * @param request incoming HTTP servlet request
     * @return non-blank client instance ID
     */
    public static String resolveInstanceId(final HttpServletRequest request) {
        final String explicit = request.getHeader(HEADER_CLIENT_INSTANCE_ID);
        if (explicit != null && !explicit.isBlank()) {
            return explicit.trim();
        }
        return "anon-" + resolveClientHost(request);
    }

    /**
     * Resolves remote client host, respecting {@code X-Forwarded-For}.
     *
     * @param request incoming HTTP servlet request
     * @return sanitized host string
     */
    public static String resolveClientHost(final HttpServletRequest request) {
        final String forwarded = request.getHeader(HEADER_FORWARDED_FOR);
        if (forwarded != null && !forwarded.isBlank()) {
            final int comma = forwarded.indexOf(',');
            final String first = comma >= 0
                    ? forwarded.substring(0, comma) : forwarded;
            if (!first.isBlank()) {
                return first.trim();
            }
        }
        final String remote = request.getRemoteAddr();
        return (remote == null || remote.isBlank()) ? "unknown" : remote;
    }

    @Override
    public boolean preHandle(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Object handler
    ) {
        final String instanceId = resolveInstanceId(request);
        final String clientName = request.getHeader(HEADER_CLIENT_NAME);
        final String clientHost = resolveClientHost(request);
        request.setAttribute(ATTR_CLIENT_INSTANCE_ID, instanceId);
        response.setHeader(HEADER_CLIENT_INSTANCE_ID, instanceId);

        final ClientTrackingRepository repo =
                repositoryProvider.getIfAvailable();
        if (repo != null) {
            repo.touchClient(instanceId, clientName, clientHost);
        }
        return true;
    }

    @Override
    public void afterCompletion(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Object handler,
            final Exception ex
    ) {
        final ClientTrackingRepository repo =
                repositoryProvider.getIfAvailable();
        if (repo == null) {
            return;
        }
        final Object attr = request.getAttribute(ATTR_CLIENT_INSTANCE_ID);
        final String instanceId = attr != null
                ? attr.toString() : resolveInstanceId(request);
        final String clientName = request.getHeader(HEADER_CLIENT_NAME);
        final String clientHost = resolveClientHost(request);
        repo.recordRequest(
                instanceId,
                clientName,
                clientHost,
                request.getMethod(),
                request.getRequestURI(),
                response.getStatus());
    }
}
