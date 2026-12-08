package com.dina.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.dina.model.CandidatePlan;
import com.dina.model.Course;
import com.dina.model.DegreeProgram;
import com.dina.model.PlanSemester;
import com.dina.model.SavedPlanRequest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Unit tests covering edge guards, blank-input short-circuits, and JSON error
 * handling for {@link PostgresCourseRepository} and
 * {@link PostgresClientTrackingRepository}.
 */
public final class PostgresRepositoriesUnitTest {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Postgres repo edge-guard unit tests
    // -------------------------------------------------------------------------

    /**
     * Tests PostgresCourseRepository blank-ID guards and blank universityId
     * default handling without invoking JDBC.
     */
    @Test
    public void testPostgresCourseRepositoryNullAndBlankGuards() {
        final JdbcTemplate jdbc = mock(JdbcTemplate.class);
        final TransactionTemplate tx = mock(TransactionTemplate.class);
        final PostgresCourseRepository repo =
                new PostgresCourseRepository(jdbc, tx, " ");

        assertFalse(repo.findCourseById(null).isPresent());
        assertFalse(repo.findCourseById(" ").isPresent());
        assertFalse(repo.findProgramById(null, null).isPresent());
        assertFalse(repo.findProgramById("  ", 2026).isPresent());

        repo.saveCourse(null);
        repo.saveCourse(new Course(
                " ", "COMS", 1004, "Intro", 3, List.of()));
        repo.saveProgram(null);
        repo.saveProgram(new DegreeProgram(
                " ", "Program", 2026, 30, List.of(), List.of(), "C-"));

        verifyNoInteractions(jdbc);
    }

    /**
     * Tests PostgresClientTrackingRepository guards, zero-limit handling, and
     * JSON serialization failure propagation.
     *
     * @throws Exception on Mockito checked stubbing setup
     */
    @Test
    public void testPostgresClientTrackingGuardsAndJsonErrors()
            throws Exception {
        final JdbcTemplate jdbc = mock(JdbcTemplate.class);
        final TransactionTemplate tx = mock(TransactionTemplate.class);
        final ObjectMapper failingMapper = mock(ObjectMapper.class);
        final PostgresClientTrackingRepository repo =
                new PostgresClientTrackingRepository(jdbc, tx, failingMapper);

        repo.touchClient(null, "n", "h");
        repo.touchClient(" ", "n", "h");
        repo.recordRequest(null, "n", "h", "GET", "/", 200);
        repo.recordRequest(" ", "n", "h", "GET", "/", 200);

        assertFalse(repo.getClientActivity(null, 5).isPresent());
        assertFalse(repo.getClientActivity(" ", 5).isPresent());
        assertTrue(repo.getSavedPlans(null).isEmpty());
        assertTrue(repo.getSavedPlans(" ").isEmpty());
        assertFalse(repo.deleteSavedPlan(null, "P1"));
        assertFalse(repo.deleteSavedPlan("cli", null));
        verifyNoInteractions(jdbc);

        when(failingMapper.writeValueAsString(any()))
                .thenThrow(new StubJsonException("boom"));
        final CandidatePlan plan = new CandidatePlan("P1", List.of(
                new PlanSemester("FALL2026", List.of("COMSW4156"))));
        assertThrows(IllegalStateException.class, () -> repo.savePlan(
                "cli", new SavedPlanRequest("CS_MS", 2026, plan)));

        when(jdbc.query(
                anyString(), any(PreparedStatementSetter.class),
                ArgumentMatchers.<RowMapper<Object>>any()))
                .thenReturn(List.of());
        assertTrue(repo.getClientActivity("cli", 0).isEmpty());
        assertEquals(0, repo.getClientActivity("cli", -2).stream().count());
    }

    /** Concrete JsonProcessingException subclass for unit testing. */
    private static final class StubJsonException
            extends JsonProcessingException {

        private static final long serialVersionUID = 1L;

        private StubJsonException(final String msg) {
            super(msg);
        }
    }
}
