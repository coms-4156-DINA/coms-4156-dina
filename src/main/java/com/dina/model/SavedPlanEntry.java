package com.dina.model;

/**
 * Represents a candidate plan saved for a specific client instance.
 */
public final class SavedPlanEntry {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Persisted client saved-plan DTO
    // -------------------------------------------------------------------------

    /** Owning client instance identifier. */
    private final String instanceId;

    /** Unique plan identifier within the client instance. */
    private final String planId;

    /** Target degree program identifier. */
    private final String programId;

    /** Optional catalog year. */
    private final Integer catalogYear;

    /** Persisted candidate plan contents. */
    private final CandidatePlan plan;

    /** ISO-8601 timestamp when saved or last updated. */
    private final String createdAt;

    /**
     * Constructs an immutable saved plan entry.
     *
     * @param instanceId owning client instance ID
     * @param planId plan identifier
     * @param programId degree program ID
     * @param catalogYear optional catalog year
     * @param plan candidate plan body
     * @param createdAt ISO-8601 timestamp
     */
    public SavedPlanEntry(
            final String instanceId,
            final String planId,
            final String programId,
            final Integer catalogYear,
            final CandidatePlan plan,
            final String createdAt
    ) {
        this.instanceId = instanceId;
        this.planId = planId;
        this.programId = programId;
        this.catalogYear = catalogYear;
        this.plan = SavedPlanRequest.copyPlan(plan);
        this.createdAt = createdAt;
    }

    /**
     * Gets owning client instance ID.
     *
     * @return client instance ID
     */
    public String getInstanceId() {
        return instanceId;
    }

    /**
     * Gets plan ID.
     *
     * @return plan ID
     */
    public String getPlanId() {
        return planId;
    }

    /**
     * Gets degree program ID.
     *
     * @return program ID
     */
    public String getProgramId() {
        return programId;
    }

    /**
     * Gets optional catalog year.
     *
     * @return catalog year or null
     */
    public Integer getCatalogYear() {
        return catalogYear;
    }

    /**
     * Gets a defensive copy of the saved candidate plan.
     *
     * @return candidate plan copy
     */
    public CandidatePlan getPlan() {
        return SavedPlanRequest.copyPlan(plan);
    }

    /**
     * Gets saved timestamp string.
     *
     * @return ISO-8601 timestamp
     */
    public String getCreatedAt() {
        return createdAt;
    }
}
