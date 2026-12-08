package com.dina.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import org.junit.jupiter.api.Test;

/**
 * Unit tests verifying domain model methods, equals, and hashCode.
 */
public final class ModelTest {

    /**
     * Tests Course equals, hashCode, getters, and setters.
     */
    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Automated model branch & equality tests
    // -------------------------------------------------------------------------
    @Test
    public void testCourseModel() {
        final Course c1 = new Course(
                "COMSW4156", "COMS", 4156, "ASE", 3, null
        );
        final Course c2 = new Course(
                "COMSW4156", "COMS", 4156, "ASE", 3,
                Collections.emptyList()
        );
        final Course c3 = new Course(
                "COMSW3157", "COMS", 3157, "AP", 4, null
        );

        assertEquals(c1, c1);
        assertEquals(c1, c2);
        assertNotEquals(c1, c3);
        assertNotEquals(c1, null);
        assertNotEquals(c1, "DifferentType");
        assertEquals(c1.hashCode(), c2.hashCode());

        c1.setCourseId("COMSW4156");
        c1.setDepartment("COMS");
        c1.setCourseNumber(4156);
        c1.setTitle("ASE");
        c1.setCredits(3);
        c1.setPrerequisites(null);
        c1.setSemestersOffered(null);
        c1.setMeetingTimes(null);
        c1.setMinPassingGrade("C-");
        c1.setDescription("Desc");

        assertEquals("COMSW4156", c1.getCourseId());
        assertEquals("COMS", c1.getDepartment());
        assertEquals(4156, c1.getCourseNumber());
        assertEquals("ASE", c1.getTitle());
        assertEquals(3, c1.getCredits());
        assertEquals("C-", c1.getMinPassingGrade());
        assertEquals("Desc", c1.getDescription());
        assertTrue(c1.getPrerequisites().isEmpty());
        assertTrue(c1.getSemestersOffered().isEmpty());
        assertTrue(c1.getMeetingTimes().isEmpty());
    }

    /**
     * Tests CompletedCourse equals, hashCode, and accessors.
     */
    @Test
    public void testCompletedCourseModel() {
        final CompletedCourse cc1 = new CompletedCourse(
                "COMSW1004", "FALL2025", "A", 3);
        final CompletedCourse cc2 = new CompletedCourse(
                "COMSW1004", "FALL2025", "A", 3);
        final CompletedCourse cc3 = new CompletedCourse(
                "COMSW3134", "SPRING2026", "B+", 3);

        assertEquals(cc1, cc1);
        assertEquals(cc1, cc2);
        assertNotEquals(cc1, cc3);
        assertNotEquals(cc1, null);
        assertNotEquals(cc1, "Object");
        assertEquals(cc1.hashCode(), cc2.hashCode());

        cc1.setCourseId("COMSW1004");
        cc1.setTerm("FALL2025");
        cc1.setGrade("A");
        cc1.setCredits(3);

        assertEquals("COMSW1004", cc1.getCourseId());
        assertEquals("FALL2025", cc1.getTerm());
        assertEquals("A", cc1.getGrade());
        assertEquals(3, cc1.getCredits());
    }

    /**
     * Tests ValidationIssue equals, hashCode, and getters.
     */
    @Test
    public void testValidationIssueModel() {
        final ValidationIssue vi1 = new ValidationIssue(
                "CONFLICT", "COMSW4156", "COMSW1004", "Collision");
        final ValidationIssue vi2 = new ValidationIssue(
                "CONFLICT", "COMSW4156", "COMSW1004", "Collision");
        final ValidationIssue vi3 = new ValidationIssue(
                "UNKNOWN", "COMSW9999", null, "Not found");

        assertEquals(vi1, vi1);
        assertEquals(vi1, vi2);
        assertNotEquals(vi1, vi3);
        assertNotEquals(vi1, null);
        assertNotEquals(vi1, 123);
        assertEquals(vi1.hashCode(), vi2.hashCode());

        vi1.setType("CONFLICT");
        vi1.setCourseId("COMSW4156");
        vi1.setConflictingCourseId("COMSW1004");
        vi1.setMessage("Collision");

        assertEquals("CONFLICT", vi1.getType());
        assertEquals("COMSW4156", vi1.getCourseId());
        assertEquals("COMSW1004", vi1.getConflictingCourseId());
        assertEquals("Collision", vi1.getMessage());
    }

