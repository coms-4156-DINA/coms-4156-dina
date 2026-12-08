CREATE TABLE IF NOT EXISTS client_instance (
    instance_id text PRIMARY KEY CHECK (btrim(instance_id) <> ''),
    client_name text,
    client_host text,
    first_seen_at timestamptz NOT NULL DEFAULT now(),
    last_seen_at timestamptz NOT NULL DEFAULT now(),
    request_count integer NOT NULL DEFAULT 0 CHECK (request_count >= 0)
);

CREATE TABLE IF NOT EXISTS client_request_log (
    log_id bigserial PRIMARY KEY,
    instance_id text NOT NULL,
    http_method text NOT NULL CHECK (btrim(http_method) <> ''),
    endpoint text NOT NULL CHECK (btrim(endpoint) <> ''),
    status_code integer NOT NULL,
    recorded_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (instance_id)
        REFERENCES client_instance (instance_id)
);

CREATE INDEX IF NOT EXISTS idx_client_request_log_instance
    ON client_request_log (instance_id, log_id DESC);

CREATE TABLE IF NOT EXISTS saved_plan (
    plan_entry_id bigserial PRIMARY KEY,
    instance_id text NOT NULL,
    plan_id text NOT NULL CHECK (btrim(plan_id) <> ''),
    program_id text NOT NULL CHECK (btrim(program_id) <> ''),
    catalog_year integer,
    plan_payload jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (instance_id, plan_id),
    FOREIGN KEY (instance_id)
        REFERENCES client_instance (instance_id)
);
