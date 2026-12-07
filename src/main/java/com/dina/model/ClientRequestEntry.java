package com.dina.model;

/**
 * Represents a single HTTP request logged for a tracked client instance.
 */
public final class ClientRequestEntry {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Client request log entry DTO
    // -------------------------------------------------------------------------

    /** HTTP verb of the request. */
    private final String httpMethod;

    /** Request URI path invoked by the client. */
    private final String endpoint;

    /** HTTP status code returned by the service. */
    private final int statusCode;

    /** ISO-8601 timestamp when the request was recorded. */
    private final String recordedAt;

    /**
     * Constructs a recorded client request entry.
     *
     * @param httpMethod HTTP method (e.g., GET, POST)
     * @param endpoint request URI path
     * @param statusCode HTTP response status code
     * @param recordedAt ISO-8601 timestamp string
     */
    public ClientRequestEntry(
            final String httpMethod,
            final String endpoint,
            final int statusCode,
            final String recordedAt
    ) {
        this.httpMethod = httpMethod;
        this.endpoint = endpoint;
        this.statusCode = statusCode;
        this.recordedAt = recordedAt;
    }

    /**
     * Gets HTTP method.
     *
     * @return HTTP method
     */
    public String getHttpMethod() {
        return httpMethod;
    }

    /**
     * Gets request endpoint path.
     *
     * @return request URI path
     */
    public String getEndpoint() {
        return endpoint;
    }

    /**
     * Gets HTTP status code returned.
     *
     * @return HTTP status code
     */
    public int getStatusCode() {
        return statusCode;
    }

    /**
     * Gets recorded timestamp string.
     *
     * @return ISO-8601 timestamp
     */
    public String getRecordedAt() {
        return recordedAt;
    }
}
