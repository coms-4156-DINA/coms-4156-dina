package com.dina.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dina.config.ClientInstanceInterceptor;
import com.dina.model.CandidatePlan;
import com.dina.model.CompletedCourse;
import com.dina.model.DegreeAuditRequest;
import com.dina.model.DegreeAuditResult;
import com.dina.model.DegreeRequirements;
import com.dina.model.PlanComparisonRequest;
import com.dina.model.PlanComparisonResult;
import com.dina.model.PlanSemester;
import com.dina.model.ScheduleValidationRequest;
import com.dina.model.ScheduleValidationResult;
import com.dina.repository.AcademicDataStore;
import com.dina.service.CourseService;
import com.dina.service.DegreeAuditService;
import com.dina.service.DegreeProgramService;
import com.dina.service.PlanComparisonService;
import com.dina.service.PlanValidationService;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Class tests and internal integration tests across {@link AcademicDataStore},
 * {@link CourseService} (Op 1), {@link PlanValidationService} (Op 2),
 * {@link DegreeAuditService} (Op 3), {@link PlanComparisonService} (Op 5),
 * {@link DegreeProgramService} (Op 6), and full-stack MVC endpoints.
 *
 * <p>Reuses unit and controller test scenarios with Mockito test doubles
 * replaced by real collaborating services and the real academic datastore.
 */
@SpringBootTest
@AutoConfigureMockMvc
public final class ServiceClassAndInternalIntegrationTest {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Class & internal integration suite
    // -------------------------------------------------------------------------

    /** Full-stack MockMvc test client exercising controllers and tracking. */
    @Autowired
    private MockMvc mockMvc;

    /** Real in-memory datastore shared across services in class tests. */
    private AcademicDataStore dataStore;

    /** Real Operation 1 service. */
    private CourseService courseService;

    /** Real Operation 2 service. */
    private PlanValidationService validationService;

    /** Real Operation 3 service. */
    private DegreeAuditService auditService;

    /** Real Operation 5 service assembled with real Op 2 and Op 3 services. */
    private PlanComparisonService comparisonService;

    /** Real Operation 6 service. */
    private DegreeProgramService degreeProgramService;

    /**
     * Assembles real service dependency graph backed by AcademicDataStore.
     */
    @BeforeEach
    public void setUp() {
        dataStore = new AcademicDataStore();
        courseService = new CourseService(dataStore);
        validationService = new PlanValidationService(dataStore);
        auditService = new DegreeAuditService(dataStore);
        comparisonService = new PlanComparisonService(
                validationService, auditService);
        degreeProgramService = new DegreeProgramService(dataStore);
    }

    /**
     * Class/integration test reusing CourseService and DegreeProgramService
     * unit assertions against real AcademicDataStore catalog versions.
     */
    @Test
    public void testCourseSearchAndRequirementsRealCatalogReuse() {
        assertTrue(courseService.getAllCourses().size() >= 10);
        assertEquals("COMSW4156",
                courseService.getCourseById("comsw4156").orElseThrow()
                        .getCourseId());
        assertEquals("COMSW4156",
                courseService.searchCourses(
                        "COMS", 4000, 3, "FALL2026", "software")
                        .get(0).getCourseId());

        final DegreeRequirements csBs2026 = degreeProgramService
                .getProgramRequirements("CS_BS", 2026).orElseThrow();
        final DegreeRequirements csBs2025 = degreeProgramService
                .getProgramRequirements("CS_BS", 2025).orElseThrow();
        assertTrue(csBs2026.getRequiredCourses().stream()
                .anyMatch(c -> "COMSW4156".equals(c.getCourseId())));
        assertFalse(csBs2025.getRequiredCourses().stream()
                .anyMatch(c -> "COMSW4156".equals(c.getCourseId())));
        assertTrue(degreeProgramService.getProgramRequirements("CS_BS", 2020)
                .isEmpty());
    }

