package com.dina.controller;

import com.dina.config.ClientInstanceInterceptor;
import com.dina.model.ClientInstanceSummary;
import com.dina.model.SavedPlanEntry;
import com.dina.model.SavedPlanRequest;
import com.dina.repository.ClientTrackingRepository;
import com.dina.repository.CourseRepository;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes multi-instance client activity and client-scoped saved-plan
 * persistence endpoints backed by {@link ClientTrackingRepository}.
 */
@RestController
public final class ClientWorkspaceController {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Scoped client workspace endpoints
    // -------------------------------------------------------------------------

    /** Default number of recent requests included in activity summary. */
    private static final int DEFAULT_HISTORY_LIMIT = 20;

    /** Repository tracking client instance metadata and saved plans. */
    private final ClientTrackingRepository clientTrackingRepository;

    /** Repository validating target degree program references. */
    private final CourseRepository courseRepository;

    /**
     * Constructs controller with tracking and catalog repositories.
     *
     * @param clientTrackingRepository client instance tracking store
     * @param courseRepository academic catalog repository
     */
    @SuppressFBWarnings(
            value = "EI_EXPOSE_REP2",
            justification = "Spring-managed singleton repository dependencies"
    )
    public ClientWorkspaceController(
            final ClientTrackingRepository clientTrackingRepository,
            final CourseRepository courseRepository
    ) {
        this.clientTrackingRepository = clientTrackingRepository;
        this.courseRepository = courseRepository;
    }

    /**
     * Lists all tracked client instances ordered by most recent contact.
     *
     * @return list of client instance summaries
     */
    @GetMapping("/clients")
    public ResponseEntity<List<ClientInstanceSummary>> listClients() {
        return ResponseEntity.ok(
                clientTrackingRepository.listClientInstances());
    }

    /**
     * Retrieves tracked activity for the calling client instance.
     *
     * @param request HTTP servlet request carrying instance identity
     * @param limit optional max recent request entries (default: 20)
     * @return summary for the calling instance, or 400 if limit invalid
     */
    @GetMapping("/clients/me")
    public ResponseEntity<ClientInstanceSummary> getMyClientActivity(
            final HttpServletRequest request,
            @RequestParam(required = false) final Integer limit
    ) {
        final int effectiveLimit = limit == null
                ? DEFAULT_HISTORY_LIMIT : limit;
        if (effectiveLimit <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        final String instanceId =
                ClientInstanceInterceptor.resolveInstanceId(request);
        final Optional<ClientInstanceSummary> summary =
                clientTrackingRepository.getClientActivity(
                        instanceId, effectiveLimit);
        return summary.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(
                        HttpStatus.NOT_FOUND).build());
    }

    /**
     * Retrieves tracked activity for a specific client instance ID.
     *
     * @param instanceId target client instance identifier
     * @param limit optional max recent request entries (default: 20)
     * @return summary for the specified instance, or 400/404
     */
    @GetMapping("/clients/{instanceId}")
    public ResponseEntity<ClientInstanceSummary> getClientById(
            @PathVariable final String instanceId,
            @RequestParam(required = false) final Integer limit
    ) {
        if (instanceId == null || instanceId.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        final int effectiveLimit = limit == null
                ? DEFAULT_HISTORY_LIMIT : limit;
        if (effectiveLimit <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        return clientTrackingRepository
                .getClientActivity(instanceId.trim(), effectiveLimit)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(
                        HttpStatus.NOT_FOUND).build());
    }

    /**
     * Saves or updates a candidate plan scoped to the calling client instance.
     *
     * @param servletRequest HTTP request carrying instance identity
     * @param body saved-plan payload
     * @return persisted saved-plan entry (201), 400 if invalid, or 404
     */
    @PostMapping("/plans/saved")
    public ResponseEntity<SavedPlanEntry> savePlanForClient(
            final HttpServletRequest servletRequest,
            @RequestBody final SavedPlanRequest body
    ) {
        if (body == null
                || body.getProgramId() == null
                || body.getProgramId().isBlank()
                || body.getPlan() == null
                || body.getPlan().getPlanId() == null
                || body.getPlan().getPlanId().isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        if (body.getCatalogYear() != null && body.getCatalogYear() <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        if (courseRepository.findProgramById(
                body.getProgramId(), body.getCatalogYear()).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        final String instanceId =
                ClientInstanceInterceptor.resolveInstanceId(servletRequest);
        final SavedPlanEntry saved =
                clientTrackingRepository.savePlan(instanceId, body);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    /**
     * Lists saved candidate plans belonging to the calling client instance.
     *
     * @param servletRequest HTTP request carrying instance identity
     * @return list of saved plans isolated to the calling client instance
     */
    @GetMapping("/plans/saved")
    public ResponseEntity<List<SavedPlanEntry>> listSavedPlans(
            final HttpServletRequest servletRequest
    ) {
        final String instanceId =
                ClientInstanceInterceptor.resolveInstanceId(servletRequest);
        return ResponseEntity.ok(
                clientTrackingRepository.getSavedPlans(instanceId));
    }

    /**
     * Deletes a saved plan belonging to the calling client instance.
     *
     * @param servletRequest HTTP request carrying instance identity
     * @param planId plan identifier to remove
     * @return 204 No Content if removed, or 404 Not Found
     */
    @DeleteMapping("/plans/saved/{planId}")
    public ResponseEntity<Void> deleteSavedPlan(
            final HttpServletRequest servletRequest,
            @PathVariable final String planId
    ) {
        if (planId == null || planId.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        final String instanceId =
                ClientInstanceInterceptor.resolveInstanceId(servletRequest);
        final boolean removed = clientTrackingRepository.deleteSavedPlan(
                instanceId, planId.trim());
        return removed
                ? ResponseEntity.noContent().build()
                : ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }
}
