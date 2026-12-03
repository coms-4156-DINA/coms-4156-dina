package com.dina.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Response payload for Operation 4 ({@code POST /plans/generate}), returning
 * valid candidate plans in {@link CandidatePlan} / {@link PlanSemester} format
 * for direct interoperability with Operation 5 ({@code POST /plans/compare}),
 * along with explanations for any unsatisfied constraints or limitations.
 */
public final class PlanGenerationResult {

    /** Target degree program identifier. */
    private String programId;

    /** Applied catalog year. */
    private int catalogYear;

    /** True if at least one plan satisfies all required courses and credits. */
    private boolean degreeCompletable;

    /** Valid semester-by-semester candidate plans. */
    private List<CandidatePlan> plans = new ArrayList<>();

    /** Required course IDs that could not be scheduled in any plan. */
    private List<String> remainingUnscheduledCourses = new ArrayList<>();

    /** Explanations of constraints that could not be satisfied. */
    private List<String> unsatisfiedConstraints = new ArrayList<>();

    /** Additional planning notes and catalog limitations. */
    private List<String> limitations = new ArrayList<>();

    /** Default constructor for JSON deserialization. */
    public PlanGenerationResult() {
    }

    /**
     * Constructs a PlanGenerationResult.
     *
     * @param programId resolved program ID
     * @param catalogYear applied catalog year
     * @param degreeCompletable whether degree requirements are fully met
     * @param plans generated valid candidate plans
     * @param remainingUnscheduledCourses unscheduled required courses
     * @param unsatisfiedConstraints unsatisfied constraint explanations
     * @param limitations planning limitations and notes
     */
    public PlanGenerationResult(
            final String programId,
            final int catalogYear,
            final boolean degreeCompletable,
            final List<CandidatePlan> plans,
            final List<String> remainingUnscheduledCourses,
            final List<String> unsatisfiedConstraints,
            final List<String> limitations
    ) {
        this.programId = programId;
        this.catalogYear = catalogYear;
        this.degreeCompletable = degreeCompletable;
        setPlans(plans);
        setRemainingUnscheduledCourses(remainingUnscheduledCourses);
        setUnsatisfiedConstraints(unsatisfiedConstraints);
        setLimitations(limitations);
    }

    /**
     * Gets program ID.
     *
     * @return program ID
     */
    public String getProgramId() {
        return programId;
    }

    /**
     * Sets program ID.
     *
     * @param programId program ID
     */
    public void setProgramId(final String programId) {
        this.programId = programId;
    }

    /**
     * Gets applied catalog year.
     *
     * @return catalog year
     */
    public int getCatalogYear() {
        return catalogYear;
    }

    /**
     * Sets applied catalog year.
     *
     * @param catalogYear catalog year
     */
    public void setCatalogYear(final int catalogYear) {
        this.catalogYear = catalogYear;
    }

    /**
     * Checks whether at least one plan completes the degree.
     *
     * @return true if degree is completable under generated plans
     */
    public boolean isDegreeCompletable() {
        return degreeCompletable;
    }

    /**
     * Sets degree completability flag.
     *
     * @param degreeCompletable true if degree can be completed
     */
    public void setDegreeCompletable(final boolean degreeCompletable) {
        this.degreeCompletable = degreeCompletable;
    }

    /**
     * Gets generated candidate plans.
     *
     * @return unmodifiable list of candidate plans
     */
    public List<CandidatePlan> getPlans() {
        return Collections.unmodifiableList(plans);
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Defensive-copy collection setters
    // -------------------------------------------------------------------------

    /**
     * Sets generated candidate plans.
     *
     * @param plans candidate plans
     */
    public void setPlans(final List<CandidatePlan> plans) {
        this.plans = (plans == null)
                ? new ArrayList<>() : new ArrayList<>(plans);
    }

    /**
     * Gets required course IDs left unscheduled.
     *
     * @return unmodifiable list of unscheduled required course IDs
     */
    public List<String> getRemainingUnscheduledCourses() {
        return Collections.unmodifiableList(remainingUnscheduledCourses);
    }

    /**
     * Sets required course IDs left unscheduled.
     *
     * @param remainingUnscheduledCourses unscheduled required course IDs
     */
    public void setRemainingUnscheduledCourses(
            final List<String> remainingUnscheduledCourses
    ) {
        this.remainingUnscheduledCourses =
                (remainingUnscheduledCourses == null)
                        ? new ArrayList<>()
                        : new ArrayList<>(remainingUnscheduledCourses);
    }

    /**
     * Gets explanations for unsatisfied constraints.
     *
     * @return unmodifiable list of unsatisfied constraint descriptions
     */
    public List<String> getUnsatisfiedConstraints() {
        return Collections.unmodifiableList(unsatisfiedConstraints);
    }

    /**
     * Sets explanations for unsatisfied constraints.
     *
     * @param unsatisfiedConstraints unsatisfied constraint descriptions
     */
    public void setUnsatisfiedConstraints(
            final List<String> unsatisfiedConstraints
    ) {
        this.unsatisfiedConstraints = (unsatisfiedConstraints == null)
                ? new ArrayList<>() : new ArrayList<>(unsatisfiedConstraints);
    }

    /**
     * Gets planning limitations and informational notes.
     *
     * @return unmodifiable list of limitation messages
     */
    public List<String> getLimitations() {
        return Collections.unmodifiableList(limitations);
    }

    /**
     * Sets planning limitations and informational notes.
     *
     * @param limitations limitation messages
     */
    public void setLimitations(final List<String> limitations) {
        this.limitations = (limitations == null)
                ? new ArrayList<>() : new ArrayList<>(limitations);
    }
}
