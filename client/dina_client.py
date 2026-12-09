#!/usr/bin/env python3
"""
DINA Academic Pathway Advisor - Standalone Service-Independent Client.

[AI-Assisted: Claude 5 Sonnet] Standalone Python 3 HTTP/JSON client
and multi-instance interactive/demo workflow.
Communicates strictly over documented HTTP/JSON endpoints (Operations 1-6)
and optional workspace endpoints (/plans/saved, /clients/me) using only Python's
standard library, so it works with any compatible academic planning API server.
"""

from __future__ import annotations

import argparse
import json
import os
import socket
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid
from typing import Any, Dict, List, Optional


DEFAULT_BASE_URL = os.environ.get("DINA_BASE_URL", "http://localhost:8080")


def generate_instance_id() -> str:
    """Create a unique identifier distinguishing this client process."""
    host = socket.gethostname().replace(" ", "-")[:24]
    return f"{host}-{os.getpid()}-{uuid.uuid4().hex[:8]}"


class AcademicApiClient:
    """Pure HTTP/JSON client decoupled from any backend implementation."""

    def __init__(
        self,
        base_url: str,
        instance_id: Optional[str] = None,
        client_name: str = "dina-cli",
        forwarded_for: Optional[str] = None,
        timeout: float = 20.0,
    ) -> None:
        self.base_url = base_url.rstrip("/")
        self.instance_id = instance_id or generate_instance_id()
        self.client_name = client_name
        self.forwarded_for = forwarded_for
        self.timeout = timeout

    def _headers(self, has_body: bool = False) -> Dict[str, str]:
        headers = {
            "Accept": "application/json",
            "X-Client-Instance-Id": self.instance_id,
            "X-Client-Name": self.client_name,
        }
        if self.forwarded_for:
            headers["X-Forwarded-For"] = self.forwarded_for
        if has_body:
            headers["Content-Type"] = "application/json"
        return headers

    def request(
        self,
        method: str,
        path: str,
        payload: Optional[Any] = None,
        query: Optional[Dict[str, Any]] = None,
    ) -> tuple[int, Any]:
        """Execute an HTTP request and return (status_code, parsed_json_or_text)."""
        url = f"{self.base_url}{path}"
        if query:
            filtered = {k: v for k, v in query.items() if v is not None and v != ""}
            if filtered:
                url = f"{url}?{urllib.parse.urlencode(filtered)}"

        data: Optional[bytes] = None
        if payload is not None:
            data = json.dumps(payload).encode("utf-8")

        req = urllib.request.Request(
            url=url,
            data=data,
            headers=self._headers(has_body=payload is not None),
            method=method.upper(),
        )
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as resp:
                raw = resp.read().decode("utf-8").strip()
                body = json.loads(raw) if raw else None
                return resp.status, body
        except urllib.error.HTTPError as err:
            raw = err.read().decode("utf-8", errors="replace").strip()
            try:
                body = json.loads(raw) if raw else None
            except json.JSONDecodeError:
                body = raw or None
            return err.code, body

    def search_courses(
        self,
        department: Optional[str] = None,
        level: Optional[int] = None,
        credits: Optional[int] = None,
        term: Optional[str] = None,
        keyword: Optional[str] = None,
    ) -> tuple[int, Any]:
        return self.request(
            "GET",
            "/courses",
            query={
                "department": department,
                "level": level,
                "credits": credits,
                "term": term,
                "keyword": keyword,
            },
        )

    def get_course(self, course_id: str) -> tuple[int, Any]:
        safe_id = urllib.parse.quote(course_id, safe="")
        return self.request("GET", f"/courses/{safe_id}")

    def get_requirements(
        self, program_id: str, catalog_year: Optional[int] = None
    ) -> tuple[int, Any]:
        safe_id = urllib.parse.quote(program_id, safe="")
        return self.request(
            "GET",
            f"/programs/{safe_id}/requirements",
            query={"catalogYear": catalog_year},
        )

    def validate_schedule(self, body: Dict[str, Any]) -> tuple[int, Any]:
        return self.request("POST", "/plans/validation", payload=body)

    def audit_degree(self, body: Dict[str, Any]) -> tuple[int, Any]:
        return self.request("POST", "/degree-audit", payload=body)

    def generate_plans(self, body: Dict[str, Any]) -> tuple[int, Any]:
        return self.request("POST", "/plans/generation", payload=body)

    def compare_plans(self, body: Dict[str, Any]) -> tuple[int, Any]:
        return self.request("POST", "/plans/comparison", payload=body)

    def save_plan(
        self, program_id: str, catalog_year: Optional[int], plan: Dict[str, Any]
    ) -> tuple[int, Any]:
        return self.request(
            "POST",
            "/plans/saved",
            payload={
                "programId": program_id,
                "catalogYear": catalog_year,
                "plan": plan,
            },
        )

    def list_saved_plans(self) -> tuple[int, Any]:
        return self.request("GET", "/plans/saved")

    def delete_saved_plan(self, plan_id: str) -> tuple[int, Any]:
        safe_id = urllib.parse.quote(plan_id, safe="")
        return self.request("DELETE", f"/plans/saved/{safe_id}")

    def get_my_activity(self, limit: int = 10) -> tuple[int, Any]:
        return self.request("GET", "/clients/me", query={"limit": limit})


