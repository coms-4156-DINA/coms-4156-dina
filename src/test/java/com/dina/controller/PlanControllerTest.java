package com.dina.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dina.model.CandidatePlan;
import com.dina.model.CompletedCourse;
import com.dina.model.PlanComparisonResult;
import com.dina.model.PlanEvaluation;
import com.dina.model.PlanGenerationRequest;
import com.dina.model.PlanGenerationResult;
import com.dina.model.PlanSemester;
import com.dina.model.ScheduleValidationRequest;
import com.dina.model.ScheduleValidationResult;
import com.dina.model.ValidationIssue;
import com.dina.service.PlanComparisonService;
import com.dina.service.PlanGenerationService;
import com.dina.service.PlanValidationService;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * WebMvc unit tests for PlanController validating semester schedules.
*/
@WebMvcTest(PlanController.class)
public final class PlanControllerTest {

    /** MockMvc test harness. */
    @Autowired
    private MockMvc mockMvc;

    /** Mocked PlanValidationService. */
    @MockBean
    private PlanValidationService planValidationService;

    /** Mocked PlanComparisonService. */
    @MockBean
    private PlanComparisonService planComparisonService;

    /** Mocked PlanGenerationService. */
    @MockBean
    private PlanGenerationService planGenerationService;

    /**
     * Tests POST /plans/validation with JSON body.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testValidatePost() throws Exception {
        final ScheduleValidationResult result =
                new ScheduleValidationResult(true, 3, Collections.emptyList());
        when(planValidationService.validateSchedule(any())).thenReturn(result);

        final String payload = """
                {
                    "courseIds": ["COMSW4156"],
                    "completedCourses": [],
                    "currentEnrollment": [],
                    "targetTerm": "FALL2026"
                }
                """;

        mockMvc.perform(post("/plans/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] Request/response contract tests
    // The tests below were written with AI assistance.
    // -------------------------------------------------------------------------

    /**
     * Tests GET /plans/validation is no longer supported.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testValidateGetNotSupported() throws Exception {
        mockMvc.perform(get("/plans/validation")
                        .param("courseIds", "COMSW4156")
                        .param("targetTerm", "FALL2026"))
                .andExpect(status().isMethodNotAllowed());

        verifyNoInteractions(planValidationService);
    }

    /**
     * Tests the JSON body is deserialized into the request passed to the
     * service, including nested completed course records.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testValidatePostForwardsRequest() throws Exception {
        when(planValidationService.validateSchedule(any())).thenReturn(
                new ScheduleValidationResult(true, 3,
                        Collections.emptyList()));

        final String payload = """
                {
                    "courseIds": ["COMSW3134"],
                    "completedCourses": [
                        {"courseId": "COMSW1004", "term": "FALL2025",
                         "grade": "B+", "credits": 3}
                    ],
                    "currentEnrollment": ["MATH1201"],
                    "targetTerm": "SPRING2026"
                }
                """;

        mockMvc.perform(post("/plans/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        final ArgumentCaptor<ScheduleValidationRequest> captor =
                ArgumentCaptor.forClass(ScheduleValidationRequest.class);
        verify(planValidationService).validateSchedule(captor.capture());
        final ScheduleValidationRequest sent = captor.getValue();

        assertEquals(List.of("COMSW3134"), sent.getCourseIds());
        assertEquals(List.of("MATH1201"), sent.getCurrentEnrollment());
        assertEquals("SPRING2026", sent.getTargetTerm());
        assertEquals(List.of(
                new CompletedCourse("COMSW1004", "FALL2025", "B+", 3)),
                sent.getCompletedCourses());
    }

    /**
     * Tests an invalid schedule still returns 200 with every issue field
     * serialized in the response body.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testValidatePostReturnsIssues() throws Exception {
        final ValidationIssue issue = new ValidationIssue(
                "UNMET_PREREQUISITE", "COMSW3134", "COMSW1004",
                "Prerequisite COMSW1004 not met for COMSW3134.");
        when(planValidationService.validateSchedule(any())).thenReturn(
                new ScheduleValidationResult(false, 3, List.of(issue)));

        mockMvc.perform(post("/plans/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseIds\": [\"COMSW3134\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.totalCredits").value(3))
                .andExpect(jsonPath("$.issues.length()").value(1))
                .andExpect(jsonPath("$.issues[0].type")
                        .value("UNMET_PREREQUISITE"))
                .andExpect(jsonPath("$.issues[0].courseId")
                        .value("COMSW3134"))
                .andExpect(jsonPath("$.issues[0].conflictingCourseId")
                        .value("COMSW1004"))
                .andExpect(jsonPath("$.issues[0].message")
                        .value("Prerequisite COMSW1004 not met for "
                                + "COMSW3134."));
    }

    /**
     * Tests malformed JSON is rejected with 400 before reaching the service.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testValidatePostMalformedJson() throws Exception {
        mockMvc.perform(post("/plans/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseIds\": [\"COMSW1004\""))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(planValidationService);
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] POST /plans/comparison tests
    // -------------------------------------------------------------------------

    /** A well-formed two-plan comparison payload. */
    private static final String COMPARE_PAYLOAD = """
            {
                "programId": "CS_MS",
                "catalogYear": 2026,
                "completedCourses": [],
                "plans": [
                    {"planId": "A", "semesters": [
                        {"term": "FALL2026", "courseIds": ["COMSW4156"]}
                    ]},
                    {"planId": "B", "semesters": []}
                ],
                "criteria": ["CONFLICTS"]
            }
            """;

