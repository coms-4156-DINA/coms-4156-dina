package com.dina.repository;

import com.dina.model.CandidatePlan;
import com.dina.model.ClientInstanceSummary;
import com.dina.model.ClientRequestEntry;
import com.dina.model.SavedPlanEntry;
import com.dina.model.SavedPlanRequest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/**
 * Thread-safe in-memory fallback implementation of
 * {@link ClientTrackingRepository} used when PostgreSQL is not configured.
 */
@Repository
public final class InMemoryClientTrackingRepository
        implements ClientTrackingRepository {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] In-memory client tracking fallback
    // -------------------------------------------------------------------------

    /** Maximum recent log entries retained per instance in memory. */
    private static final int MAX_RECENT_LOGS = 50;

    /** Map of instance ID to mutable tracked state. */
    private final Map<String, ClientState> clients = new ConcurrentHashMap<>();

    /** Map of instance ID to plan ID -> saved entry. */
    private final Map<String, Map<String, SavedPlanEntry>> savedPlans =
            new ConcurrentHashMap<>();

    @Override
    public void touchClient(
            final String instanceId,
            final String clientName,
            final String clientHost
    ) {
        if (instanceId == null || instanceId.isBlank()) {
            return;
        }
        final String now = Instant.now().toString();
        final ClientState state = clients.computeIfAbsent(
                instanceId, k -> new ClientState(instanceId, now));
        synchronized (state) {
            if (clientName != null && !clientName.isBlank()) {
                state.clientName = clientName;
            }
            if (clientHost != null && !clientHost.isBlank()) {
                state.clientHost = clientHost;
            }
            state.lastSeenAt = now;
        }
    }

    @Override
    public void recordRequest(
            final String instanceId,
            final String clientName,
            final String clientHost,
            final String method,
            final String endpoint,
            final int statusCode
    ) {
        if (instanceId == null || instanceId.isBlank()) {
            return;
        }
        final String now = Instant.now().toString();
        final ClientState state = clients.computeIfAbsent(
                instanceId, k -> new ClientState(instanceId, now));
        synchronized (state) {
            if (clientName != null && !clientName.isBlank()) {
                state.clientName = clientName;
            }
            if (clientHost != null && !clientHost.isBlank()) {
                state.clientHost = clientHost;
            }
            state.lastSeenAt = now;
            state.requestCount++;
            state.requests.add(0, new ClientRequestEntry(
                    method, endpoint, statusCode, now));
            if (state.requests.size() > MAX_RECENT_LOGS) {
                state.requests.remove(state.requests.size() - 1);
            }
        }
    }

    @Override
    public Optional<ClientInstanceSummary> getClientActivity(
            final String instanceId,
            final int limit
    ) {
        if (instanceId == null || instanceId.isBlank()) {
            return Optional.empty();
        }
        final ClientState state = clients.get(instanceId);
        if (state == null) {
            return Optional.empty();
        }
        return Optional.of(snapshot(state, limit));
    }

    @Override
    public List<ClientInstanceSummary> listClientInstances() {
        final List<ClientInstanceSummary> list = new ArrayList<>();
        for (final ClientState state : clients.values()) {
            list.add(snapshot(state, 5));
        }
        list.sort(Comparator.comparing(
                ClientInstanceSummary::getLastSeenAt).reversed());
        return list;
    }

    @Override
    public SavedPlanEntry savePlan(
            final String instanceId,
            final SavedPlanRequest request
    ) {
        touchClient(instanceId, null, null);
        final CandidatePlan copy = SavedPlanRequest.copyPlan(request.getPlan());
        final String normProgram =
                request.getProgramId().trim().toUpperCase(Locale.ROOT);
        final String now = Instant.now().toString();
        final SavedPlanEntry entry = new SavedPlanEntry(
                instanceId, copy.getPlanId(), normProgram,
                request.getCatalogYear(), copy, now);
        final Map<String, SavedPlanEntry> byPlan = savedPlans.computeIfAbsent(
                instanceId,
                k -> Collections.synchronizedMap(new LinkedHashMap<>()));
        byPlan.put(copy.getPlanId(), entry);
        return entry;
    }

    @Override
    public List<SavedPlanEntry> getSavedPlans(final String instanceId) {
        final Map<String, SavedPlanEntry> byPlan = savedPlans.get(instanceId);
        if (byPlan == null) {
            return List.of();
        }
        synchronized (byPlan) {
            return new ArrayList<>(byPlan.values());
        }
    }

    @Override
    public boolean deleteSavedPlan(
            final String instanceId,
            final String planId
    ) {
        final Map<String, SavedPlanEntry> byPlan = savedPlans.get(instanceId);
        if (byPlan == null || planId == null) {
            return false;
        }
        synchronized (byPlan) {
            return byPlan.remove(planId) != null;
        }
    }

    private ClientInstanceSummary snapshot(
            final ClientState state,
            final int limit
    ) {
        final int effectiveLimit = Math.max(0, limit);
        synchronized (state) {
            final int end = Math.min(effectiveLimit, state.requests.size());
            return new ClientInstanceSummary(
                    state.instanceId,
                    state.clientName,
                    state.clientHost,
                    state.firstSeenAt,
                    state.lastSeenAt,
                    state.requestCount,
                    new ArrayList<>(state.requests.subList(0, end)));
        }
    }

    /** Internal mutable state holder per client instance. */
    private static final class ClientState {

        /** Instance identifier. */
        private final String instanceId;

        /** First contact timestamp. */
        private final String firstSeenAt;

        /** Recent request entries newest first. */
        private final List<ClientRequestEntry> requests = new ArrayList<>();

        /** Optional friendly client name. */
        private String clientName;

        /** Last observed client host. */
        private String clientHost;

        /** Last seen timestamp. */
        private String lastSeenAt;

        /** Total logged requests. */
        private int requestCount;

        private ClientState(final String instanceId, final String now) {
            this.instanceId = instanceId;
            this.firstSeenAt = now;
            this.lastSeenAt = now;
        }
    }
}