    /**
     * Tests DegreeProgram equals, hashCode, and accessors.
     */
    @Test
    public void testDegreeProgramModel() {
        final DegreeProgram dp1 = new DegreeProgram(
                "CS_BS", "BS CS", 2026, 120, null, null, "C-");
        final DegreeProgram dp2 = new DegreeProgram(
                "CS_BS", "BS CS", 2026, 120,
                Collections.emptyList(), Collections.emptyList(), "C-");
        final DegreeProgram dp3 = new DegreeProgram(
                "CS_MS", "MS CS", 2026, 30, null, null, "B-");

        assertEquals(dp1, dp1);
        assertEquals(dp1, dp2);
        assertNotEquals(dp1, dp3);
        assertNotEquals(dp1, null);
        assertNotEquals(dp1, "String");
        assertEquals(dp1.hashCode(), dp2.hashCode());

        dp1.setProgramId("CS_BS");
        dp1.setProgramName("BS CS");
        dp1.setCatalogYear(2026);
        dp1.setTotalCreditsRequired(120);
        dp1.setRequiredCourseIds(null);
        dp1.setElectiveCourseIds(null);
        dp1.setMinPassingGrade("C-");

        assertEquals("CS_BS", dp1.getProgramId());
        assertEquals("BS CS", dp1.getProgramName());
        assertEquals(2026, dp1.getCatalogYear());
        assertEquals(120, dp1.getTotalCreditsRequired());
        assertEquals("C-", dp1.getMinPassingGrade());
        assertTrue(dp1.getRequiredCourseIds().isEmpty());
        assertTrue(dp1.getElectiveCourseIds().isEmpty());
    }

    /**
     * Tests ScheduleValidationRequest and Result models.
     */
    @Test
    public void testScheduleValidationModels() {
        final ScheduleValidationRequest req = new ScheduleValidationRequest(
                null, null, null, "FALL2026");
        assertNotNull(req.getCourseIds());
        assertNotNull(req.getCompletedCourses());
        assertNotNull(req.getCurrentEnrollment());
        assertEquals("FALL2026", req.getTargetTerm());

        req.setCourseIds(null);
        req.setCompletedCourses(null);
        req.setCurrentEnrollment(null);
        req.setTargetTerm("SPRING2027");

        assertTrue(req.getCourseIds().isEmpty());
        assertTrue(req.getCompletedCourses().isEmpty());
        assertTrue(req.getCurrentEnrollment().isEmpty());
        assertEquals("SPRING2027", req.getTargetTerm());

        final ScheduleValidationResult res = new ScheduleValidationResult(
                true, 15, null);
        assertTrue(res.isValid());
        assertEquals(15, res.getTotalCredits());
        assertTrue(res.getIssues().isEmpty());

        res.setValid(false);
        res.setTotalCredits(18);
        res.setIssues(null);
        assertFalse(res.isValid());
        assertEquals(18, res.getTotalCredits());
        assertTrue(res.getIssues().isEmpty());
    }

    /**
     * Tests DegreeAuditRequest and Result models.
     */
    @Test
    public void testDegreeAuditModels() {
        final DegreeAuditRequest req = new DegreeAuditRequest(
                "CS_BS", 2026, null, null);
        assertEquals("CS_BS", req.getProgramId());
        assertEquals(2026, req.getCatalogYear());
        assertTrue(req.getCompletedCourses().isEmpty());
        assertTrue(req.getInProgressCourses().isEmpty());

        req.setProgramId("CS_MS");
        req.setCatalogYear(2025);
        req.setCompletedCourses(null);
        req.setInProgressCourses(null);
        assertEquals("CS_MS", req.getProgramId());
        assertEquals(2025, req.getCatalogYear());

        final DegreeAuditResult res = new DegreeAuditResult(
                "CS_BS", 100, 120, false, null, null, null);
        assertEquals("CS_BS", res.getProgramId());
        assertEquals(100, res.getCreditsEarned());
        assertEquals(120, res.getCreditsRequired());
        assertFalse(res.isDegreeCompleted());
        assertTrue(res.getCompletedRequirements().isEmpty());
        assertTrue(res.getRemainingRequirements().isEmpty());
        assertTrue(res.getCoursesStillNeeded().isEmpty());

        res.setProgramId("CS_MS");
        res.setCreditsEarned(30);
        res.setCreditsRequired(30);
        res.setDegreeCompleted(true);
        res.setCompletedRequirements(null);
        res.setRemainingRequirements(null);
        res.setCoursesStillNeeded(null);

        assertEquals("CS_MS", res.getProgramId());
        assertEquals(30, res.getCreditsEarned());
        assertEquals(30, res.getCreditsRequired());
        assertTrue(res.isDegreeCompleted());
        assertTrue(res.getCompletedRequirements().isEmpty());
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] Plan comparison model null handling
    // -------------------------------------------------------------------------

