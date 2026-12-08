package com.dina.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dina.config.ClientInstanceInterceptor;
import com.dina.model.CandidatePlan;
import com.dina.model.ClientInstanceSummary;
import com.dina.model.ClientRequestEntry;
import com.dina.model.DegreeProgram;
import com.dina.model.PlanSemester;
import com.dina.model.SavedPlanEntry;
import com.dina.repository.ClientTrackingRepository;
import com.dina.repository.CourseRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Controller API tests for {@link ClientWorkspaceController}.
 */
@WebMvcTest(ClientWorkspaceController.class)
public final class ClientWorkspaceControllerTest {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Client workspace MockMvc tests
    // -------------------------------------------------------------------------

    /** MockMvc test client. */
    @Autowired
    private MockMvc mockMvc;

    /** Mocked client tracking repository. */
    @MockBean
    private ClientTrackingRepository clientTrackingRepository;

    /** Mocked catalog repository. */
    @MockBean
    private CourseRepository courseRepository;

    /**
     * Tests GET /clients lists tracked instances and echoes instance header.
     *
     * @throws Exception on MockMvc error
     */
    @Test
    public void testListClients() throws Exception {
        final ClientInstanceSummary s1 = new ClientInstanceSummary(
                "cli-1", "AliceCLI", "10.0.0.1",
                "2026-12-07T00:00:00Z", "2026-12-07T00:01:00Z", 2,
                List.of(new ClientRequestEntry(
                        "GET", "/courses", 200, "2026-12-07T00:01:00Z")));
        when(clientTrackingRepository.listClientInstances())
                .thenReturn(List.of(s1));

        mockMvc.perform(get("/clients")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "cli-1"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        ClientInstanceInterceptor.HEADER_CLIENT_INSTANCE_ID,
                        "cli-1"))
                .andExpect(jsonPath("$[0].instanceId").value("cli-1"))
                .andExpect(jsonPath("$[0].requestCount").value(2));
    }

    /**
     * Tests GET /clients/me valid, missing, and boundary limit values.
     *
     * @throws Exception on MockMvc error
     */
    @Test
    public void testGetMyClientActivityAndBoundaries() throws Exception {
        final ClientInstanceSummary summary = new ClientInstanceSummary(
                "alice-laptop", "CLI", "192.168.1.10",
                "2026-12-07T00:00:00Z", "2026-12-07T00:02:00Z", 1, List.of());
        when(clientTrackingRepository.getClientActivity("alice-laptop", 20))
                .thenReturn(Optional.of(summary));

        mockMvc.perform(get("/clients/me")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "alice-laptop")
                        .header("X-Forwarded-For", "192.168.1.10, 10.0.0.1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.instanceId").value("alice-laptop"));

        mockMvc.perform(get("/clients/me")
                        .param("limit", "0")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "alice-laptop"))
                .andExpect(status().isBadRequest());

        when(clientTrackingRepository.getClientActivity("anon-127.0.0.1", 20))
                .thenReturn(Optional.empty());
        mockMvc.perform(get("/clients/me"))
                .andExpect(status().isNotFound())
                .andExpect(header().string(
                        ClientInstanceInterceptor.HEADER_CLIENT_INSTANCE_ID,
                        "anon-127.0.0.1"));
    }

    /**
     * Tests GET /clients/{instanceId} for found, unknown, and invalid limit.
     *
     * @throws Exception on MockMvc error
     */
    @Test
    public void testGetClientById() throws Exception {
        final ClientInstanceSummary summary = new ClientInstanceSummary(
                "bob-laptop", "CLI", "10.0.0.2",
                "2026-12-07T00:00:00Z", "2026-12-07T00:02:00Z", 3, List.of());
        when(clientTrackingRepository.getClientActivity("bob-laptop", 5))
                .thenReturn(Optional.of(summary));

        mockMvc.perform(get("/clients/bob-laptop").param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestCount").value(3));

        mockMvc.perform(get("/clients/bob-laptop").param("limit", "-1"))
                .andExpect(status().isBadRequest());

        when(clientTrackingRepository.getClientActivity("missing", 20))
                .thenReturn(Optional.empty());
        mockMvc.perform(get("/clients/missing"))
                .andExpect(status().isNotFound());
    }

    /**
     * Tests saving, listing, and deleting saved plans per client instance.
     *
     * @throws Exception on MockMvc error
     */
    @Test
    public void testSavedPlanLifecycleAndPartitions() throws Exception {
        final DegreeProgram csMs = new DegreeProgram(
                "CS_MS", "MS CS", 2026, 30, List.of("COMSW4156"),
                List.of(), "B-");
        when(courseRepository.findProgramById("CS_MS", 2026))
                .thenReturn(Optional.of(csMs));
        when(courseRepository.findProgramById("UNKNOWN", null))
                .thenReturn(Optional.empty());

        final CandidatePlan plan = new CandidatePlan("MY_PLAN", List.of(
                new PlanSemester("FALL2026", List.of("COMSW4156"))));
        final SavedPlanEntry saved = new SavedPlanEntry(
                "cli-a", "MY_PLAN", "CS_MS", 2026, plan,
                "2026-12-07T00:05:00Z");
        when(clientTrackingRepository.savePlan(eq("cli-a"), any()))
                .thenReturn(saved);
        when(clientTrackingRepository.getSavedPlans("cli-a"))
                .thenReturn(List.of(saved));
        when(clientTrackingRepository.deleteSavedPlan("cli-a", "MY_PLAN"))
                .thenReturn(true);
        when(clientTrackingRepository.deleteSavedPlan("cli-b", "MY_PLAN"))
                .thenReturn(false);

        final String validJson = "{\"programId\":\"CS_MS\","
                + "\"catalogYear\":2026,"
                + "\"plan\":{\"planId\":\"MY_PLAN\",\"semesters\":["
                + "{\"term\":\"FALL2026\",\"courseIds\":[\"COMSW4156\"]}]}}";
        mockMvc.perform(post("/plans/saved")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "cli-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.instanceId").value("cli-a"))
                .andExpect(jsonPath("$.planId").value("MY_PLAN"));

        mockMvc.perform(get("/plans/saved")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "cli-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].programId").value("CS_MS"));

        mockMvc.perform(delete("/plans/saved/MY_PLAN")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "cli-a"))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/plans/saved/MY_PLAN")
                        .header(ClientInstanceInterceptor
                                .HEADER_CLIENT_INSTANCE_ID, "cli-b"))
                .andExpect(status().isNotFound());

        // Bad requests: missing programId, missing planId, non-positive year
        mockMvc.perform(post("/plans/saved")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"programId\":\" \",\"plan\":{\"planId\":"
                                + "\"P1\",\"semesters\":[]}}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/plans/saved")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"programId\":\"CS_MS\",\"catalogYear\":0,"
                                + "\"plan\":{\"planId\":\"P1\","
                                + "\"semesters\":[]}}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/plans/saved")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"programId\":\"UNKNOWN\",\"plan\":"
                                + "{\"planId\":\"P1\",\"semesters\":[]}}"))
                .andExpect(status().isNotFound());
    }
}
