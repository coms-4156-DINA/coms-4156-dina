package com.dina.config;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers web MVC interceptors for multi-instance client tracking.
 */
@Configuration(proxyBeanMethods = false)
public final class ClientWebConfig implements WebMvcConfigurer {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] WebMvc interceptor registration
    // -------------------------------------------------------------------------

    /** Interceptor recording client instance identity and request audit logs.*/
    private final ClientInstanceInterceptor interceptor;

    /**
     * Constructs WebMvc configuration with client-tracking interceptor.
     *
     * @param interceptor client instance tracking interceptor
     */
    @SuppressFBWarnings(
            value = "EI_EXPOSE_REP2",
            justification = "Spring-managed singleton interceptor"
    )
    public ClientWebConfig(final ClientInstanceInterceptor interceptor) {
        this.interceptor = interceptor;
    }

    @Override
    public void addInterceptors(final InterceptorRegistry registry) {
        registry.addInterceptor(interceptor);
    }
}
