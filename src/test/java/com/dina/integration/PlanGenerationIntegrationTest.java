package com.dina.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dina.model.CandidatePlan;
import com.dina.model.CompletedCourse;
import com.dina.model.DegreeRequirements;
import com.dina.model.PlanComparisonRequest;
import com.dina.model.PlanComparisonResult;
import com.dina.model.PlanEvaluation;
import com.dina.model.PlanGenerationRequest;
import com.dina.model.PlanGenerationResult;
import com.dina.model.PlanSemester;
import com.dina.repository.AcademicDataStore;
import com.dina.service.DegreeAuditService;
import com.dina.service.DegreeProgramService;
import com.dina.service.PlanComparisonService;
import com.dina.service.PlanGenerationService;
import com.dina.service.PlanValidationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Class tests for PlanGenerationService and internal integration tests
 * across AcademicDataStore, DegreeProgramService (Op 6), PlanGenerationService
 * (Op 4), PlanValidationService (Op 2), DegreeAuditService (Op 3),
 * PlanComparisonService (Op 5), and PlanController HTTP endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
public final class PlanGenerationIntegrationTest {

    /** Full-stack Spring MockMvc harness for HTTP integration testing. */
    @Autowired
    private MockMvc mockMvc;

    /** Jackson mapper for HTTP payload serialization checks. */
    @Autowired
    private ObjectMapper objectMapper;

    /** Real in-memory academic datastore shared across services. */
    private AcademicDataStore dataStore;

    /** Real Operation 4 service under class & integration test. */
    private PlanGenerationService planGenerationService;

    /** Real Operation 5 service integrated with Operation 4 outputs. */
    private PlanComparisonService planComparisonService;

    /** Real Operation 6 service integrated before planning. */
    private DegreeProgramService degreeProgramService;

    /**
     * Wires real service assembly backed by AcademicDataStore.
     */
    @BeforeEach
    public void setUp() {
        dataStore = new AcademicDataStore();
        final PlanValidationService validationService =
                new PlanValidationService(dataStore);
        final DegreeAuditService auditService =
                new DegreeAuditService(dataStore);
        planGenerationService = new PlanGenerationService(dataStore);
        planComparisonService = new PlanComparisonService(
                validationService, auditService);
        degreeProgramService = new DegreeProgramService(dataStore);
    }

    /**
     * Class test for PlanGenerationService: verifies full 4-semester CS_BS
     * generation from an empty transcript respects prerequisite depth,
     * avoids COMSW1004/COMSW4156 time collisions, and reports credit deficit.
     */
    @Test
    public void testClassCsBsFourSemesterFromScratch() {
        final PlanGenerationRequest request = new PlanGenerationRequest(
                "CS_BS", Collections.emptyList(), 4, "FALL2026")
                .withCatalogYear(2026)
                .withCreditRange(3, 15)
                .withPreferredDepartments(List.of("COMS"));

        final PlanGenerationResult result =
                planGenerationService.generatePlan(request);

        assertEquals("CS_BS", result.getProgramId());
        assertEquals(2026, result.getCatalogYear());
        assertFalse(result.isDegreeCompletable());
        assertFalse(result.getPlans().isEmpty());
        assertTrue(result.getRemainingUnscheduledCourses().isEmpty());
        assertTrue(result.getUnsatisfiedConstraints().stream()
                .anyMatch(s -> s.contains("120 required credits")));

        final CandidatePlan primary = result.getPlans().get(0);
        assertEquals(4, primary.getSemesters().size());
        final Set<String> scheduled = new HashSet<>();
        for (final PlanSemester sem : primary.getSemesters()) {
            scheduled.addAll(sem.getCourseIds());
        }
        assertTrue(scheduled.containsAll(Arrays.asList(
                "COMSW1004", "COMSW3134", "COMSW3157",
                "COMSW3203", "COMSW3261", "COMSW3827", "COMSW4156")));
    }

    /**
     * Class test: verifies CS_BS with only 2 semesters left from scratch
     * cannot complete COMSW3157/COMSW4156 due to prerequisite chain length
     * and explains the unscheduled requirements clearly.
     */
    @Test
    public void testClassInsufficientSemestersExplained() {
        final PlanGenerationResult result = planGenerationService.generatePlan(
                new PlanGenerationRequest(
                        "CS_BS", Collections.emptyList(), 2, "FALL2026"));

        assertFalse(result.isDegreeCompletable());
        assertFalse(result.getPlans().isEmpty());
        assertTrue(result.getRemainingUnscheduledCourses()
                .contains("COMSW4156"));
        assertTrue(result.getUnsatisfiedConstraints().stream()
                .anyMatch(s -> s.contains("COMSW4156")));
    }