def _prompt_courses() -> List[Dict[str, Any]]:
    raw = input(
        "Completed course IDs (comma-separated, e.g. COMSW1004,COMSW3134) [none]: "
    ).strip()
    if not raw:
        return []
    grade = input("Assumed grade for all [A]: ").strip() or "A"
    completed: List[Dict[str, Any]] = []
    for item in raw.split(","):
        cid = item.strip().upper()
        if cid:
            completed.append(
                {"courseId": cid, "term": "FALL2025", "grade": grade, "credits": 3}
            )
    return completed


def run_interactive(client: AcademicApiClient) -> int:
    """Interactive terminal workflow exercising all DINA capabilities."""
    print(f"DINA Advisor CLI | target={client.base_url} | instance={client.instance_id}")
    menu = (
        "\nActions:\n"
        "  1) Search courses\n"
        "  2) Inspect course by ID\n"
        "  3) View degree requirements\n"
        "  4) Validate proposed semester\n"
        "  5) Audit degree progress\n"
        "  6) Generate & compare candidate graduation plans\n"
        "  7) View saved plans / instance activity (if supported by server)\n"
        "  0) Exit\n"
    )
    while True:
        print(menu)
        choice = input("Select [0-7]: ").strip()
        if choice == "0":
            return 0
        if choice == "1":
            dept = input("Department (e.g. COMS) [all]: ").strip() or None
            term = input("Term (e.g. FALL) [all]: ").strip() or None
            kw = input("Keyword [none]: ").strip() or None
            status, body = client.search_courses(department=dept, term=term, keyword=kw)
            print(f"HTTP {status}:")
            print(json.dumps(body, indent=2))
        elif choice == "2":
            cid = input("Course ID (e.g. COMSW4156): ").strip()
            status, body = client.get_course(cid)
            print(f"HTTP {status}:")
            print(json.dumps(body, indent=2))
        elif choice == "3":
            pid = input("Program ID (e.g. CS_BS, CS_MS): ").strip()
            yr_raw = input("Catalog year [latest]: ").strip()
            yr = int(yr_raw) if yr_raw else None
            status, body = client.get_requirements(pid, catalog_year=yr)
            print(f"HTTP {status}:")
            print(json.dumps(body, indent=2))
        elif choice == "4":
            cids = [
                c.strip().upper()
                for c in input("Proposed course IDs (comma-separated): ").split(",")
                if c.strip()
            ]
            term = input("Target term [FALL2026]: ").strip() or "FALL2026"
            completed = _prompt_courses()
            status, body = client.validate_schedule(
                {
                    "courseIds": cids,
                    "completedCourses": completed,
                    "currentEnrollment": [],
                    "targetTerm": term,
                }
            )
            print(f"HTTP {status}:")
            print(json.dumps(body, indent=2))
        elif choice == "5":
            pid = input("Program ID [CS_MS]: ").strip() or "CS_MS"
            yr_raw = input("Catalog year [2026]: ").strip()
            yr = int(yr_raw) if yr_raw else 2026
            completed = _prompt_courses()
            status, body = client.audit_degree(
                {
                    "programId": pid,
                    "catalogYear": yr,
                    "completedCourses": completed,
                    "inProgressCourses": [],
                }
            )
            print(f"HTTP {status}:")
            print(json.dumps(body, indent=2))
        elif choice == "6":
            pid = input("Program ID [CS_BS]: ").strip() or "CS_BS"
            sems = int(input("Semesters remaining [4]: ").strip() or "4")
            completed = _prompt_courses()
            gen_status, gen_body = client.generate_plans(
                {
                    "programId": pid,
                    "catalogYear": 2026,
                    "completedCourses": completed,
                    "semestersRemaining": sems,
                    "startTerm": "FALL2026",
                    "minCreditsPerSemester": 3,
                    "maxCreditsPerSemester": 15,
                    "courseLoad": "BALANCED",
                    "maxPlans": 3,
                }
            )
            print(f"Generate HTTP {gen_status}:")
            print(json.dumps(gen_body, indent=2))
            plans = (gen_body or {}).get("plans", []) if gen_status == 200 else []
            if len(plans) >= 2:
                cmp_status, cmp_body = client.compare_plans(
                    {
                        "programId": pid,
                        "catalogYear": 2026,
                        "completedCourses": completed,
                        "plans": plans,
                    }
                )
                print(f"Compare HTTP {cmp_status}:")
                print(json.dumps(cmp_body, indent=2))
                best = (
                    (cmp_body or {}).get("bestPlanByCriterion", {})
                    .get("REQUIREMENTS_SATISFIED")
                )
                chosen = next((p for p in plans if p.get("planId") == best), plans[0])
                save_ans = input("Save recommended plan to server workspace? [y/N]: ").strip().lower()
                if save_ans == "y":
                    s_status, s_body = client.save_plan(pid, 2026, chosen)
                    print(f"Save HTTP {s_status}:")
                    print(json.dumps(s_body, indent=2))
        elif choice == "7":
            s_status, s_body = client.list_saved_plans()
            a_status, a_body = client.get_my_activity()
            if s_status == 404 and a_status == 404:
                print("Connected service does not expose optional workspace endpoints.")
            else:
                print(f"Saved plans (HTTP {s_status}):")
                print(json.dumps(s_body, indent=2))
                print(f"My client activity (HTTP {a_status}):")
                print(json.dumps(a_body, indent=2))
        else:
            print("Invalid selection.")


