package com.dina.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Request payload for generating valid multi-semester degree completion
 * plans (Operation 4: {@code POST /plans/generation}).
 */
public final class PlanGenerationRequest {

    /** Target degree program identifier (e.g., CS_BS, CS_MS). */
    private String programId;

    /** Optional catalog year; defaults to newest applicable version. */
    private Integer catalogYear;

    /** Optional inline degree requirements overriding stored program rules. */
    private DegreeProgram degreeRequirements;

    /** Student's completed course records. */
    private List<CompletedCourse> completedCourses = new ArrayList<>();

    /** Course IDs currently in progress before the first planned term. */
    private List<String> inProgressCourses = new ArrayList<>();

    /** Number of future semesters remaining to plan. */
    private Integer semestersRemaining;

    /** First future term to plan (e.g., FALL2026); defaults to FALL2026. */
    private String startTerm;

    /** Optional minimum target credits per semester. */
    private Integer minCreditsPerSemester;

    /** Optional maximum target credits per semester (up to 18). */
    private Integer maxCreditsPerSemester;

    /** Optional ordered list of preferred department codes. */
    private List<String> preferredDepartments = new ArrayList<>();

    /** Optional course load preference: LIGHT, BALANCED, or HEAVY. */
    private String courseLoad;

    /** Optional course IDs to exclude from generated schedules. */
    private List<String> excludedCourses = new ArrayList<>();

    /** Whether SUMMER terms are included when advancing semesters. */
    private boolean includeSummer;

    /** Maximum number of distinct candidate plans to return (1-5). */
    private Integer maxPlans;

    /** Default constructor for JSON deserialization. */
    public PlanGenerationRequest() {
    }

    /**
     * Constructs a PlanGenerationRequest with core planning inputs.
     *
     * @param programId target degree program ID
     * @param completedCourses completed course history
     * @param semestersRemaining number of remaining semesters to schedule
     * @param startTerm first term to schedule (nullable)
     */
    public PlanGenerationRequest(
            final String programId,
            final List<CompletedCourse> completedCourses,
            final Integer semestersRemaining,
            final String startTerm
    ) {
        this.programId = programId;
        setCompletedCourses(completedCourses);
        this.semestersRemaining = semestersRemaining;
        this.startTerm = startTerm;
    }

    /**
     * Gets target degree program ID.
     *
     * @return program ID
     */
    public String getProgramId() {
        return programId;
    }

    /**
     * Sets target degree program ID.
     *
     * @param programId program ID
     */
    public void setProgramId(final String programId) {
        this.programId = programId;
    }

    /**
     * Gets optional catalog year.
     *
     * @return catalog year
     */
    public Integer getCatalogYear() {
        return catalogYear;
    }

    /**
     * Sets optional catalog year.
     *
     * @param catalogYear catalog year
     */
    public void setCatalogYear(final Integer catalogYear) {
        this.catalogYear = catalogYear;
    }

    /**
     * Gets a defensive copy of optional inline degree requirements.
     *
     * @return degree requirements copy, or null if not supplied
     */
    public DegreeProgram getDegreeRequirements() {
        return copyDegreeProgram(degreeRequirements);
    }

    /**
     * Sets optional inline degree requirements using a defensive copy.
     *
     * @param degreeRequirements inline degree requirements
     */
    public void setDegreeRequirements(
            final DegreeProgram degreeRequirements
    ) {
        this.degreeRequirements = copyDegreeProgram(degreeRequirements);
    }

    /**
     * Gets completed course records.
     *
     * @return unmodifiable list of completed courses
     */
    public List<CompletedCourse> getCompletedCourses() {
        return Collections.unmodifiableList(completedCourses);
    }

    /**
     * Sets completed course records.
     *
     * @param completedCourses completed courses
     */
    public void setCompletedCourses(
            final List<CompletedCourse> completedCourses
    ) {
        this.completedCourses = (completedCourses == null)
                ? new ArrayList<>() : new ArrayList<>(completedCourses);
    }

