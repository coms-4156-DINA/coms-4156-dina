package com.dina.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dina.config.ClientInstanceInterceptor;
import com.dina.model.Course;
import com.dina.model.DegreeProgram;
import com.dina.repository.ClientTrackingRepository;
import com.dina.repository.CourseRepository;
import com.dina.repository.PostgresClientTrackingRepository;
import com.dina.repository.PostgresCourseRepository;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * External resource integration tests verifying Flyway V1-V3 migrations,
 * {@link PostgresCourseRepository}, {@link PostgresClientTrackingRepository},
 * and full HTTP workflows against a live PostgreSQL database.
 */
@SpringBootTest
@AutoConfigureMockMvc
public final class PostgresExternalIntegrationTest {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] External PostgreSQL integration tests
    // -------------------------------------------------------------------------

    /** Resolved PostgreSQL JDBC URL when DB is available, empty otherwise. */
    private static final String RESOLVED_URL = resolveReachableJdbcUrl();

    /** Resolved database username. */
    private static final String RESOLVED_USER =
            envOrDefault("DINA_POSTGRES_USER", "dina");

    /** Resolved database password. */
    private static final String RESOLVED_PASS =
            envOrDefault("DINA_POSTGRES_PASSWORD", "dina");

    /** MockMvc harness backed by the Spring Boot application context. */
    @Autowired
    private MockMvc mockMvc;

    /** Active course repository bean (Postgres when connected). */
    @Autowired
    private CourseRepository courseRepository;

    /** Active client tracking repository bean (Postgres when connected). */
    @Autowired
    private ClientTrackingRepository clientTrackingRepository;

    /** Optional JdbcTemplate bean present when PostgreSQL is configured. */
    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    /**
     * Dynamically injects PostgreSQL properties when DB is reachable.
     *
     * @param registry Spring dynamic property registry
     */
    @DynamicPropertySource
    static void configurePostgresProperties(
            final DynamicPropertyRegistry registry
    ) {
        if (!RESOLVED_URL.isEmpty()) {
            registry.add("spring.datasource.url", () -> RESOLVED_URL);
            registry.add("spring.datasource.username", () -> RESOLVED_USER);
            registry.add("spring.datasource.password", () -> RESOLVED_PASS);
        }
    }

    private static String envOrDefault(
            final String name,
            final String fallback
    ) {
        final String val = System.getenv(name);
        return (val == null || val.isBlank()) ? fallback : val.trim();
    }

    private static String resolveReachableJdbcUrl() {
        final String explicit = System.getenv("DINA_POSTGRES_URL");
        final String required = System.getenv("DINA_POSTGRES_REQUIRED");
        final String user = envOrDefault("DINA_POSTGRES_USER", "dina");
        final String pass = envOrDefault("DINA_POSTGRES_PASSWORD", "dina");
        final List<String> candidates = (explicit != null
                && !explicit.isBlank())
                ? List.of(explicit.trim())
                : List.of("jdbc:postgresql://127.0.0.1:5433/dina");
        for (final String candidate : candidates) {
            try (Connection ignored = DriverManager.getConnection(
                    candidate, user, pass)) {
                return candidate;
            } catch (final SQLException e) {
                if ("true".equalsIgnoreCase(required)) {
                    throw new IllegalStateException(
                            "Required PostgreSQL unreachable: " + candidate, e);
                }
            }
        }
        return "";
    }

    /**
     * Skips external DB tests cleanly if no local/CI PostgreSQL is running.
     */
    @BeforeEach
    public void requirePostgresConnection() {
        Assumptions.assumeFalse(
                RESOLVED_URL.isEmpty(),
                "PostgreSQL not available; skipping external DB tests");
    }

    /**
     * Reuses AcademicDataStore repository test assertions directly against
     * {@link PostgresCourseRepository} and live Flyway V2 seed data.
     */
    @Test
    public void testPostgresCourseRepositoryMatchesCatalogContract() {
        assertInstanceOf(PostgresCourseRepository.class, courseRepository);
        assertInstanceOf(
                PostgresClientTrackingRepository.class,
                clientTrackingRepository);

        final List<Course> all = courseRepository.findAllCourses();
        assertTrue(all.size() >= 10);

        final Optional<Course> ase =
                courseRepository.findCourseById("comsw4156");
        assertTrue(ase.isPresent());
        assertEquals("COMS", ase.get().getDepartment());
        assertEquals(List.of("COMSW3157"), ase.get().getPrerequisites());

        assertFalse(courseRepository.searchCourses(
                "COMS", 4000, 3, "FALL2026", "software").isEmpty());
        assertTrue(courseRepository.searchCourses(
                "MATH", null, null, "FALL", "calculus").stream()
                .anyMatch(c -> "MATH1201".equals(c.getCourseId())));

        assertEquals(2025, courseRepository.findProgramById("CS_BS", 2025)
                .orElseThrow().getCatalogYear());
        assertEquals(2026, courseRepository.findProgramById("cs_bs", null)
                .orElseThrow().getCatalogYear());
        assertEquals(2026, courseRepository.findProgramById("CS_BS", 2030)
                .orElseThrow().getCatalogYear());
        assertFalse(courseRepository.findProgramById("CS_BS", 2020)
                .isPresent());
    }

    /**
     * Tests transactional course and program upserts against PostgreSQL
     * and cleans up test rows afterward.
     */
    @Test
    public void testPostgresCourseAndProgramUpsertsAndCleanup() {
        final Course temp = new Course(
                "COMSW9991", "COMS", 9991, "Temp Seminar", 3,
                List.of("COMSW4156"))
                .withSemestersOffered(Arrays.asList("FALL", "SUMMER"))
                .withMeetingTimes(List.of("F 10:00-11:50"))
                .withMinPassingGrade("B")
                .withDescription("External test fixture");
        courseRepository.saveCourse(temp);

        final Course loaded =
                courseRepository.findCourseById("COMSW9991").orElseThrow();
        assertEquals("Temp Seminar", loaded.getTitle());
        assertEquals(List.of("FALL", "SUMMER"), loaded.getSemestersOffered());

        final DegreeProgram tempProg = new DegreeProgram(
                "TEST_CERT", "Test Cert", 2026, 6,
                List.of("COMSW9991"), List.of("COMSW4156"), "B-");
        courseRepository.saveProgram(tempProg);
        assertEquals(6, courseRepository.findProgramById("TEST_CERT", 2026)
                .orElseThrow().getTotalCreditsRequired());

        if (jdbcTemplate != null) {
            jdbcTemplate.update(
                    "DELETE FROM degree_requirement WHERE program_id = ?",
                    "TEST_CERT");
            jdbcTemplate.update(
                    "DELETE FROM degree_program WHERE program_id = ?",
                    "TEST_CERT");
            jdbcTemplate.update(
                    "DELETE FROM course_prerequisite WHERE course_id = ?",
                    "COMSW9991");
            jdbcTemplate.update(
                    "DELETE FROM course_offering_pattern WHERE course_id = ?",
                    "COMSW9991");
            jdbcTemplate.update(
                    "DELETE FROM course WHERE course_id = ?",
                    "COMSW9991");
        }
    }

    /**
     * Verifies full HTTP endpoints and multi-instance client isolation
     * persisted directly in PostgreSQL tables.
     *
     * @throws Exception on MockMvc error
     */
    @Test
    public void testHttpMultiClientIsolationPersistedInPostgres()
            throws Exception {
        final String aliceId = "ext-pg-alice";
        final String bobId = "ext-pg-bob";
        try {
            mockMvc.perform(get("/courses/COMSW4156")
                            .header(ClientInstanceInterceptor
                                    .HEADER_CLIENT_INSTANCE_ID, aliceId)
                            .header(ClientInstanceInterceptor
                                    .HEADER_CLIENT_NAME, "Alice-Laptop")
                            .header("X-Forwarded-For", "198.51.100.10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.courseId").value("COMSW4156"));

            mockMvc.perform(get("/programs/CS_BS/requirements")
                            .param("catalogYear", "2025")
                            .header(ClientInstanceInterceptor
                                    .HEADER_CLIENT_INSTANCE_ID, bobId)
                            .header(ClientInstanceInterceptor
                                    .HEADER_CLIENT_NAME, "Bob-Laptop")
                            .header("X-Forwarded-For", "198.51.100.20"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.catalogYear").value(2025));

            final String planBody = "{\"programId\":\"CS_MS\","
                    + "\"catalogYear\":2026,"
                    + "\"plan\":{\"planId\":\"GRAD_PLAN\",\"semesters\":["
                    + "{\"term\":\"FALL2026\",\"courseIds\":[\"COMSW4156\"]}"
                    + "]}}";
            final String bobPlanBody = "{\"programId\":\"CS_BS\","
                    + "\"catalogYear\":2026,"
                    + "\"plan\":{\"planId\":\"GRAD_PLAN\",\"semesters\":["
                    + "{\"term\":\"SPRING2027\",\"courseIds\":[\"COMSW1004\"]}"
                    + "]}}";

            mockMvc.perform(post("/plans/saved")
                            .header(ClientInstanceInterceptor
                                    .HEADER_CLIENT_INSTANCE_ID, aliceId)
                            .header("X-Forwarded-For", "198.51.100.10")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(planBody))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.instanceId").value(aliceId));

            mockMvc.perform(post("/plans/saved")
                            .header(ClientInstanceInterceptor
                                    .HEADER_CLIENT_INSTANCE_ID, bobId)
                            .header("X-Forwarded-For", "198.51.100.20")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(bobPlanBody))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.instanceId").value(bobId));

            mockMvc.perform(get("/plans/saved")
                            .header(ClientInstanceInterceptor
                                    .HEADER_CLIENT_INSTANCE_ID, aliceId)
                            .header("X-Forwarded-For", "198.51.100.10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].programId").value("CS_MS"));

            mockMvc.perform(get("/plans/saved")
                            .header(ClientInstanceInterceptor
                                    .HEADER_CLIENT_INSTANCE_ID, bobId)
                            .header("X-Forwarded-For", "198.51.100.20"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].programId").value("CS_BS"));

            mockMvc.perform(delete("/plans/saved/GRAD_PLAN")
                            .header(ClientInstanceInterceptor
                                    .HEADER_CLIENT_INSTANCE_ID, bobId)
                            .header("X-Forwarded-For", "198.51.100.20"))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/plans/saved")
                            .header(ClientInstanceInterceptor
                                    .HEADER_CLIENT_INSTANCE_ID, aliceId)
                            .header("X-Forwarded-For", "198.51.100.10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1));

            mockMvc.perform(get("/clients/" + aliceId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.clientName").value("Alice-Laptop"))
                    .andExpect(jsonPath("$.clientHost").value("198.51.100.10"));
        } finally {
            if (jdbcTemplate != null) {
                jdbcTemplate.update(
                        "DELETE FROM saved_plan WHERE instance_id IN "
                                + "(?, ?, 'anon-127.0.0.1')",
                        aliceId, bobId);
                jdbcTemplate.update(
                        "DELETE FROM client_request_log WHERE instance_id IN "
                                + "(?, ?, 'anon-127.0.0.1')",
                        aliceId, bobId);
                jdbcTemplate.update(
                        "DELETE FROM client_instance WHERE instance_id IN "
                                + "(?, ?, 'anon-127.0.0.1')",
                        aliceId, bobId);
            }
        }
    }
}
