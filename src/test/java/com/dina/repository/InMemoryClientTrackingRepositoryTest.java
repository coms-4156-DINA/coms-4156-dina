package com.dina.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dina.model.CandidatePlan;
import com.dina.model.ClientInstanceSummary;
import com.dina.model.PlanSemester;
import com.dina.model.SavedPlanEntry;
import com.dina.model.SavedPlanRequest;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link InMemoryClientTrackingRepository}.
 */
public final class InMemoryClientTrackingRepositoryTest {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] In-memory multi-client unit tests
    // -------------------------------------------------------------------------

    /** Repository instance under test. */
    private InMemoryClientTrackingRepository repository;

    /**
     * Initializes a fresh repository before each test.
     */
    @BeforeEach
    public void setUp() {
        repository = new InMemoryClientTrackingRepository();
    }

    /**
     * Tests separate instances track request logs and saved plans cleanly.
     */
    @Test
    public void testMultiInstanceIsolationAndHistory() {
        repository.touchClient(null, "ignored", "1.1.1.1");
        repository.recordRequest(" ", "ignored", "1.1.1.1", "GET", "/", 200);
        assertTrue(repository.listClientInstances().isEmpty());

        repository.recordRequest(
                "inst-1", "CLI-Alpha", "10.0.0.1", "GET", "/courses", 200);
        repository.recordRequest(
                "inst-1", null, null, "POST", "/plans/generation", 200);
        repository.recordRequest(
                "inst-2", "CLI-Beta", "10.0.0.2", "POST", "/degree-audit", 404);

        final ClientInstanceSummary one =
                repository.getClientActivity("inst-1", 1).orElseThrow();
        assertEquals(2, one.getRequestCount());
        assertEquals("CLI-Alpha", one.getClientName());
        assertEquals(1, one.getRecentRequests().size());
        assertEquals("/plans/generation", one.getRecentRequests().get(0)
                .getEndpoint());

        final ClientInstanceSummary zeroLimit =
                repository.getClientActivity("inst-1", 0).orElseThrow();
        assertTrue(zeroLimit.getRecentRequests().isEmpty());
        assertFalse(repository.getClientActivity("unknown", 5).isPresent());
        assertEquals(2, repository.listClientInstances().size());
    }

    /**
     * Tests saved plan scoping and deletion isolation across client instances.
     */
    @Test
    public void testSavedPlanScoping() {
        final CandidatePlan planA = new CandidatePlan("PLAN_X", List.of(
                new PlanSemester("FALL2026", List.of("COMSW4156"))));
        final CandidatePlan planB = new CandidatePlan("PLAN_X", List.of(
                new PlanSemester("SPRING2027", List.of("COMSW4118"))));

        final SavedPlanEntry entryA = repository.savePlan("alice",
                new SavedPlanRequest("cs_ms", 2026, planA));
        repository.savePlan("bob",
                new SavedPlanRequest("cs_bs", null, planB));

        assertEquals("CS_MS", entryA.getProgramId());
        assertEquals(1, repository.getSavedPlans("alice").size());
        assertEquals(1, repository.getSavedPlans("bob").size());
        assertTrue(repository.getSavedPlans("carol").isEmpty());

        assertFalse(repository.deleteSavedPlan("carol", "PLAN_X"));
        assertFalse(repository.deleteSavedPlan("alice", null));
        assertTrue(repository.deleteSavedPlan("alice", "PLAN_X"));
        assertTrue(repository.getSavedPlans("alice").isEmpty());
        assertEquals(1, repository.getSavedPlans("bob").size());
    }
}
