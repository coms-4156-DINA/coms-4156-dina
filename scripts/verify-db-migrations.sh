#!/usr/bin/env bash
set -euo pipefail

snapshot_sql="
SELECT
    (SELECT count(*) FROM university),
    (SELECT count(*) FROM course),
    (SELECT count(*) FROM course_prerequisite),
    (SELECT count(*) FROM course_offering_pattern),
    (SELECT count(*) FROM degree_program),
    (SELECT count(*) FROM degree_requirement),
    (
        SELECT md5(string_agg(
            table_name || ':' || row_data,
            E'\n' ORDER BY table_name, row_data
        ))
        FROM (
            SELECT 'university' AS table_name, to_jsonb(u)::text AS row_data
            FROM university AS u
            UNION ALL
            SELECT 'course', to_jsonb(c)::text FROM course AS c
            UNION ALL
            SELECT 'course_prerequisite', to_jsonb(p)::text
            FROM course_prerequisite AS p
            UNION ALL
            SELECT 'course_offering_pattern', to_jsonb(o)::text
            FROM course_offering_pattern AS o
            UNION ALL
            SELECT 'degree_program', to_jsonb(d)::text
            FROM degree_program AS d
            UNION ALL
            SELECT 'degree_requirement', to_jsonb(r)::text
            FROM degree_requirement AS r
        ) AS fixture_rows
    );
"

docker compose up -d db
docker compose run --rm migrate migrate
first=$(docker compose exec -T db sh -c \
    'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At -F "|" -c "$1"' \
    sh "$snapshot_sql")
docker compose run --rm migrate migrate
second=$(docker compose exec -T db sh -c \
    'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -At -F "|" -c "$1"' \
    sh "$snapshot_sql")

expected_counts='1|50|10|60|3|21'
first_counts=${first%|*}
if [[ "$first_counts" != "$expected_counts" ]]; then
    printf 'Fixture counts differ. Expected %s, got %s.\n' \
        "$expected_counts" "$first_counts" >&2
    exit 1
fi

if [[ "$first" != "$second" ]]; then
    printf 'Fixture rows changed after the second Flyway run.\n' >&2
    exit 1
fi

printf 'Fixture counts match and the Flyway rerun preserved all rows.\n'