    /**
     * Internal integration test (Op 6 + Op 4 + Op 5 + Op 2 + Op 3 +
     * AcademicDataStore): retrieves CS_BS requirements, generates distinct
     * candidate plans, and feeds them directly into PlanComparisonService.
     */
    @Test
    public void testIntegrationRequirementsGenerateAndCompare() {
        final DegreeRequirements reqs = degreeProgramService
                .getProgramRequirements("CS_BS", 2026)
                .orElseThrow();
        assertEquals("CS_BS", reqs.getProgramId());

        final List<CompletedCourse> completed = Arrays.asList(
                new CompletedCourse("COMSW1004", "FALL2025", "A", 3),
                new CompletedCourse("COMSW3134", "SPRING2026", "A-", 3),
                new CompletedCourse("COMSW3203", "SPRING2026", "B+", 4),
                new CompletedCourse("COMSW3827", "SPRING2026", "A", 3));

        final PlanGenerationResult genResult =
                planGenerationService.generatePlan(
                        new PlanGenerationRequest(
                                reqs.getProgramId(), completed, 3, "FALL2026")
                                .withCatalogYear(reqs.getCatalogYear())
                                .withCreditRange(3, 12)
                                .withPreferredDepartments(List.of("MATH"))
                                .withMaxPlans(3));

        assertTrue(genResult.getPlans().size() >= 2);
        assertTrue(genResult.getRemainingUnscheduledCourses().isEmpty());

        final PlanComparisonResult comparison =
                planComparisonService.comparePlans(new PlanComparisonRequest(
                        reqs.getProgramId(),
                        reqs.getCatalogYear(),
                        completed,
                        genResult.getPlans(),
                        null));

        assertEquals(genResult.getPlans().size(),
                comparison.getEvaluations().size());
        for (final PlanEvaluation eval : comparison.getEvaluations()) {
            assertTrue(eval.isFeasible(),
                    "Generated plan " + eval.getPlanId()
                            + " had validation issues: " + eval.getIssues());
            assertTrue(eval.getIssues().isEmpty());
        }
    }

    /**
     * Internal integration test (Op 4 + Op 5 + Op 3 + AcademicDataStore):
     * verifies CS_MS completion when prerequisite and transfer credits are
     * satisfied, marking degreeCompleted=true in both Op 4 and Op 5.
     */
    @Test
    public void testIntegrationCsMsCompletableAndVerifiedByCompare() {
        final List<CompletedCourse> completed = Arrays.asList(
                new CompletedCourse("COMSW1004", "FALL2023", "A", 3),
                new CompletedCourse("COMSW3134", "SPRING2024", "A", 3),
                new CompletedCourse("COMSW3157", "FALL2024", "A", 4),
                new CompletedCourse("COMSW3827", "FALL2024", "A", 3),
                new CompletedCourse("TRANSFER_1", "SPRING2025", "A", 11));

        final PlanGenerationResult genResult =
                planGenerationService.generatePlan(
                        new PlanGenerationRequest(
                                "CS_MS", completed, 2, "FALL2026")
                                .withCreditRange(3, 12)
                                .withMaxPlans(2));

        assertTrue(genResult.isDegreeCompletable());
        assertFalse(genResult.getPlans().isEmpty());

        final PlanComparisonResult comparison =
                planComparisonService.comparePlans(new PlanComparisonRequest(
                        "CS_MS",
                        2026,
                        completed,
                        Arrays.asList(
                                genResult.getPlans().get(0),
                                new CandidatePlan("EMPTY_ALT",
                                        Collections.emptyList())),
                        null));

        final PlanEvaluation generatedEval = comparison.getEvaluations().get(0);
        assertTrue(generatedEval.isFeasible());
        assertTrue(generatedEval.isDegreeCompleted());
        assertEquals(generatedEval.getPlanId(),
                comparison.getBestPlanByCriterion()
                        .get(PlanComparisonService.REQUIREMENTS_SATISFIED));
    }