    /**
     * Tests POST /plans/comparison returns the service result.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testComparePost() throws Exception {
        final PlanEvaluation evaluation = new PlanEvaluation();
        evaluation.setPlanId("A");
        evaluation.setFeasible(true);
        when(planComparisonService.comparePlans(any())).thenReturn(
                new PlanComparisonResult("CS_MS", List.of(evaluation),
                        Map.of("CONFLICTS", "A")));

        mockMvc.perform(post("/plans/comparison")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(COMPARE_PAYLOAD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluations[0].planId").value("A"))
                .andExpect(jsonPath("$.evaluations[0].feasible")
                        .value(true))
                .andExpect(jsonPath("$.bestPlanByCriterion.CONFLICTS")
                        .value("A"));
    }

    /**
     * Tests malformed comparison requests are rejected with 400.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testComparePostBadRequest() throws Exception {
        final List<String> payloads = List.of(
                COMPARE_PAYLOAD.replace("\"CS_MS\"", "null"),
                COMPARE_PAYLOAD.replace("\"CS_MS\"", "\" \""),
                "{\"programId\": \"CS_MS\", \"plans\": [{}]}",
                "{\"programId\": \"CS_MS\", \"plans\": []}",
                COMPARE_PAYLOAD.replace("\"CONFLICTS\"", "\"COST\""),
                COMPARE_PAYLOAD.replace("\"CONFLICTS\"", "null"),
                "{\"programId\": \"CS_MS\", \"plans\": [{}");
        for (final String payload : payloads) {
            mockMvc.perform(post("/plans/comparison")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(planComparisonService);
    }

    /**
     * Tests an unknown degree program yields 404.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testComparePostUnknownProgram() throws Exception {
        when(planComparisonService.comparePlans(any())).thenThrow(
                new IllegalArgumentException("Degree program not found"));

        mockMvc.perform(post("/plans/comparison")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(COMPARE_PAYLOAD))
                .andExpect(status().isNotFound());
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] POST /plans/generation controller tests
    // -------------------------------------------------------------------------

    /**
     * Tests POST /plans/generation returns generated candidate plans and
     * forwards all payload fields to the service.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testGeneratePostSuccessAndPayloadForwarding()
            throws Exception {
        final CandidatePlan plan = new CandidatePlan("BALANCED_PATH", List.of(
                new PlanSemester("FALL2026", List.of("COMSW1004")),
                new PlanSemester("SPRING2027", List.of("COMSW3134"))));
        final PlanGenerationResult result = new PlanGenerationResult(
                "CS_BS", 2026, false, List.of(plan),
                List.of("COMSW3157"),
                List.of("Insufficient semesters remaining."),
                List.of("Generated 1 distinct plan."));
        when(planGenerationService.generatePlan(any())).thenReturn(result);

        final String payload = """
                {
                    "programId": "CS_BS",
                    "catalogYear": 2026,
                    "completedCourses": [
                        {"courseId": "MATH1201", "term": "FALL2025",
                         "grade": "A", "credits": 3}
                    ],
                    "inProgressCourses": ["COMSW1000"],
                    "semestersRemaining": 2,
                    "startTerm": "FALL2026",
                    "minCreditsPerSemester": 3,
                    "maxCreditsPerSemester": 15,
                    "preferredDepartments": ["COMS"],
                    "courseLoad": "BALANCED",
                    "excludedCourses": ["COMSW4701"],
                    "includeSummer": false,
                    "maxPlans": 2
                }
                """;

        mockMvc.perform(post("/plans/generation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.programId").value("CS_BS"))
                .andExpect(jsonPath("$.catalogYear").value(2026))
                .andExpect(jsonPath("$.degreeCompletable").value(false))
                .andExpect(jsonPath("$.plans[0].planId")
                        .value("BALANCED_PATH"))
                .andExpect(jsonPath("$.plans[0].semesters[0].term")
                        .value("FALL2026"))
                .andExpect(jsonPath("$.plans[0].semesters[0].courseIds[0]")
                        .value("COMSW1004"))
                .andExpect(jsonPath("$.remainingUnscheduledCourses[0]")
                        .value("COMSW3157"))
                .andExpect(jsonPath("$.unsatisfiedConstraints[0]")
                        .value("Insufficient semesters remaining."))
                .andExpect(jsonPath("$.limitations[0]")
                        .value("Generated 1 distinct plan."));

        final ArgumentCaptor<PlanGenerationRequest> captor =
                ArgumentCaptor.forClass(PlanGenerationRequest.class);
        verify(planGenerationService).generatePlan(captor.capture());
        final PlanGenerationRequest sent = captor.getValue();
        assertEquals("CS_BS", sent.getProgramId());
        assertEquals(2026, sent.getCatalogYear());
        assertEquals(2, sent.getSemestersRemaining());
        assertEquals("FALL2026", sent.getStartTerm());
        assertEquals(3, sent.getMinCreditsPerSemester());
        assertEquals(15, sent.getMaxCreditsPerSemester());
        assertEquals(List.of("COMS"), sent.getPreferredDepartments());
        assertEquals("BALANCED", sent.getCourseLoad());
        assertEquals(List.of("COMSW4701"), sent.getExcludedCourses());
        assertEquals(List.of("COMSW1000"), sent.getInProgressCourses());
        assertEquals(2, sent.getMaxPlans());
    }

    /**
     * Tests POST /plans/generation returns 400 when service rejects inputs
     * or JSON is malformed.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testGeneratePostBadRequest() throws Exception {
        mockMvc.perform(post("/plans/generation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"programId\": \"CS_BS\""))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(planGenerationService);

        when(planGenerationService.generatePlan(any()))
                .thenThrow(new IllegalArgumentException("Invalid bounds"));
        mockMvc.perform(post("/plans/generation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"programId\": \"CS_BS\"}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * Tests POST /plans/generation returns 404 when program is not found.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testGeneratePostUnknownProgram() throws Exception {
        when(planGenerationService.generatePlan(any()))
                .thenThrow(new NoSuchElementException("Program not found"));

        mockMvc.perform(post("/plans/generation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"programId\": \"UNKNOWN\", "
                                + "\"semestersRemaining\": 2}"))
                .andExpect(status().isNotFound());
    }
}