    /**
     * Class/integration test reusing PlanValidationService and
     * DegreeAuditService scenarios against real seeded courses and programs.
     */
    @Test
    public void testValidationAndAuditWithRealDatastoreReuse() {
        final ScheduleValidationResult conflictAndPrereq =
                validationService.validateSchedule(
                        new ScheduleValidationRequest(
                                Arrays.asList("COMSW1004", "COMSW4156"),
                                List.of(new CompletedCourse(
                                        "COMSW3157", "FALL2025", "F", 4)),
                                Collections.emptyList(),
                                "FALL2026"));
        assertFalse(conflictAndPrereq.isValid());
        assertTrue(conflictAndPrereq.getIssues().stream()
                .anyMatch(i -> "TIME_CONFLICT".equals(i.getType())));
        assertTrue(conflictAndPrereq.getIssues().stream()
                .anyMatch(i -> "UNMET_PREREQUISITE".equals(i.getType())));

        final ScheduleValidationResult valid =
                validationService.validateSchedule(
                        new ScheduleValidationRequest(
                                List.of("COMSW3134"),
                                List.of(new CompletedCourse(
                                        "COMSW1004", "FALL2025", "A", 3)),
                                Collections.emptyList(),
                                "FALL2026"));
        assertTrue(valid.isValid());

        final DegreeAuditResult audit = auditService.auditDegreeProgress(
                new DegreeAuditRequest(
                        "CS_MS", 2026,
                        Arrays.asList(
                                new CompletedCourse(
                                        "COMSW4156", "FALL2025", "C", 3),
                                new CompletedCourse(
                                        "COMSW4118", "SPRING2026", "A", 3)),
                        Collections.emptyList()));
        assertFalse(audit.isDegreeCompleted());
        assertTrue(audit.getRemainingRequirements().contains("COMSW4156"));
    }

    /**
     * Class and internal integration test reusing PlanComparisonService
     * API scenarios without mocks across Op 5 -> Op 2 -> Op 3 -> DataStore.
     */
    @Test
    public void testPlanComparisonInternalAssemblyWithoutMocks() {
        final List<CompletedCourse> transcript = Arrays.asList(
                new CompletedCourse("COMSW1004", "FALL2024", "A", 3),
                new CompletedCourse("COMSW3134", "SPRING2025", "A", 3),
                new CompletedCourse("COMSW3157", "FALL2025", "A", 4));
        final CandidatePlan sequenced = new CandidatePlan("SEQUENCED",
                Arrays.asList(
                        new PlanSemester("FALL2026",
                                Arrays.asList("COMSW3827", "COMSW4156")),
                        new PlanSemester("SPRING2027",
                                Arrays.asList("COMSW4118", "COMSW4701"))));
        final CandidatePlan rushed = new CandidatePlan("RUSHED",
                List.of(new PlanSemester("FALL2026", Arrays.asList(
                        "COMSW3827", "COMSW4118", "COMSW4156", "COMSW4701"))));

        final PlanComparisonResult result = comparisonService.comparePlans(
                new PlanComparisonRequest(
                        "CS_MS", 2026, transcript,
                        Arrays.asList(sequenced, rushed), null));

        assertEquals(2, result.getEvaluations().size());
        assertTrue(result.getEvaluations().get(0).isFeasible());
        assertEquals(0, result.getEvaluations().get(0).getCreditSpread());
        assertFalse(result.getEvaluations().get(1).isFeasible());
        assertEquals("SEQUENCED", result.getBestPlanByCriterion()
                .get(PlanComparisonService.REQUIREMENTS_SATISFIED));
        assertEquals("SEQUENCED", result.getBestPlanByCriterion()
                .get(PlanComparisonService.CREDIT_BALANCE));
        assertEquals("SEQUENCED", result.getBestPlanByCriterion()
                .get(PlanComparisonService.CONFLICTS));

        assertThrows(IllegalArgumentException.class,
                () -> comparisonService.comparePlans(
                        new PlanComparisonRequest(
                                "CIVIL_ENG", 2026, transcript,
                                Arrays.asList(sequenced, rushed), null)));
    }

    /**
     * Internal HTTP integration test exercising Ops 1-6 and simultaneous
     * client instance isolation against full Spring MVC wiring.
     *
     * @throws Exception on MockMvc error
     */
    @Test
    public void testFullHttpPipelineAndSimultaneousInMemoryClients()
            throws Exception {
        mockMvc.perform(get("/courses")
                        .param("department", "COMS")
                        .param("term", "FALL")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "int-cli-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].department").value("COMS"));

        mockMvc.perform(post("/plans/validation")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "int-cli-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseIds\":[\"COMSW3134\"],"
                                + "\"completedCourses\":[{\"courseId\":"
                                + "\"COMSW1004\",\"term\":\"FALL2025\","
                                + "\"grade\":\"F\",\"credits\":3}],"
                                + "\"targetTerm\":\"FALL2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.issues[0].type")
                        .value("UNMET_PREREQUISITE"));

        final String saveOne = "{\"programId\":\"CS_MS\","
                + "\"catalogYear\":2026,\"plan\":{\"planId\":\"SHARED_NAME\","
                + "\"semesters\":[{\"term\":\"FALL2026\",\"courseIds\":"
                + "[\"COMSW4156\"]}]}}";
        mockMvc.perform(post("/plans/saved")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "int-cli-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(saveOne))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/plans/saved")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "int-cli-2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/clients/me")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "int-cli-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.instanceId").value("int-cli-1"));

        mockMvc.perform(delete("/plans/saved/SHARED_NAME")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "int-cli-1"))
                .andExpect(status().isNoContent());
    }
}
