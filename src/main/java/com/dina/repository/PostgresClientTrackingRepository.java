package com.dina.repository;

import com.dina.model.CandidatePlan;
import com.dina.model.ClientInstanceSummary;
import com.dina.model.ClientRequestEntry;
import com.dina.model.SavedPlanEntry;
import com.dina.model.SavedPlanRequest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * PostgreSQL-backed implementation of {@link ClientTrackingRepository}.
 */
@Repository
@Primary
@ConditionalOnExpression("!'${spring.datasource.url:}'.trim().isEmpty()")
public final class PostgresClientTrackingRepository
        implements ClientTrackingRepository {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] PostgreSQL client tracking repo
    // -------------------------------------------------------------------------

    /** SQL registering or refreshing client presence metadata. */
    private static final String SQL_TOUCH_CLIENT =
            "INSERT INTO client_instance "
            + "(instance_id, client_name, client_host, "
            + "first_seen_at, last_seen_at, request_count) "
            + "VALUES (?, ?, ?, now(), now(), 0) "
            + "ON CONFLICT (instance_id) DO UPDATE SET "
            + "client_name = COALESCE(EXCLUDED.client_name, "
            + "client_instance.client_name), "
            + "client_host = COALESCE(EXCLUDED.client_host, "
            + "client_instance.client_host), "
            + "last_seen_at = now()";

    /** SQL incrementing client request count atomically. */
    private static final String SQL_UPSERT_REQUEST_COUNT =
            "INSERT INTO client_instance "
            + "(instance_id, client_name, client_host, "
            + "first_seen_at, last_seen_at, request_count) "
            + "VALUES (?, ?, ?, now(), now(), 1) "
            + "ON CONFLICT (instance_id) DO UPDATE SET "
            + "client_name = COALESCE(EXCLUDED.client_name, "
            + "client_instance.client_name), "
            + "client_host = COALESCE(EXCLUDED.client_host, "
            + "client_instance.client_host), "
            + "last_seen_at = now(), "
            + "request_count = client_instance.request_count + 1";

    /** SQL inserting an audited request entry for a client instance. */
    private static final String SQL_INSERT_REQUEST_LOG =
            "INSERT INTO client_request_log "
            + "(instance_id, http_method, endpoint, status_code) "
            + "VALUES (?, ?, ?, ?)";

    /** SQL retrieving one client instance metadata row. */
    private static final String SQL_FIND_CLIENT =
            "SELECT instance_id, client_name, client_host, "
            + "first_seen_at, last_seen_at, request_count "
            + "FROM client_instance WHERE instance_id = ?";

    /** SQL retrieving recent request log rows for one client instance. */
    private static final String SQL_FIND_REQUESTS =
            "SELECT http_method, endpoint, status_code, recorded_at "
            + "FROM client_request_log WHERE instance_id = ? "
            + "ORDER BY log_id DESC LIMIT ?";

    /** SQL listing all tracked client instances newest first. */
    private static final String SQL_LIST_CLIENTS =
            "SELECT instance_id, client_name, client_host, "
            + "first_seen_at, last_seen_at, request_count "
            + "FROM client_instance ORDER BY last_seen_at DESC";

    /** SQL upserting a saved candidate plan scoped to a client instance. */
    private static final String SQL_UPSERT_SAVED_PLAN =
            "INSERT INTO saved_plan "
            + "(instance_id, plan_id, program_id, catalog_year, plan_payload) "
            + "VALUES (?, ?, ?, ?, CAST(? AS jsonb)) "
            + "ON CONFLICT (instance_id, plan_id) DO UPDATE SET "
            + "program_id = EXCLUDED.program_id, "
            + "catalog_year = EXCLUDED.catalog_year, "
            + "plan_payload = EXCLUDED.plan_payload, "
            + "created_at = now() "
            + "RETURNING created_at";

    /** SQL listing saved plans owned by a client instance. */
    private static final String SQL_FIND_SAVED_PLANS =
            "SELECT instance_id, plan_id, program_id, catalog_year, "
            + "plan_payload::text AS plan_json, created_at "
            + "FROM saved_plan WHERE instance_id = ? "
            + "ORDER BY created_at DESC, plan_entry_id DESC";

    /** SQL deleting one saved plan owned by a client instance. */
    private static final String SQL_DELETE_SAVED_PLAN =
            "DELETE FROM saved_plan WHERE instance_id = ? AND plan_id = ?";

    /** Default recent request count returned per summary in list view. */
    private static final int LIST_RECENT_LIMIT = 5;

    /** JDBC template executing SQL queries. */
    private final JdbcTemplate jdbcTemplate;

    /** Transaction template for atomic client tracking updates. */
    private final TransactionTemplate transactionTemplate;

    /** Jackson mapper serializing plan JSON payloads. */
    private final ObjectMapper objectMapper;

    /**
     * Constructs PostgresClientTrackingRepository.
     *
     * @param jdbcTemplate active PostgreSQL JDBC template
     * @param transactionTemplate programmatic transaction template
     * @param objectMapper Jackson JSON mapper
     */
    @SuppressFBWarnings(
            value = "EI_EXPOSE_REP2",
            justification = "Spring-managed singleton beans"
    )
    public PostgresClientTrackingRepository(
            final JdbcTemplate jdbcTemplate,
            final TransactionTemplate transactionTemplate,
            final ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void touchClient(
            final String instanceId,
            final String clientName,
            final String clientHost
    ) {
        if (instanceId == null || instanceId.isBlank()) {
            return;
        }
        jdbcTemplate.update(SQL_TOUCH_CLIENT, ps -> {
            ps.setString(1, instanceId);
            ps.setObject(2, blankToNull(clientName), Types.VARCHAR);
            ps.setObject(3, blankToNull(clientHost), Types.VARCHAR);
        });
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
        transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.update(SQL_UPSERT_REQUEST_COUNT, ps -> {
                ps.setString(1, instanceId);
                ps.setObject(2, blankToNull(clientName), Types.VARCHAR);
                ps.setObject(3, blankToNull(clientHost), Types.VARCHAR);
            });
            jdbcTemplate.update(
                    SQL_INSERT_REQUEST_LOG,
                    instanceId, method, endpoint, statusCode);
        });
    }

    @Override
    public Optional<ClientInstanceSummary> getClientActivity(
            final String instanceId,
            final int limit
    ) {
        if (instanceId == null || instanceId.isBlank()) {
            return Optional.empty();
        }
        final int effectiveLimit = Math.max(0, limit);
        final List<ClientInstanceSummary> rows = jdbcTemplate.query(
                SQL_FIND_CLIENT,
                ps -> ps.setString(1, instanceId),
                (rs, rowNum) -> {
                    final List<ClientRequestEntry> recent =
                            fetchRecentRequests(instanceId, effectiveLimit);
                    return new ClientInstanceSummary(
                            rs.getString("instance_id"),
                            rs.getString("client_name"),
                            rs.getString("client_host"),
                            formatTimestamp(rs.getObject(
                                    "first_seen_at", OffsetDateTime.class)),
                            formatTimestamp(rs.getObject(
                                    "last_seen_at", OffsetDateTime.class)),
                            rs.getInt("request_count"),
                            recent);
                });
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    @Override
    public List<ClientInstanceSummary> listClientInstances() {
        return jdbcTemplate.query(
                SQL_LIST_CLIENTS,
                (rs, rowNum) -> {
                    final String id = rs.getString("instance_id");
                    final List<ClientRequestEntry> recent =
                            fetchRecentRequests(id, LIST_RECENT_LIMIT);
                    return new ClientInstanceSummary(
                            id,
                            rs.getString("client_name"),
                            rs.getString("client_host"),
                            formatTimestamp(rs.getObject(
                                    "first_seen_at", OffsetDateTime.class)),
                            formatTimestamp(rs.getObject(
                                    "last_seen_at", OffsetDateTime.class)),
                            rs.getInt("request_count"),
                            recent);
                });
    }

    @Override
    public SavedPlanEntry savePlan(
            final String instanceId,
            final SavedPlanRequest request
    ) {
        final CandidatePlan copy = SavedPlanRequest.copyPlan(request.getPlan());
        final String normProgram =
                request.getProgramId().trim().toUpperCase(Locale.ROOT);
        final String json = toJson(copy);
        final String createdAt = transactionTemplate.execute(status -> {
            touchClient(instanceId, null, null);
            final List<OffsetDateTime> timestamps = jdbcTemplate.query(
                    SQL_UPSERT_SAVED_PLAN,
                    ps -> {
                        ps.setString(1, instanceId);
                        ps.setString(2, copy.getPlanId());
                        ps.setString(3, normProgram);
                        ps.setObject(
                                4, request.getCatalogYear(), Types.INTEGER);
                        ps.setString(5, json);
                    },
                    (rs, rowNum) -> rs.getObject(
                            "created_at", OffsetDateTime.class));
            return timestamps.isEmpty()
                    ? "" : formatTimestamp(timestamps.get(0));
        });
        return new SavedPlanEntry(
                instanceId, copy.getPlanId(), normProgram,
                request.getCatalogYear(), copy, createdAt);
    }

    @Override
    public List<SavedPlanEntry> getSavedPlans(final String instanceId) {
        if (instanceId == null || instanceId.isBlank()) {
            return List.of();
        }
        return jdbcTemplate.query(
                SQL_FIND_SAVED_PLANS,
                ps -> ps.setString(1, instanceId),
                (rs, rowNum) -> {
                    final Integer yearObj = rs.getObject(
                            "catalog_year", Integer.class);
                    final CandidatePlan plan =
                            fromJson(rs.getString("plan_json"));
                    return new SavedPlanEntry(
                            rs.getString("instance_id"),
                            rs.getString("plan_id"),
                            rs.getString("program_id"),
                            yearObj,
                            plan,
                            formatTimestamp(rs.getObject(
                                    "created_at", OffsetDateTime.class)));
                });
    }

    @Override
    public boolean deleteSavedPlan(
            final String instanceId,
            final String planId
    ) {
        if (instanceId == null || planId == null) {
            return false;
        }
        final Boolean removed = transactionTemplate.execute(status ->
                jdbcTemplate.update(
                        SQL_DELETE_SAVED_PLAN, instanceId, planId) > 0);
        return Boolean.TRUE.equals(removed);
    }

    private List<ClientRequestEntry> fetchRecentRequests(
            final String instanceId,
            final int limit
    ) {
        if (limit <= 0) {
            return List.of();
        }
        return jdbcTemplate.query(
                SQL_FIND_REQUESTS,
                ps -> {
                    ps.setString(1, instanceId);
                    ps.setInt(2, limit);
                },
                (rs, rowNum) -> new ClientRequestEntry(
                        rs.getString("http_method"),
                        rs.getString("endpoint"),
                        rs.getInt("status_code"),
                        formatTimestamp(rs.getObject(
                                "recorded_at", OffsetDateTime.class))));
    }

    private String blankToNull(final String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private String formatTimestamp(final OffsetDateTime dt) {
        return dt == null ? "" : dt.toInstant().toString();
    }

    private String toJson(final CandidatePlan plan) {
        try {
            return objectMapper.writeValueAsString(plan);
        } catch (final JsonProcessingException e) {
            throw new IllegalStateException(
                    "Unable to serialize CandidatePlan JSON", e);
        }
    }

    private CandidatePlan fromJson(final String rawJson) {
        try {
            return objectMapper.readValue(rawJson, CandidatePlan.class);
        } catch (final JsonProcessingException e) {
            throw new IllegalStateException(
                    "Unable to deserialize CandidatePlan JSON", e);
        }
    }
}