    /**
     * Gets in-progress course IDs.
     *
     * @return unmodifiable list of in-progress course IDs
     */
    public List<String> getInProgressCourses() {
        return Collections.unmodifiableList(inProgressCourses);
    }

    /**
     * Sets in-progress course IDs.
     *
     * @param inProgressCourses in-progress course IDs
     */
    public void setInProgressCourses(final List<String> inProgressCourses) {
        this.inProgressCourses = (inProgressCourses == null)
                ? new ArrayList<>() : new ArrayList<>(inProgressCourses);
    }

    /**
     * Gets number of semesters remaining to schedule.
     *
     * @return semesters remaining
     */
    public Integer getSemestersRemaining() {
        return semestersRemaining;
    }

    /**
     * Sets number of semesters remaining to schedule.
     *
     * @param semestersRemaining semesters remaining
     */
    public void setSemestersRemaining(final Integer semestersRemaining) {
        this.semestersRemaining = semestersRemaining;
    }

    /**
     * Gets the first term to schedule.
     *
     * @return start term
     */
    public String getStartTerm() {
        return startTerm;
    }

    /**
     * Sets the first term to schedule.
     *
     * @param startTerm start term
     */
    public void setStartTerm(final String startTerm) {
        this.startTerm = startTerm;
    }

    /**
     * Gets minimum target credits per semester.
     *
     * @return minimum credits per semester
     */
    public Integer getMinCreditsPerSemester() {
        return minCreditsPerSemester;
    }

    /**
     * Sets minimum target credits per semester.
     *
     * @param minCreditsPerSemester minimum credits per semester
     */
    public void setMinCreditsPerSemester(
            final Integer minCreditsPerSemester
    ) {
        this.minCreditsPerSemester = minCreditsPerSemester;
    }

    /**
     * Gets maximum target credits per semester.
     *
     * @return maximum credits per semester
     */
    public Integer getMaxCreditsPerSemester() {
        return maxCreditsPerSemester;
    }

    /**
     * Sets maximum target credits per semester.
     *
     * @param maxCreditsPerSemester maximum credits per semester
     */
    public void setMaxCreditsPerSemester(
            final Integer maxCreditsPerSemester
    ) {
        this.maxCreditsPerSemester = maxCreditsPerSemester;
    }

    /**
     * Gets preferred department codes.
     *
     * @return unmodifiable list of preferred department codes
     */
    public List<String> getPreferredDepartments() {
        return Collections.unmodifiableList(preferredDepartments);
    }

    /**
     * Sets preferred department codes.
     *
     * @param preferredDepartments preferred department codes
     */
    public void setPreferredDepartments(
            final List<String> preferredDepartments
    ) {
        this.preferredDepartments = (preferredDepartments == null)
                ? new ArrayList<>() : new ArrayList<>(preferredDepartments);
    }

    /**
     * Gets course load preference.
     *
     * @return course load preference (LIGHT, BALANCED, HEAVY)
     */
    public String getCourseLoad() {
        return courseLoad;
    }

    /**
     * Sets course load preference.
     *
     * @param courseLoad course load preference
     */
    public void setCourseLoad(final String courseLoad) {
        this.courseLoad = courseLoad;
    }

    /**
     * Gets excluded course IDs.
     *
     * @return unmodifiable list of excluded course IDs
     */
    public List<String> getExcludedCourses() {
        return Collections.unmodifiableList(excludedCourses);
    }

    /**
     * Sets excluded course IDs.
     *
     * @param excludedCourses excluded course IDs
     */
    public void setExcludedCourses(final List<String> excludedCourses) {
        this.excludedCourses = (excludedCourses == null)
                ? new ArrayList<>() : new ArrayList<>(excludedCourses);
    }

    /**
     * Checks whether summer terms are included in semester progression.
     *
     * @return true if summer terms are scheduled
     */
    public boolean isIncludeSummer() {
        return includeSummer;
    }

