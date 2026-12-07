#!/usr/bin/env python3
"""
End-to-End Automated Test Suite driving the independent DINA CLI client
against a live DINA service instance (local or Cloud Run) over HTTP/JSON.

[AI-Assisted: Claude 5 Sonnet] Automated E2E test harness and concurrent
multi-instance subprocess driver.
"""

from __future__ import annotations

import argparse
import concurrent.futures
import json
import os
import subprocess
import sys
import uuid

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from dina_client import AcademicApiClient  # noqa: E402


def run_cli_demo(base_url: str, instance_id: str, client_name: str, program: str, save_id: str, host: str) -> dict:
    script_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "dina_client.py")
    cmd = [
        sys.executable,
        script_path,
        "--base-url",
        base_url,
        "--instance-id",
        instance_id,
        "--client-name",
        client_name,
        "--forwarded-for",
        host,
        "--mode",
        "demo",
        "--program",
        program,
        "--save-plan-id",
        save_id,
    ]
    proc = subprocess.run(cmd, capture_output=True, text=True, check=False, timeout=60)
    assert proc.returncode == 0, f"CLI subprocess failed ({proc.returncode}): {proc.stderr}\n{proc.stdout}"
    return json.loads(proc.stdout)


def run_e2e_suite(base_url: str) -> None:
    suffix = uuid.uuid4().hex[:8]
    alice_id = f"e2e-alice-{suffix}"
    bob_id = f"e2e-bob-{suffix}"
    shared_plan_name = "E2E_SHARED_PLAN_NAME"

    alice = AcademicApiClient(base_url, instance_id=alice_id, client_name="Alice-Workstation", forwarded_for="198.51.100.11")
    bob = AcademicApiClient(base_url, instance_id=bob_id, client_name="Bob-MacBook", forwarded_for="203.0.113.22")

    try:
        # 1. Operations 1 & 6: Catalog & versioned degree requirements
        st, courses = alice.search_courses(department="COMS", level=4000, term="FALL")
        assert st == 200 and any(c["courseId"] == "COMSW4156" for c in courses), f"Op 1 failed: {st} {courses}"

        st, missing_course = alice.get_course("COMSW9999")
        assert st == 404, f"Expected 404 for unknown course, got {st}"

        st, cs_bs_2025 = bob.get_requirements("CS_BS", catalog_year=2025)
        assert st == 200 and cs_bs_2025["catalogYear"] == 2025, f"Op 6 failed: {st} {cs_bs_2025}"

        st, pre_earliest = bob.get_requirements("CS_BS", catalog_year=2020)
        assert st == 404, f"Expected 404 for pre-earliest year, got {st}"

        # 2. Operation 2: Failed prerequisite rejection + time conflict + valid boundary
        st, val_bad = alice.validate_schedule(
            {
                "courseIds": ["COMSW1004", "COMSW4156"],
                "completedCourses": [
                    {"courseId": "COMSW3157", "term": "FALL2025", "grade": "F", "credits": 4}
                ],
                "targetTerm": "FALL2026",
            }
        )
        assert st == 200 and not val_bad["valid"], f"Expected invalid schedule: {val_bad}"
        issue_types = {i["type"] for i in val_bad["issues"]}
        assert "TIME_CONFLICT" in issue_types and "UNMET_PREREQUISITE" in issue_types, issue_types

        # 3. Operations 3, 4 & 5: Generate -> Compare -> Audit pipeline
        transcript = [
            {"courseId": "COMSW1004", "term": "FALL2024", "grade": "A", "credits": 3},
            {"courseId": "COMSW3134", "term": "SPRING2025", "grade": "A", "credits": 3},
            {"courseId": "COMSW3157", "term": "FALL2025", "grade": "A", "credits": 4},
            {"courseId": "COMSW3203", "term": "FALL2025", "grade": "A", "credits": 4},
            {"courseId": "COMSW3261", "term": "SPRING2026", "grade": "A", "credits": 3},
            {"courseId": "MATH1201", "term": "SPRING2026", "grade": "A", "credits": 3},
        ]
        st, gen = alice.generate_plans(
            {
                "programId": "CS_MS",
                "catalogYear": 2026,
                "completedCourses": transcript,
                "semestersRemaining": 3,
                "startTerm": "FALL2026",
                "minCreditsPerSemester": 3,
                "maxCreditsPerSemester": 12,
                "maxPlans": 3,
            }
        )
        assert st == 200 and gen["degreeCompletable"] and len(gen["plans"]) >= 1, gen

        if len(gen["plans"]) >= 2:
            st, cmp_res = alice.compare_plans(
                {
                    "programId": "CS_MS",
                    "catalogYear": 2026,
                    "completedCourses": transcript,
                    "plans": gen["plans"],
                }
            )
            assert st == 200 and all(ev["feasible"] for ev in cmp_res["evaluations"]), cmp_res

        st, audit = bob.audit_degree(
            {"programId": "CS_MS", "catalogYear": 2026, "completedCourses": transcript}
        )
        assert st == 200 and not audit["degreeCompleted"] and audit["creditsEarned"] == 20, audit

        # 4. Concurrent multi-instance subprocess execution with colliding planId
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            f_alice = pool.submit(
                run_cli_demo, base_url, alice_id, "Alice-Workstation", "CS_MS", shared_plan_name, "198.51.100.11"
            )
            f_bob = pool.submit(
                run_cli_demo, base_url, bob_id, "Bob-MacBook", "CS_BS", shared_plan_name, "203.0.113.22"
            )
            res_alice = f_alice.result()
            res_bob = f_bob.result()

        assert res_alice["savePlanStatus"] == 201 and res_alice["savedCountForInstance"] == 1, res_alice
        assert res_bob["savePlanStatus"] == 201 and res_bob["savedCountForInstance"] == 1, res_bob

        # Verify data isolation per client instance
        st_a, plans_a = alice.list_saved_plans()
        st_b, plans_b = bob.list_saved_plans()
        assert st_a == 200 and len(plans_a) == 1 and plans_a[0]["programId"] == "CS_MS", plans_a
        assert st_b == 200 and len(plans_b) == 1 and plans_b[0]["programId"] == "CS_BS", plans_b

        # Verify service distinguishes both instances and their request counts/hosts
        st_act_a, act_a = alice.get_my_activity()
        st_act_b, act_b = bob.get_my_activity()
        assert st_act_a == 200 and act_a["clientHost"] == "198.51.100.11" and act_a["requestCount"] >= 8, act_a
        assert st_act_b == 200 and act_b["clientHost"] == "203.0.113.22" and act_b["requestCount"] >= 8, act_b
        assert act_a["instanceId"] != act_b["instanceId"]

        st_all, all_clients = alice.request("GET", "/clients")
        seen_ids = {c["instanceId"] for c in all_clients}
        assert st_all == 200 and alice_id in seen_ids and bob_id in seen_ids, seen_ids

        # Delete Alice's plan and verify Bob's identically named plan stays intact
        st_del, _ = alice.delete_saved_plan(shared_plan_name)
        assert st_del == 204
        st_a2, plans_a2 = alice.list_saved_plans()
        st_b2, plans_b2 = bob.list_saved_plans()
        assert st_a2 == 200 and len(plans_a2) == 0
        assert st_b2 == 200 and len(plans_b2) == 1

        print(json.dumps({
            "status": "E2E_PASSED",
            "baseUrl": base_url,
            "aliceInstance": alice_id,
            "aliceRequests": act_a["requestCount"],
            "bobInstance": bob_id,
            "bobRequests": act_b["requestCount"],
        }, indent=2))
    finally:
        alice.delete_saved_plan(shared_plan_name)
        bob.delete_saved_plan(shared_plan_name)


def main() -> int:
    parser = argparse.ArgumentParser(description="Run DINA E2E Client/Service Test Suite")
    parser.add_argument(
        "--base-url",
        default=os.environ.get("DINA_BASE_URL", "http://localhost:8080"),
        help="Target DINA service base URL",
    )
    args = parser.parse_args()
    run_e2e_suite(args.base_url)
    return 0


if __name__ == "__main__":
    sys.exit(main())