    /**
     * Tests plan comparison models turn null collections into empty ones.
     */
    @Test
    public void testPlanComparisonModelsHandleNulls() {
        final PlanSemester semester = new PlanSemester();
        semester.setCourseIds(null);
        assertTrue(semester.getCourseIds().isEmpty());

        final CandidatePlan plan = new CandidatePlan("P1", null);
        assertTrue(plan.getSemesters().isEmpty());

        final PlanComparisonRequest request = new PlanComparisonRequest();
        request.setCompletedCourses(null);
        request.setPlans(null);
        request.setCriteria(null);
        assertTrue(request.getCompletedCourses().isEmpty());
        assertTrue(request.getPlans().isEmpty());
        assertTrue(request.getCriteria().isEmpty());

        final PlanEvaluation evaluation = new PlanEvaluation();
        evaluation.setCreditsPerSemester(null);
        evaluation.setIssues(null);
        evaluation.setRequirementsFulfilled(null);
        evaluation.setOutstandingRequirements(null);
        assertTrue(evaluation.getCreditsPerSemester().isEmpty());
        assertTrue(evaluation.getIssues().isEmpty());
        assertTrue(evaluation.getRequirementsFulfilled().isEmpty());
        assertTrue(evaluation.getOutstandingRequirements().isEmpty());

        final PlanComparisonResult result = new PlanComparisonResult();
        result.setProgramId("CS_MS");
        result.setEvaluations(null);
        result.setBestPlanByCriterion(null);
        assertEquals("CS_MS", result.getProgramId());
        assertTrue(result.getEvaluations().isEmpty());
        assertTrue(result.getBestPlanByCriterion().isEmpty());
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Plan generation model tests
    // -------------------------------------------------------------------------

    /**
     * Tests PlanGenerationRequest and PlanGenerationResult constructors,
     * fluent builders, defensive copies, and null handling.
     */
    @Test
    public void testPlanGenerationModels() {
        final PlanGenerationRequest empty = new PlanGenerationRequest();
        empty.setCompletedCourses(null);
        empty.setInProgressCourses(null);
        empty.setPreferredDepartments(null);
        empty.setExcludedCourses(null);
        empty.setDegreeRequirements(null);
        assertTrue(empty.getCompletedCourses().isEmpty());
        assertTrue(empty.getInProgressCourses().isEmpty());
        assertTrue(empty.getPreferredDepartments().isEmpty());
        assertTrue(empty.getExcludedCourses().isEmpty());
        assertEquals(null, empty.getDegreeRequirements());

        final DegreeProgram inline = new DegreeProgram(
                "CUSTOM", "Custom Track", 2026, 6,
                Collections.singletonList("COMSW1004"),
                Collections.emptyList(), "C-");
        final PlanGenerationRequest req = new PlanGenerationRequest(
                "CS_BS",
                Collections.singletonList(new CompletedCourse(
                        "COMSW1004", "FALL2025", "A", 3)),
                4,
                "FALL2026")
                .withCatalogYear(2026)
                .withDegreeRequirements(inline)
                .withInProgressCourses(Collections.singletonList("COMSW3134"))
                .withCreditRange(6, 15)
                .withPreferredDepartments(Collections.singletonList("COMS"))
                .withCourseLoad("BALANCED")
                .withExcludedCourses(Collections.singletonList("MATH1201"))
                .withIncludeSummer(true)
                .withMaxPlans(2);

        inline.setProgramId("MUTATED");
        assertEquals("CUSTOM", req.getDegreeRequirements().getProgramId());
        assertEquals("CS_BS", req.getProgramId());
        assertEquals(2026, req.getCatalogYear());
        assertEquals(4, req.getSemestersRemaining());
        assertEquals("FALL2026", req.getStartTerm());
        assertEquals(6, req.getMinCreditsPerSemester());
        assertEquals(15, req.getMaxCreditsPerSemester());
        assertEquals("BALANCED", req.getCourseLoad());
        assertTrue(req.isIncludeSummer());
        assertEquals(2, req.getMaxPlans());
        assertEquals(1, req.getInProgressCourses().size());
        assertEquals(1, req.getPreferredDepartments().size());
        assertEquals(1, req.getExcludedCourses().size());

        final PlanGenerationResult res = new PlanGenerationResult(
                "CS_BS", 2026, false, null, null, null, null);
        assertEquals("CS_BS", res.getProgramId());
        assertEquals(2026, res.getCatalogYear());
        assertFalse(res.isDegreeCompletable());
        assertTrue(res.getPlans().isEmpty());
        assertTrue(res.getRemainingUnscheduledCourses().isEmpty());
        assertTrue(res.getUnsatisfiedConstraints().isEmpty());
        assertTrue(res.getLimitations().isEmpty());

        final PlanGenerationResult mutable = new PlanGenerationResult();
        mutable.setProgramId("CS_MS");
        mutable.setCatalogYear(2025);
        mutable.setDegreeCompletable(true);
        mutable.setPlans(Collections.singletonList(
                new CandidatePlan("P1", Collections.emptyList())));
        mutable.setRemainingUnscheduledCourses(Collections.emptyList());
        mutable.setUnsatisfiedConstraints(Collections.emptyList());
        mutable.setLimitations(Collections.singletonList("Note"));
        assertEquals("CS_MS", mutable.getProgramId());
        assertEquals(2025, mutable.getCatalogYear());
        assertTrue(mutable.isDegreeCompletable());
        assertEquals(1, mutable.getPlans().size());
        assertEquals(1, mutable.getLimitations().size());
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Client tracking model unit tests
    // -------------------------------------------------------------------------

    /**
     * Tests client tracking and saved plan models preserve immutability.
     */
    @Test
    public void testClientTrackingModels() {
        final ClientRequestEntry entry = new ClientRequestEntry(
                "POST", "/plans/validation", 200, "2026-12-07T00:00:00Z");
        assertEquals("POST", entry.getHttpMethod());
        assertEquals("/plans/validation", entry.getEndpoint());
        assertEquals(200, entry.getStatusCode());
        assertEquals("2026-12-07T00:00:00Z", entry.getRecordedAt());

        final ClientInstanceSummary summary = new ClientInstanceSummary(
                "inst-1", "CLI", "127.0.0.1", "t0", "t1", 3,
                java.util.List.of(entry));
        assertEquals("inst-1", summary.getInstanceId());
        assertEquals("CLI", summary.getClientName());
        assertEquals("127.0.0.1", summary.getClientHost());
        assertEquals("t0", summary.getFirstSeenAt());
        assertEquals("t1", summary.getLastSeenAt());
        assertEquals(3, summary.getRequestCount());
        assertEquals(1, summary.getRecentRequests().size());

        final ClientInstanceSummary emptyReqSummary = new ClientInstanceSummary(
                "inst-2", null, null, "t0", "t1", 0, null);
        assertTrue(emptyReqSummary.getRecentRequests().isEmpty());

        final CandidatePlan plan = new CandidatePlan("MY_PLAN",
                java.util.List.of(new PlanSemester(
                        "FALL2026", java.util.List.of("COMSW4156"))));
        final SavedPlanRequest savedReq =
                new SavedPlanRequest("CS_MS", 2026, plan);
        plan.setPlanId("MUTATED");
        assertEquals("MY_PLAN", savedReq.getPlan().getPlanId());

        final SavedPlanRequest emptyReq = new SavedPlanRequest();
        emptyReq.setProgramId("CS_BS");
        emptyReq.setCatalogYear(2025);
        emptyReq.setPlan(null);
        assertEquals("CS_BS", emptyReq.getProgramId());
        assertEquals(2025, emptyReq.getCatalogYear());
        assertEquals(null, emptyReq.getPlan());

        final SavedPlanEntry savedEntry = new SavedPlanEntry(
                "inst-1", "MY_PLAN", "CS_MS", 2026,
                savedReq.getPlan(), "2026-12-07T00:01:00Z");
        assertEquals("inst-1", savedEntry.getInstanceId());
        assertEquals("MY_PLAN", savedEntry.getPlanId());
        assertEquals("CS_MS", savedEntry.getProgramId());
        assertEquals(2026, savedEntry.getCatalogYear());
        assertEquals("MY_PLAN", savedEntry.getPlan().getPlanId());
        assertEquals("2026-12-07T00:01:00Z", savedEntry.getCreatedAt());
    }
}