    /**
     * Sets whether summer terms are included in semester progression.
     *
     * @param includeSummer true to include summer terms
     */
    public void setIncludeSummer(final boolean includeSummer) {
        this.includeSummer = includeSummer;
    }

    /**
     * Gets maximum number of candidate plans requested.
     *
     * @return maximum candidate plans
     */
    public Integer getMaxPlans() {
        return maxPlans;
    }

    /**
     * Sets maximum number of candidate plans requested.
     *
     * @param maxPlans maximum candidate plans
     */
    public void setMaxPlans(final Integer maxPlans) {
        this.maxPlans = maxPlans;
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Fluent builder helper methods
    // -------------------------------------------------------------------------

    /**
     * Sets catalog year fluently and returns this request.
     *
     * @param year catalog year
     * @return this request instance
     */
    public PlanGenerationRequest withCatalogYear(final Integer year) {
        setCatalogYear(year);
        return this;
    }

    /**
     * Sets inline degree requirements fluently and returns this request.
     *
     * @param requirements inline degree requirements
     * @return this request instance
     */
    public PlanGenerationRequest withDegreeRequirements(
            final DegreeProgram requirements
    ) {
        setDegreeRequirements(requirements);
        return this;
    }

    /**
     * Sets in-progress courses fluently and returns this request.
     *
     * @param courses in-progress course IDs
     * @return this request instance
     */
    public PlanGenerationRequest withInProgressCourses(
            final List<String> courses
    ) {
        setInProgressCourses(courses);
        return this;
    }

    /**
     * Sets start term fluently and returns this request.
     *
     * @param term first academic term to schedule
     * @return this request instance
     */
    public PlanGenerationRequest withStartTerm(final String term) {
        setStartTerm(term);
        return this;
    }

    /**
     * Sets semester credit bounds fluently and returns this request.
     *
     * @param minCredits minimum credits per semester
     * @param maxCredits maximum credits per semester
     * @return this request instance
     */
    public PlanGenerationRequest withCreditRange(
            final Integer minCredits,
            final Integer maxCredits
    ) {
        setMinCreditsPerSemester(minCredits);
        setMaxCreditsPerSemester(maxCredits);
        return this;
    }

    /**
     * Sets preferred departments fluently and returns this request.
     *
     * @param departments preferred department codes
     * @return this request instance
     */
    public PlanGenerationRequest withPreferredDepartments(
            final List<String> departments
    ) {
        setPreferredDepartments(departments);
        return this;
    }

    /**
     * Sets course load preference fluently and returns this request.
     *
     * @param load course load profile (LIGHT, BALANCED, HEAVY)
     * @return this request instance
     */
    public PlanGenerationRequest withCourseLoad(final String load) {
        setCourseLoad(load);
        return this;
    }

    /**
     * Sets excluded courses fluently and returns this request.
     *
     * @param excluded excluded course IDs
     * @return this request instance
     */
    public PlanGenerationRequest withExcludedCourses(
            final List<String> excluded
    ) {
        setExcludedCourses(excluded);
        return this;
    }

    /**
     * Sets summer inclusion fluently and returns this request.
     *
     * @param summer true to include summer semesters
     * @return this request instance
     */
    public PlanGenerationRequest withIncludeSummer(final boolean summer) {
        setIncludeSummer(summer);
        return this;
    }

    /**
     * Sets max plans fluently and returns this request.
     *
     * @param limit maximum number of candidate plans
     * @return this request instance
     */
    public PlanGenerationRequest withMaxPlans(final Integer limit) {
        setMaxPlans(limit);
        return this;
    }

    private static DegreeProgram copyDegreeProgram(
            final DegreeProgram source
    ) {
        if (source == null) {
            return null;
        }
        return new DegreeProgram(
                source.getProgramId(),
                source.getProgramName(),
                source.getCatalogYear(),
                source.getTotalCreditsRequired(),
                source.getRequiredCourseIds(),
                source.getElectiveCourseIds(),
                source.getMinPassingGrade()
        );
    }
}
