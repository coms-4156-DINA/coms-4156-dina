package com.dina.repository;

import com.dina.model.ClientInstanceSummary;
import com.dina.model.SavedPlanEntry;
import com.dina.model.SavedPlanRequest;
import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for multi-instance client tracking and scoped saved
 * degree plans.
 */
public interface ClientTrackingRepository {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Multi-instance tracking contract
    // -------------------------------------------------------------------------

    /**
     * Registers or updates presence metadata for a client instance.
     *
     * @param instanceId unique client instance identifier
     * @param clientName optional client label
     * @param clientHost resolved client IP or host string
     */
    void touchClient(
            String instanceId,
            String clientName,
            String clientHost
    );

    /**
     * Records a completed HTTP request scoped to a client instance.
     *
     * @param instanceId client instance identifier
     * @param clientName optional client label
     * @param clientHost resolved client IP or host string
     * @param method HTTP verb
     * @param endpoint request path
     * @param statusCode HTTP status returned
     */
    void recordRequest(
            String instanceId,
            String clientName,
            String clientHost,
            String method,
            String endpoint,
            int statusCode
    );

    /**
     * Retrieves summary and recent requests for one client instance.
     *
     * @param instanceId client instance identifier
     * @param limit maximum number of recent request rows to include
     * @return optional summary if instance has been observed
     */
    Optional<ClientInstanceSummary> getClientActivity(
            String instanceId,
            int limit
    );

    /**
     * Lists all tracked client instances ordered by most recently active.
     *
     * @return list of client instance summaries
     */
    List<ClientInstanceSummary> listClientInstances();

    /**
     * Saves or updates a candidate plan scoped to a client instance.
     *
     * @param instanceId owning client instance identifier
     * @param request saved plan request payload
     * @return persisted saved plan entry
     */
    SavedPlanEntry savePlan(String instanceId, SavedPlanRequest request);

    /**
     * Lists saved candidate plans belonging only to the given instance.
     *
     * @param instanceId owning client instance identifier
     * @return list of saved plan entries for this instance
     */
    List<SavedPlanEntry> getSavedPlans(String instanceId);

    /**
     * Deletes a saved plan belonging to the given client instance.
     *
     * @param instanceId owning client instance identifier
     * @param planId plan identifier to delete
     * @return true if a matching plan was removed for that instance
     */
    boolean deleteSavedPlan(String instanceId, String planId);
}