def run_demo(client: AcademicApiClient, program_id: str, save_plan_id: Optional[str]) -> int:
    """Run non-interactive end-to-end advisor pipeline and print JSON summary."""
    steps: Dict[str, Any] = {"instanceId": client.instance_id, "baseUrl": client.base_url}

    s1, catalog = client.search_courses(department="COMS")
    s2, reqs = client.get_requirements(program_id)
    completed = [
        {"courseId": "COMSW1004", "term": "FALL2024", "grade": "A", "credits": 3},
        {"courseId": "COMSW3134", "term": "SPRING2025", "grade": "A", "credits": 3},
        {"courseId": "COMSW3157", "term": "FALL2025", "grade": "A", "credits": 4},
        {"courseId": "COMSW3827", "term": "SPRING2026", "grade": "A", "credits": 3},
    ]
    s3, audit = client.audit_degree(
        {"programId": program_id, "catalogYear": 2026, "completedCourses": completed}
    )
    s4, generated = client.generate_plans(
        {
            "programId": program_id,
            "catalogYear": 2026,
            "completedCourses": completed,
            "semestersRemaining": 3,
            "startTerm": "FALL2026",
            "minCreditsPerSemester": 3,
            "maxCreditsPerSemester": 12,
            "courseLoad": "BALANCED",
            "maxPlans": 3,
        }
    )
    steps["coursesStatus"] = s1
    steps["courseCount"] = len(catalog) if isinstance(catalog, list) else 0
    steps["requirementsStatus"] = s2
    steps["programName"] = (reqs or {}).get("programName") if isinstance(reqs, dict) else None
    steps["auditStatus"] = s3
    steps["creditsEarned"] = (audit or {}).get("creditsEarned") if isinstance(audit, dict) else None
    steps["generateStatus"] = s4

    plans = (generated or {}).get("plans", []) if s4 == 200 else []
    steps["generatedPlanCount"] = len(plans)
    if len(plans) >= 2:
        s5, compared = client.compare_plans(
            {
                "programId": program_id,
                "catalogYear": 2026,
                "completedCourses": completed,
                "plans": plans,
            }
        )
        steps["compareStatus"] = s5
        steps["bestPlanByCriterion"] = (compared or {}).get("bestPlanByCriterion")
    elif plans:
        first_sem = plans[0]["semesters"][0]
        s5, val = client.validate_schedule(
            {
                "courseIds": first_sem["courseIds"],
                "completedCourses": completed,
                "targetTerm": first_sem["term"],
            }
        )
        steps["validateStatus"] = s5
        steps["valid"] = (val or {}).get("valid")

    if save_plan_id and plans:
        chosen = dict(plans[0])
        chosen["planId"] = save_plan_id
        s_save, saved_body = client.save_plan(program_id, 2026, chosen)
        steps["savePlanStatus"] = s_save
        steps["savedPlanId"] = (saved_body or {}).get("planId") if isinstance(saved_body, dict) else None
        s_list, listed = client.list_saved_plans()
        steps["listSavedStatus"] = s_list
        steps["savedCountForInstance"] = len(listed) if isinstance(listed, list) else 0
        s_act, activity = client.get_my_activity()
        steps["activityStatus"] = s_act
        steps["loggedRequestCount"] = (
            (activity or {}).get("requestCount") if isinstance(activity, dict) else None
        )

    print(json.dumps(steps, indent=2))
    return 0 if all(code in (200, 201) for code in (s1, s2, s3, s4)) else 1


def main(argv: Optional[List[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="DINA Independent Academic Planning CLI Client")
    parser.add_argument("--base-url", default=DEFAULT_BASE_URL, help="Target service base URL")
    parser.add_argument("--instance-id", default=None, help="Explicit X-Client-Instance-Id")
    parser.add_argument("--client-name", default="dina-cli", help="Friendly X-Client-Name header")
    parser.add_argument("--forwarded-for", default=None, help="Optional X-Forwarded-For host simulation")
    parser.add_argument("--mode", choices=("interactive", "demo"), default="interactive")
    parser.add_argument("--program", default="CS_MS", help="Degree program ID for demo mode")
    parser.add_argument("--save-plan-id", default=None, help="Optional planId to save in demo mode")
    args = parser.parse_args(argv)

    client = AcademicApiClient(
        base_url=args.base_url,
        instance_id=args.instance_id,
        client_name=args.client_name,
        forwarded_for=args.forwarded_for,
    )
    if args.mode == "demo":
        return run_demo(client, args.program, args.save_plan_id)
    return run_interactive(client)


if __name__ == "__main__":
    sys.exit(main())
