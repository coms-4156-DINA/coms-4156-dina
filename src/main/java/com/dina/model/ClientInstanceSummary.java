package com.dina.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Summarizes activity tracked for a distinct client instance.
 */
public final class ClientInstanceSummary {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Immutable client activity DTO
    // -------------------------------------------------------------------------

    /** Unique client instance identifier. */
    private final String instanceId;

    /** Optional human-friendly client name header. */
    private final String clientName;

    /** Remote client host address observed on last contact. */
    private final String clientHost;

    /** Timestamp when this instance was first seen. */
    private final String firstSeenAt;

    /** Timestamp when this instance was most recently seen. */
    private final String lastSeenAt;

    /** Total requests processed from this instance. */
    private final int requestCount;

    /** Recent request log entries scoped to this instance. */
    private final List<ClientRequestEntry> recentRequests;

    /**
     * Constructs an immutable client instance summary.
     *
     * @param instanceId client instance identifier
     * @param clientName client name
     * @param clientHost remote host string
     * @param firstSeenAt first contact ISO-8601 timestamp
     * @param lastSeenAt latest contact ISO-8601 timestamp
     * @param requestCount total request count
     * @param recentRequests recent request entries
     */
    public ClientInstanceSummary(
            final String instanceId,
            final String clientName,
            final String clientHost,
            final String firstSeenAt,
            final String lastSeenAt,
            final int requestCount,
            final List<ClientRequestEntry> recentRequests
    ) {
        this.instanceId = instanceId;
        this.clientName = clientName;
        this.clientHost = clientHost;
        this.firstSeenAt = firstSeenAt;
        this.lastSeenAt = lastSeenAt;
        this.requestCount = requestCount;
        this.recentRequests = (recentRequests == null)
                ? List.of() : new ArrayList<>(recentRequests);
    }

    /**
     * Gets client instance ID.
     *
     * @return client instance ID
     */
    public String getInstanceId() {
        return instanceId;
    }

    /**
     * Gets client name.
     *
     * @return client name
     */
    public String getClientName() {
        return clientName;
    }

    /**
     * Gets remote client host.
     *
     * @return remote host string
     */
    public String getClientHost() {
        return clientHost;
    }

    /**
     * Gets first-seen timestamp.
     *
     * @return ISO-8601 timestamp
     */
    public String getFirstSeenAt() {
        return firstSeenAt;
    }

    /**
     * Gets last-seen timestamp.
     *
     * @return ISO-8601 timestamp
     */
    public String getLastSeenAt() {
        return lastSeenAt;
    }

    /**
     * Gets total logged request count.
     *
     * @return request count
     */
    public int getRequestCount() {
        return requestCount;
    }

    /**
     * Gets recent request log entries.
     *
     * @return unmodifiable list of recent requests
     */
    public List<ClientRequestEntry> getRecentRequests() {
        return Collections.unmodifiableList(recentRequests);
    }
}
