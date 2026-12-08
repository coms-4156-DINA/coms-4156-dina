# DINA Independent Multi-Instance Client

## What It Does
`client/dina_client.py` is a standalone, zero-dependency Python 3 academic planning CLI client that communicates strictly over DINA's documented HTTP/JSON REST API (`GET /courses`, `GET /courses/{courseId}`, `GET /programs/{programId}/requirements`, `POST /plans/validation`, `POST /degree-audit`, `POST /plans/generation`, `POST /plans/comparison`, plus optional client-workspace persistence via `/plans/saved` and `/clients/me`).

It contains **zero shared backend code** and **zero direct database access**, so it works against any service implementing the same documented endpoints.

## Prerequisites & Build / Run
No compilation or third-party `pip` install is required — only Python 3.9+.

Run interactively against the cloud deployment (or `http://localhost:8080` locally):
```bash
python client/dina_client.py --base-url https://<CLOUD_RUN_URL>
```

Run two simultaneous client instances simulating different machines/users:
```bash
# Terminal 1 (Machine / User A)
python client/dina_client.py --base-url https://<CLOUD_RUN_URL> \
  --instance-id alice-macbook --client-name Alice-CLI --mode demo --program CS_MS --save-plan-id MY_PLAN

# Terminal 2 (Machine / User B)
python client/dina_client.py --base-url https://<CLOUD_RUN_URL> \
  --instance-id bob-thinkpad --client-name Bob-CLI --mode demo --program CS_BS --save-plan-id MY_PLAN
```

## How the Service Distinguishes Multiple Simultaneous Clients
- Every client instance generates a unique `X-Client-Instance-Id` (`<hostname>-<pid>-<uuid>`) or accepts `--instance-id` plus optional `X-Client-Name`, and the server inspects `X-Forwarded-For` / remote address.
- If a caller omits `X-Client-Instance-Id`, `ClientInstanceInterceptor` assigns a deterministic fallback (`anon-<clientHost>`).
- In PostgreSQL (`V3`), requests are logged atomically per `instance_id` in `client_instance` and `client_request_log`, and saved plans in `saved_plan` are uniquely keyed by `(instance_id, plan_id)`. Two clients can save/edit/delete plans named `MY_PLAN` concurrently without overwriting or seeing each other's data.

## End-to-End Automated Test Suite
```bash
python client/e2e_client_test.py --base-url https://<CLOUD_RUN_URL>
```
Executes catalog filtering (`200`/`404`), versioned degree requirements (`2025` vs `2020` `404`), schedule validation (`TIME_CONFLICT` + failed-course `UNMET_PREREQUISITE`), Op 4->Op 5 plan generation & comparison, Op 3 degree audit, concurrent two-instance subprocess saves with colliding `planId`, cross-instance `GET /plans/saved` isolation, `/clients/me` verification, and cleanup.

## Manual E2E Verification Checklist
1. **Start two client sessions against the Cloud Run URL:**
   - Session A: `python client/dina_client.py --base-url https://<CLOUD_RUN_URL> --instance-id demo-a --mode interactive`
   - Session B: `python client/dina_client.py --base-url https://<CLOUD_RUN_URL> --instance-id demo-b --mode interactive`
2. **Session A — Search & Requirements:** Choose `1` (`department=COMS`, `term=FALL`, leave keyword blank) -> verify HTTP `200` lists `COMSW1004`–`COMSW4701`. Choose `3` (`CS_BS`, catalog year `2025`) -> verify `COMSW4156` is in electives, not required.
3. **Session A — Validation Boundary:** Choose `4` with `COMSW1004,COMSW4156` -> verify HTTP `200` with `valid: false` and `TIME_CONFLICT`.
4. **Session A — Generate, Compare & Save:** Choose `6` (`CS_BS`, `4` semesters, completed=`COMSW1004,COMSW3134`, `y` to save recommended plan) -> verify HTTP `200` generates valid plans, compares them, and saves (`HTTP 201`) under `demo-a`.
5. **Session B — Isolation Check:** In Session B, choose `7` (`View saved plans / instance activity`) -> verify `demo-b` sees `[]` (zero cross-contamination from `demo-a`), while Session A choice `7` returns its saved plan and request count.