    /**
     * Full-stack HTTP integration test: invokes requirements, generate, and
     * compare endpoints in sequence, piping Op 4 JSON plans directly into
     * Op 5, plus checks HTTP API boundary partitions.
     *
     * @throws Exception if MockMvc request fails
     */
    @Test
    public void testHttpEndToEndPipelineAndApiBoundaries() throws Exception {
        mockMvc.perform(get("/programs/CS_BS/requirements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.programId").value("CS_BS"));

        // [AI-Assisted: Claude 5 Sonnet] HTTP integration payload fixtures
        final String genPayload = """
                {
                    "programId": "CS_BS",
                    "catalogYear": 2026,
                    "completedCourses": [
                        {"courseId": "COMSW1004", "term": "FALL2025",
                         "grade": "A", "credits": 3},
                        {"courseId": "COMSW3134", "term": "SPRING2026",
                         "grade": "A", "credits": 3},
                        {"courseId": "COMSW3203", "term": "SPRING2026",
                         "grade": "A", "credits": 4},
                        {"courseId": "COMSW3827", "term": "SPRING2026",
                         "grade": "A", "credits": 3}
                    ],
                    "semestersRemaining": 3,
                    "startTerm": "FALL2026",
                    "minCreditsPerSemester": 3,
                    "maxCreditsPerSemester": 12,
                    "preferredDepartments": ["MATH"],
                    "courseLoad": "BALANCED",
                    "maxPlans": 3
                }
                """;

        final MvcResult genResult = mockMvc.perform(post("/plans/generation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(genPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.programId").value("CS_BS"))
                .andExpect(jsonPath("$.plans.length()").value(3))
                .andReturn();

        final JsonNode genJson = objectMapper.readTree(
                genResult.getResponse().getContentAsString());
        final String comparePayload = objectMapper.writeValueAsString(
                new PlanComparisonRequest(
                        "CS_BS",
                        2026,
                        Arrays.asList(
                                new CompletedCourse(
                                        "COMSW1004", "FALL2025", "A", 3),
                                new CompletedCourse(
                                        "COMSW3134", "SPRING2026", "A", 3),
                                new CompletedCourse(
                                        "COMSW3203", "SPRING2026", "A", 4),
                                new CompletedCourse(
                                        "COMSW3827", "SPRING2026", "A", 3)),
                        objectMapper.convertValue(genJson.get("plans"),
                                objectMapper.getTypeFactory()
                                        .constructCollectionType(
                                                List.class,
                                                CandidatePlan.class)),
                        null));

        mockMvc.perform(post("/plans/comparison")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(comparePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluations[0].feasible").value(true))
                .andExpect(jsonPath("$.evaluations[1].feasible").value(true))
                .andExpect(jsonPath("$.evaluations[2].feasible").value(true));

        // Invalid API boundaries -> 400
        final List<String> invalidPayloads = List.of(
                "{\"programId\": \"CS_BS\", \"semestersRemaining\": 0}",
                "{\"programId\": \"CS_BS\", \"semestersRemaining\": 13}",
                "{\"programId\": \"CS_BS\", \"semestersRemaining\": 2, "
                        + "\"maxCreditsPerSemester\": 19}",
                "{\"programId\": \"CS_BS\", \"semestersRemaining\": 2, "
                        + "\"minCreditsPerSemester\": 15, "
                        + "\"maxCreditsPerSemester\": 12}",
                "{\"programId\": \"CS_BS\", \"semestersRemaining\": 2, "
                        + "\"courseLoad\": \"INVALID\"}",
                "{\"programId\": \"CS_BS\", \"semestersRemaining\": 2, "
                        + "\"startTerm\": \"WINTER2026\"}",
                "{\"programId\": \"CS_BS\", \"semestersRemaining\": 2, "
                        + "\"maxPlans\": 6}");
        for (final String bad : invalidPayloads) {
            mockMvc.perform(post("/plans/generation")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(bad))
                    .andExpect(status().isBadRequest());
        }

        // Unknown program / catalog year before earliest -> 404
        mockMvc.perform(post("/plans/generation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"programId\": \"CIVIL_ENG\", "
                                + "\"semestersRemaining\": 2}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/plans/generation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"programId\": \"CS_BS\", "
                                + "\"catalogYear\": 2020, "
                                + "\"semestersRemaining\": 2}"))
                .andExpect(status().isNotFound());
    }
}
