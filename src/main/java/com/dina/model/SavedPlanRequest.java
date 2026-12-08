package com.dina.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Request payload for saving a candidate plan scoped to a client instance.
 */
public final class SavedPlanRequest {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Scoped saved-plan request DTO
    // -------------------------------------------------------------------------

    /** Target degree program identifier. */
    private String programId;

    /** Optional catalog year of program rules. */
    private Integer catalogYear;

    /** Candidate plan payload to persist. */
    private CandidatePlan plan;

    /** Default constructor for JSON deserialization. */
    public SavedPlanRequest() {
    }

    /**
     * Constructs a saved-plan request.
     *
     * @param programId degree program ID
     * @param catalogYear optional catalog year
     * @param plan candidate plan definition
     */
    public SavedPlanRequest(
            final String programId,
            final Integer catalogYear,
            final CandidatePlan plan
    ) {
        this.programId = programId;
        this.catalogYear = catalogYear;
        this.plan = copyPlan(plan);
    }

    /**
     * Gets program ID.
     *
     * @return degree program ID
     */
    public String getProgramId() {
        return programId;
    }

    /**
     * Sets program ID.
     *
     * @param programId degree program ID
     */
    public void setProgramId(final String programId) {
        this.programId = programId;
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
     * Sets optional catalog year.
     *
     * @param catalogYear catalog year or null
     */
    public void setCatalogYear(final Integer catalogYear) {
        this.catalogYear = catalogYear;
    }

    /**
     * Gets a defensive copy of the candidate plan.
     *
     * @return candidate plan copy or null
     */
    public CandidatePlan getPlan() {
        return copyPlan(plan);
    }

    /**
     * Sets a defensive copy of the candidate plan.
     *
     * @param plan candidate plan
     */
    public void setPlan(final CandidatePlan plan) {
        this.plan = copyPlan(plan);
    }

    /**
     * Deep-copies a CandidatePlan to preserve internal encapsulation.
     *
     * @param source candidate plan to clone
     * @return cloned plan or null if source is null
     */
    public static CandidatePlan copyPlan(final CandidatePlan source) {
        if (source == null) {
            return null;
        }
        final List<PlanSemester> semesters = new ArrayList<>();
        for (final PlanSemester sem : source.getSemesters()) {
            if (sem != null) {
                semesters.add(new PlanSemester(
                        sem.getTerm(), sem.getCourseIds()));
            }
        }
        return new CandidatePlan(source.getPlanId(), semesters);
    }
}
