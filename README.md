# DINA: Academic Curriculum & Degree Pathway Computation Service

**COMS 4156: Advanced Software Engineering — Team DINA (Iteration 1 / T2)**  
**Repository:** [https://github.com/coms-4156-DINA/coms-4156-dina](https://github.com/coms-4156-DINA/coms-4156-dina)

---

## 1. Project Overview

DINA is a backend microservice engineered to ingest academic curriculum rules, evaluate student transcripts against prerequisite graphs, detect scheduling collisions, and simulate valid multi-semester degree completion pathways. 

The HTTP endpoints read course and degree data from the in-memory
`AcademicDataStore`. The local PostgreSQL database stores the migrated mock
fixtures, but the application does not query it. DINA has no end-user UI and
exposes REST endpoints to external clients.

---

## 2. Team Members & Task Allocation

| Name | UNI | Assigned Responsibilities |
| :--- | :--- | :--- |
| **Dwarakesh Baraneetharan** | `db3881` | Project scaffold & architecture, Gradle build tooling, Checkstyle, JaCoCo, SpotBugs, CI workflow, Postman test suite, documentation, integration, and **Operation 4**: Generate valid semester plans (`POST /plans/generate`) |
| **Ismael Hernandez** | `ih2427` | Operation 1: Search and retrieve courses (`GET /courses`, `GET /courses/{courseId}`); Operation 5: Compare alternative plans (`POST /plans/compare`) |
| **Anh Nguyen** | `ahn2130` | Operation 2: Validate proposed semester schedule (`POST /plans/validate`); PostgreSQL schema & Flyway seed migrations (`V1`, `V2`, `compose.yaml`) |
| **Nicolas Tabet** | `nt2773` | Operation 3: Calculate degree progress (`POST /degree-audit`) |

### Project Management Tracking
All milestone tasks, issues, and member assignments are tracked via GitHub Issues in our repository:
- **Project Tracking Link:** [GitHub Issues — DINA Milestone T2](https://github.com/coms-4156-DINA/coms-4156-dina/issues)
  - Issue #1: Project Scaffold, Build Tooling & CI Setup (`db3881`)
  - Issue #2: Operation 1 - Course Search and Retrieval (`ih2427`)
  - Issue #3: Operation 2 - Semester Schedule Validation (`ahn2130`)
  - Issue #4: Operation 3 - Degree Progress Calculation (`nt2773`)
  - Issue #5: API Test Suite & Integration Tests (`db3881`)
  - Issue #6: Documentation, Reports, Coverage & Release Tagging (`db3881`)
  - Issue #12 (T4): Operation 4 - Generate a valid semester plan (`POST /plans/generate`) (`db3881`)

---

## 3. Operational API Documentation

### 3.1 Search & Retrieve Courses — `GET /courses`
Searches the course catalog and returns courses matching specified query parameters.

- **HTTP Method:** `GET`
- **Path:** `/courses`
- **Query Parameters:**
  - `department` *(string, optional)*: Filter by department code (e.g., `COMS`, `MATH`).
  - `level` *(integer, optional)*: Filter by course level (e.g., `4000`, `3000`).
  - `credits` *(integer, optional)*: Filter by exact credit count (e.g., `3`, `4`).
  - `term` *(string, optional)*: Filter by semester offered (e.g., `FALL`, `SPRING`).
  - `keyword` *(string, optional)*: Case-insensitive search matching course ID, title, or description.
- **Side Effects:** None (idempotent query).
- **Status Codes:**
  - `200 OK`: Successful query; returns array of matching `Course` objects, sorted by `courseId`.
  - `400 BAD REQUEST`: `level` or `credits` is not a positive integer.
- **Sample Request:**
  ```http
  GET /courses?department=COMS&level=4000&keyword=software HTTP/1.1
  Host: localhost:8080
  ```
- **Sample Response (200 OK):**
  ```json
  [
    {
      "courseId": "COMSW4156",
      "department": "COMS",
      "courseNumber": 4156,
      "title": "Advanced Software Engineering",
      "credits": 3,
      "prerequisites": ["COMSW3157"],
      "semestersOffered": ["FALL", "SPRING"],
      "meetingTimes": ["MW 10:10-11:25"],
      "minPassingGrade": "C-",
      "description": "Service architecture, testing, CI/CD, teamwork."
    }
  ]
  ```

---

### 3.2 Retrieve Single Course Details — `GET /courses/{courseId}`
Retrieves detailed metadata for a specific course by its unique course ID.

- **HTTP Method:** `GET`
- **Path:** `/courses/{courseId}`
- **Path Variables:**
  - `courseId` *(string, required)*: Unique course code (e.g., `COMSW4156`).
- **Side Effects:** None.
- **Status Codes:**
  - `200 OK`: Course found and returned.
  - `404 NOT FOUND`: No course exists with the provided `courseId`.

---

### 3.3 Validate Proposed Semester Schedule — `POST /plans/validate`
Evaluates a candidate schedule against prerequisite requirements, duplicate course restrictions, semester term offerings, schedule time collisions, and maximum credit limits (18 credits). Submit the schedule as a JSON payload.

- **HTTP Method:** `POST`
- **Path:** `/plans/validate`
- **Request Body (JSON):**
  ```json
  {
    "courseIds": ["COMSW3134", "COMSW3203"],
    "completedCourses": [
      {
        "courseId": "COMSW1004",
        "term": "FALL2025",
        "grade": "A",
        "credits": 3
      }
    ],
    "currentEnrollment": [],
    "targetTerm": "FALL2026"
  }
  ```
- **Example Requests:**
  ```bash
  # Valid schedule: COMSW1004 satisfies COMSW3134's prerequisite.
  curl -X POST http://localhost:8080/plans/validate \
    -H "Content-Type: application/json" \
    -d '{
      "courseIds": ["COMSW3134"],
      "completedCourses": [
        {"courseId": "COMSW1004", "term": "FALL2025",
         "grade": "A", "credits": 3}
      ],
      "currentEnrollment": [],
      "targetTerm": "FALL2026"
    }'

  # Unmet prerequisite: COMSW4118 requires COMSW3157 and COMSW3827.
  curl -X POST http://localhost:8080/plans/validate \
    -H "Content-Type: application/json" \
    -d '{
      "courseIds": ["COMSW4118"],
      "completedCourses": [],
      "currentEnrollment": [],
      "targetTerm": "FALL2026"
    }'

  # Time conflict: both courses meet MW 10:10-11:25.
  curl -X POST http://localhost:8080/plans/validate \
    -H "Content-Type: application/json" \
    -d '{
      "courseIds": ["COMSW1004", "COMSW4156"],
      "completedCourses": [
        {"courseId": "COMSW3157", "term": "SPRING2026",
         "grade": "A", "credits": 4}
      ],
      "currentEnrollment": [],
      "targetTerm": "FALL2026"
    }'
  ```
- **Side Effects:** None (read-only evaluation).
- **Status Codes:**
  - `200 OK`: Validation completed; returns structured `ScheduleValidationResult`.
  - `400 BAD REQUEST`: Invalid request payload or missing course IDs.
- **Response Format:**
  ```json
  {
    "valid": true,
    "totalCredits": 7,
    "issues": []
  }
  ```
- **Detected Conflict Types:**
  - `EMPTY_SCHEDULE`: No courses provided for validation.
  - `UNKNOWN_COURSE`: Course ID does not exist in the course catalog.
  - `DUPLICATE_COURSE`: Course appears multiple times in the proposed semester.
  - `ALREADY_COMPLETED`: Course is already completed or enrolled.
  - `UNMET_PREREQUISITE`: Required prerequisite has not been completed.
  - `TERM_UNAVAILABLE`: Course is not offered during the target semester.
  - `TIME_CONFLICT`: Two proposed courses have overlapping meeting times.
  - `CREDIT_LIMIT_EXCEEDED`: Total planned credits exceed the 18-credit limit.

---

### 3.4 Calculate Degree Progress — `POST /degree-audit`
Maps a student's transcript against degree program requirements and calculates completed requirements, outstanding core requirements, and remaining credit deficits.

- **HTTP Method:** `POST`
- **Path:** `/degree-audit`
- **Request Body (JSON):**
  ```json
  {
    "programId": "CS_MS",
    "catalogYear": 2026,
    "completedCourses": [
      {
        "courseId": "COMSW4156",
        "term": "FALL2025",
        "grade": "A",
        "credits": 3
      },
      {
        "courseId": "COMSW4118",
        "term": "SPRING2026",
        "grade": "A",
        "credits": 3
      }
    ]
  }
  ```
- **Side Effects:** None.
- **Status Codes:**
  - `200 OK`: Audit completed successfully; returns `DegreeAuditResult`.
  - `400 BAD REQUEST`: Missing or empty `programId`.
  - `404 NOT FOUND`: Specified `programId` not found in datastore.
- **Response Format:**
  ```json
  {
    "programId": "CS_MS",
    "creditsEarned": 6,
    "creditsRequired": 30,
    "degreeCompleted": false,
    "completedRequirements": ["COMSW4156", "COMSW4118"],
    "remainingRequirements": [],
    "coursesStillNeeded": ["Elective credits deficit: 24"]
  }
  ```

---

### 3.5 Retrieve Degree Requirements — `GET /programs/{programId}/requirements`
Retrieves the curricular rules, core requirements, and elective tracks for a degree program.

- **HTTP Method:** `GET`
- **Path:** `/programs/{programId}/requirements`
- **Path Variables:**
  - `programId` *(string, required)*: Program code (e.g., `CS_BS`, `CS_MS`). Case-insensitive.
- **Query Parameters:**
  - `catalogYear` *(integer, optional, must be positive)*: Catalog year whose rules apply.
- **Version Selection:**
  - If a version exists for the exact `catalogYear`, it is returned.
  - Otherwise, the newest version whose catalog year is not later than `catalogYear` is returned (e.g., `2030` returns the `2026` rules).
  - If `catalogYear` is omitted, the newest version is returned.
  - The `catalogYear` field in the response states which version was applied.
- **Side Effects:** None.
- **Status Codes:**
  - `200 OK`: Program requirements returned; returns `DegreeRequirements`.
  - `400 BAD REQUEST`: Blank `programId`, or `catalogYear` that is zero, negative, or not a number.
  - `404 NOT FOUND`: Program not found, or no version exists at or before the requested `catalogYear`.
- **Response Format** (trimmed to one required course and one elective):
  ```json
  {
    "programId": "CS_BS",
    "programName": "Bachelor of Science in Computer Science",
    "catalogYear": 2026,
    "totalCreditsRequired": 120,
    "minPassingGrade": "C-",
    "requiredCourses": [
      {
        "courseId": "COMSW3134",
        "title": "Data Structures in Java",
        "credits": 3,
        "prerequisites": ["COMSW1004"],
        "semestersOffered": ["FALL", "SPRING"],
        "minPassingGrade": "C-"
      }
    ],
    "requiredCoursesCredits": 23,
    "electiveCategories": [
      {
        "name": "ELECTIVES",
        "courses": [
          {
            "courseId": "COMSW4701",
            "title": "Artificial Intelligence",
            "credits": 3,
            "prerequisites": ["COMSW3134"],
            "semestersOffered": ["FALL", "SPRING"],
            "minPassingGrade": "C-"
          }
        ]
      }
    ],
    "unresolvedCourseIds": []
  }
  ```
- **Response Fields:**
  - `totalCreditsRequired`: Credits needed to complete the degree.
  - `minPassingGrade`: Program-wide minimum grade accepted for degree credit.
  - `requiredCourses`: Mandatory courses, each with catalog details (credits, prerequisites, semesters offered, course minimum grade).
  - `requiredCoursesCredits`: Sum of credits across `requiredCourses`.
  - `electiveCategories`: Elective groups with their eligible courses. Currently a single `ELECTIVES` category.
  - `unresolvedCourseIds`: Course IDs listed by the program but not found in the course catalog (normally empty).
- **Equivalence Partitions & Boundary Mapping:** See sections 5–6 of [`docs/equivalence_partitions.md`](docs/equivalence_partitions.md).

---

### 3.6 Generate Valid Semester Plans — `POST /plans/generate`
Constructs one or more valid, semester-by-semester candidate plans (`CandidatePlan` / `PlanSemester`) satisfying prerequisite dependencies, term offerings, non-overlapping meeting times, credit bounds, and optional department/load preferences, while explaining any unsatisfied constraints or catalog limitations. Outputs connect directly to Operation 5 (`POST /plans/compare`).

- **HTTP Method:** `POST`
- **Path:** `/plans/generate`
- **Request Body (`PlanGenerationRequest`):**
  - `programId` *(string, required unless `degreeRequirements` provided)*: Target degree program identifier (e.g., `CS_BS`, `CS_MS`).
  - `catalogYear` *(integer, optional, must be positive)*: Applicable catalog year.
  - `degreeRequirements` *(object, optional)*: Inline `DegreeProgram` override if caller supplies custom curriculum rules instead of catalog rules.
  - `completedCourses` *(array of `CompletedCourse`, optional)*: Completed transcript records; only courses meeting both program and course minimum passing grades satisfy prerequisites and credit counts (retakes deduplicated).
  - `inProgressCourses` *(array of string, optional)*: Courses currently in progress; excluded from future scheduling and treated as available prerequisites.
  - `semestersRemaining` *(integer, required, `1..12`)*: Number of future semesters to schedule.
  - `startTerm` *(string, optional, defaults to `FALL2026`)*: First term to schedule (`FALLYYYY`, `SPRINGYYYY`, or `SUMMERYYYY`).
  - `minCreditsPerSemester` *(integer, optional, `0..18`, defaults to `0`)*: Target minimum credits per semester.
  - `maxCreditsPerSemester` *(integer, optional, `1..18`, defaults to `18`, `>= minCreditsPerSemester`)*: Target maximum credits per semester.
  - `preferredDepartments` *(array of string, optional)*: Ordered department codes prioritized during scheduling (e.g., `["MATH", "COMS"]`).
  - `courseLoad` *(string, optional, defaults to `BALANCED`)*: Load preference (`LIGHT`, `BALANCED`, or `HEAVY`).
  - `excludedCourses` *(array of string, optional)*: Course IDs to exclude from generated plans.
  - `includeSummer` *(boolean, optional, defaults to `false`)*: Whether `SUMMER` terms are included between `SPRING` and `FALL`.
  - `maxPlans` *(integer, optional, `1..5`, defaults to `3`)*: Maximum distinct candidate plans to return.
- **Side Effects:** None (stateless planning computation).
- **Status Codes:**
  - `200 OK`: Planning completed; returns `PlanGenerationResult` containing `CandidatePlan` objects compatible with `POST /plans/compare`.
  - `400 BAD REQUEST`: Missing `programId`/`degreeRequirements`, invalid numeric bounds (`semestersRemaining`, credit range, `maxPlans`, `catalogYear`), unsupported `courseLoad`, or malformed `startTerm`/JSON.
  - `404 NOT FOUND`: Specified `programId` (or applicable `catalogYear`) does not exist in datastore.
- **Sample Request:**
  ```json
  {
    "programId": "CS_BS",
    "catalogYear": 2026,
    "completedCourses": [
      {"courseId": "COMSW1004", "term": "FALL2025", "grade": "A", "credits": 3},
      {"courseId": "COMSW3134", "term": "SPRING2026", "grade": "A", "credits": 3},
      {"courseId": "COMSW3203", "term": "SPRING2026", "grade": "A", "credits": 4},
      {"courseId": "COMSW3827", "term": "SPRING2026", "grade": "A", "credits": 3}
    ],
    "semestersRemaining": 3,
    "startTerm": "FALL2026",
    "minCreditsPerSemester": 3,
    "maxCreditsPerSemester": 12,
    "preferredDepartments": ["MATH"],
    "courseLoad": "BALANCED",
    "maxPlans": 3
  }
  ```
- **Sample Response (`200 OK`):**
  ```json
  {
    "programId": "CS_BS",
    "catalogYear": 2026,
    "degreeCompletable": false,
    "plans": [
      {
        "planId": "BALANCED_PATH",
        "semesters": [
          {"term": "FALL2026", "courseIds": ["COMSW3157", "COMSW3261"]},
          {"term": "SPRING2027", "courseIds": ["COMSW4156", "COMSW4701"]},
          {"term": "FALL2027", "courseIds": ["COMSW4118", "MATH1201"]}
        ]
      }
    ],
    "remainingUnscheduledCourses": [],
    "unsatisfiedConstraints": [
      "Best generated plan reaches 32 of 120 required credits (88 credit deficit beyond available catalog courses)."
    ],
    "limitations": [
      "Generated 3 distinct valid candidate plan(s)..."
    ]
  }
  ```

---

### 3.7 Compare Alternative Plans — `POST /plans/compare`
Evaluates two or more multi-semester candidate plans against the same constraints and returns comparable metrics for each, plus the best plan per comparison criterion. Each semester is validated with the Operation 2 rules (prerequisites, duplicates, term offerings, time conflicts, 18-credit limit). Courses from earlier semesters count as completed for later ones (planned courses are assumed passed with an `A`). The full plan is then audited with the Operation 3 rules against the degree program.

> Implemented as `POST` rather than the originally proposed `GET`, because the request body (multiple nested plans) is too large and structured for query parameters.

- **HTTP Method:** `POST`
- **Path:** `/plans/compare`
- **Request Body (`PlanComparisonRequest`):**
  - `programId` *(string, required)*: Degree program the plans are audited against (e.g., `CS_MS`).
  - `catalogYear` *(integer, optional)*: Catalog year of the program rules; the newest version applies if omitted.
  - `completedCourses` *(array of `CompletedCourse`, optional)*: Student transcript before the first planned semester.
  - `plans` *(array of `CandidatePlan`, required, at least 2)*: Each with an optional `planId` (defaults to `PLAN_<position>`, starting at `PLAN_1`) and an ordered list of `semesters` (`term` + `courseIds`).
  - `criteria` *(array of string, optional)*: Criteria to rank by, case-insensitive. Defaults to all three:
    - `REQUIREMENTS_SATISFIED`: feasible plans first, then fewest outstanding requirements, then most credits toward the degree.
    - `CREDIT_BALANCE`: feasible plans first, then smallest difference between the heaviest and lightest semester.
    - `CONFLICTS`: fewest validation issues across all semesters.
- **Side Effects:** None (read-only evaluation).
- **Status Codes:**
  - `200 OK`: Comparison completed; returns `PlanComparisonResult`.
  - `400 BAD REQUEST`: Missing or blank `programId`, fewer than two plans, an unsupported or `null` criterion, or malformed JSON.
  - `404 NOT FOUND`: `programId` (or a version at or before `catalogYear`) not found in the datastore.
- **Sample Request:**
  ```json
  {
    "programId": "CS_MS",
    "catalogYear": 2026,
    "completedCourses": [
      {"courseId": "COMSW1004", "term": "FALL2024", "grade": "A", "credits": 3},
      {"courseId": "COMSW3134", "term": "SPRING2025", "grade": "A", "credits": 3},
      {"courseId": "COMSW3157", "term": "FALL2025", "grade": "A", "credits": 4}
    ],
    "plans": [
      {"planId": "SEQUENCED", "semesters": [
        {"term": "FALL2026", "courseIds": ["COMSW3827", "COMSW4156"]},
        {"term": "SPRING2027", "courseIds": ["COMSW4118", "COMSW4701"]}
      ]},
      {"planId": "RUSHED", "semesters": [
        {"term": "FALL2026", "courseIds": ["COMSW3827", "COMSW4118", "COMSW4156", "COMSW4701"]}
      ]}
    ]
  }
  ```
- **Sample Response (200 OK)** (second evaluation trimmed):
  ```json
  {
    "programId": "CS_MS",
    "evaluations": [
      {
        "planId": "SEQUENCED",
        "feasible": true,
        "totalCredits": 12,
        "creditsPerSemester": [6, 6],
        "creditSpread": 0,
        "issues": [],
        "requirementsFulfilled": ["COMSW4156", "COMSW4118", "ELECTIVE: COMSW4701"],
        "outstandingRequirements": [],
        "creditsTowardDegree": 22,
        "degreeCompleted": false
      },
      {
        "planId": "RUSHED",
        "feasible": false,
        "creditsPerSemester": [12],
        "issues": [
          {
            "type": "UNMET_PREREQUISITE",
            "courseId": "COMSW4118",
            "conflictingCourseId": "COMSW3827",
            "message": "[FALL2026] Prerequisite COMSW3827 not met for COMSW4118."
          }
        ]
      }
    ],
    "bestPlanByCriterion": {
      "REQUIREMENTS_SATISFIED": "SEQUENCED",
      "CREDIT_BALANCE": "SEQUENCED",
      "CONFLICTS": "SEQUENCED"
    }
  }
  ```
- **Response Fields (per evaluation):**
  - `feasible`: `true` if no semester has a validation issue.
  - `totalCredits` / `creditsPerSemester` / `creditSpread`: Planned credits overall, per semester, and the max-minus-min semester load.
  - `issues`: Operation 2 validation issues, with each message prefixed by its term (e.g., `[FALL2026]`).
  - `requirementsFulfilled` / `outstandingRequirements` / `creditsTowardDegree` / `degreeCompleted`: Operation 3 audit of the transcript plus every planned course. Note that the audit counts every planned course, even in an infeasible plan.
- **Ties:** When plans tie on a criterion, the plan listed first in the request wins.
- **Bad Usage Example:** Sending a single plan (`"plans": [ ... one plan ... ]`) or `"criteria": ["COST"]` returns `400 BAD REQUEST`; nothing is compared.

- **Equivalence Partitions & Boundary Mapping:** See [`docs/equivalence_partitions.md`](docs/equivalence_partitions.md).

---

## 4. Call-Order Constraints & Usage Scenarios

### Ordering Constraints
1. **Catalog Awareness Before Schedule Validation:** Calling programs should query `GET /courses` to retrieve available courses and meeting times before submitting schedules to `POST /plans/validate`.
2. **Requirements Ingestion Before Degree Auditing:** Calling programs should verify available degree requirements via `GET /programs/{programId}/requirements` prior to invoking `POST /degree-audit`.
3. **Stateless Idempotency:** None of the evaluation endpoints modify student datastores on the server; clients are expected to maintain transcript state between audits.
4. **Requirements -> Plan Generation -> Plan Comparison Pipeline:** Calling programs can fetch rules via `GET /programs/{programId}/requirements`, generate valid candidate plans via `POST /plans/generate`, and pass the returned `plans` (`CandidatePlan` / `PlanSemester`) array directly into `POST /plans/compare`.

### Correct Usage Scenario (Happy Path)
1. **Search Catalog:** Client queries `GET /courses?department=COMS&term=FALL` to discover courses offered in Fall.
2. **Check Requirements:** Client queries `GET /programs/CS_BS/requirements` to inspect core courses required for the BS in Computer Science.
3. **Validate Proposed Schedule:** Client submits a proposed schedule to `POST /plans/validate` specifying `COMSW3134` (with `COMSW1004` marked completed). Service responds with `valid: true`.
4. **Generate Candidate Plans:** Client invokes `POST /plans/generate` for `CS_BS` with completed courses and target credit range `[3, 12]` over `3` semesters. Service returns distinct valid `CandidatePlan` pathways.
5. **Audit Degree Progress:** Client invokes `POST /degree-audit` for program `CS_BS` with completed courses. Service returns satisfied requirements and credit count.

### Contrived Bad Usage Scenarios (Unhappy Paths)
1. **Schedule Time Collision:**
   - **Invocation:** Client sends `POST /plans/validate` with `courseIds: ["COMSW1004", "COMSW4156"]`.
   - **Why it fails:** Both courses share the identical time slot (`MW 10:10-11:25`). The service returns `valid: false` with issue type `TIME_CONFLICT`.
2. **Unsatisfied Prerequisite:**
   - **Invocation:** Client sends `POST /plans/validate` proposing `COMSW4118` (Operating Systems) with an empty `completedCourses` list.
   - **Why it fails:** `COMSW4118` requires `COMSW3157` and `COMSW3827`. The service flags `UNMET_PREREQUISITE` for both courses.
3. **Credit Overload Violation:**
   - **Invocation:** Client submits a schedule containing 7 three-credit courses (21 credits total).
   - **Why it fails:** Total credits exceed the maximum semester credit ceiling of 18. The service flags `CREDIT_LIMIT_EXCEEDED`.
4. **Missing Program in Degree Audit:**
   - **Invocation:** Client calls `POST /degree-audit` with `programId: "ASTRONOMY_PHD"`.
   - **Why it fails:** Program does not exist in datastore. Returns `404 NOT FOUND`.
5. **Catalog Year Before Any Program Version:**
   - **Invocation:** Client calls `GET /programs/CS_BS/requirements?catalogYear=2020`.
   - **Why it fails:** The earliest `CS_BS` catalog is `2025`, so no version of the rules applies. Returns `404 NOT FOUND`.
6. **Out-of-Bounds Plan Generation Window:**
   - **Invocation:** Client calls `POST /plans/generate` with `programId: "CS_BS"` and `semestersRemaining: 0` (or `minCreditsPerSemester: 15`, `maxCreditsPerSemester: 12`).
   - **Why it fails:** Fails input boundary validation (`semestersRemaining` must be `1..12` and `min <= max`). Returns `400 BAD REQUEST`.
7. **Insufficient Semesters for Prerequisite Chain:**
   - **Invocation:** Client calls `POST /plans/generate` for `CS_BS` with empty `completedCourses` and `semestersRemaining: 2`.
   - **Why it fails:** Core sequence `COMSW1004 -> COMSW3134 -> COMSW3157 -> COMSW4156` requires 4 semesters. Service returns valid partial 2-semester plans with `degreeCompletable: false` and explains unscheduled courses in `remainingUnscheduledCourses` and `unsatisfiedConstraints`.

---

## 5. Build, Run, and Test Instructions

### Prerequisites
- **JDK:** Java 17 LTS or newer
- **Build System:** Gradle (via included Gradle Wrapper `./gradlew`, no global installation required)

### Build the Service
```bash
./gradlew build
```
*(On Windows: `.\gradlew.bat build`)*

### Run the Service Locally
```bash
./gradlew bootRun
```
The service will start on port `8080`. Verify with `curl http://localhost:8080/courses`.

### Run the local PostgreSQL migrations

Start PostgreSQL, then apply pending migrations:
```bash
docker compose up -d db
docker compose run --rm migrate migrate
```

PostgreSQL binds to `127.0.0.1:5433`. Compose defaults the database name,
user, and password to `dina` for local development only. Set `POSTGRES_DB`,
`POSTGRES_USER`, or `POSTGRES_PASSWORD` to use other local values.

Run `./scripts/verify-db-migrations.sh` to apply migrations twice and check
the fixture counts and rows. The script starts PostgreSQL if needed and
keeps its data volume.

The HTTP endpoints still use `AcademicDataStore`. Starting PostgreSQL and
applying migrations do not connect the application to the database.

### Run Unit Tests
```bash
./gradlew test
```

### Run Style Checking (Checkstyle)
```bash
./gradlew checkstyleMain checkstyleTest
```
Checkstyle reports are generated in `build/reports/checkstyle/main.html` and `build/reports/checkstyle/test.html`. A clean report copy is maintained in `reports/checkstyle/`.

### Run Code Coverage (JaCoCo)
```bash
./gradlew jacocoTestReport
```
HTML coverage reports are generated in `build/reports/jacoco/test/html/index.html`. A copy is preserved in `reports/jacoco/`.

### Run API Tests (Postman)
An automated Postman test suite exercising all MVP endpoints resides in:
- `postman/DINA_API_Tests.postman_collection.json`
Run via Postman GUI or Newman CLI:
```bash
npx newman run postman/DINA_API_Tests.postman_collection.json --env-var "baseUrl=http://localhost:8080"
```

---

## 6. Style Checker & Self-Documenting Code

- **Tool:** Checkstyle (v10.18.2) integrated into Gradle build.
- **Ruleset:** Custom Sun Checks configuration (`config/checkstyle/checkstyle.xml`) enforcing:
  - Hard line length limit of **80 characters**
  - Mandatory Javadoc on all classes, methods, and variables
  - Package-level documentation (`package-info.java`)
  - Final parameters on methods and constructors
  - Prohibition of star imports
- **Report Status:** **Clean (0 violations)** across all files. See `reports/checkstyle/main.html`.

---

## 7. Test Results & Branch Coverage

- **Testing Frameworks:** JUnit 5 (Jupiter), Mockito (test doubles), Spring WebMvcTest (`MockMvc`), and Spring Boot full-stack integration tests (`@SpringBootTest`).
- **Test Results:** 103/103 tests passing (100% success rate across unit, controller, model, repository, class, and internal integration tests).
- **Branch Coverage:** **83.91% branch coverage** (777/926 branches) and **95.79% instruction coverage** achieved in JaCoCo (`build/reports/jacoco/test/html/index.html`, exceeding the ≥ 80% T4 requirement).
- **Equivalence Partitions & Boundaries:** Operation 4 and 6 unit and API partitions are mapped in [`docs/equivalence_partitions.md`](docs/equivalence_partitions.md).
- **Committed Snapshot Location (T2 baseline):** `reports/jacoco/index.html` (regenerate into `reports/` before tagging T4).

---

## 8. Third-Party Code Disclosure

All third-party dependencies are fetched strictly via the Gradle package manager (`build.gradle`) from Maven Central. No bloated or unmanaged third-party source files are vendored in the codebase.

| Library / Dependency | Version | Purpose | Source / Provider |
| :--- | :--- | :--- | :--- |
| `spring-boot-starter-web` | 3.3.4 | REST framework, embedded Tomcat, HTTP routing | [Spring Framework](https://spring.io/projects/spring-boot) |
| `spring-boot-starter-validation` | 3.3.4 | Bean validation and input constraints | [Hibernate Validator / Spring](https://hibernate.org/validator/) |
| `jackson-databind` | 2.17.x | JSON serialization / deserialization | [FasterXML Jackson](https://github.com/FasterXML/jackson) |
| `spring-boot-starter-test` | 3.3.4 | Unit testing harness (JUnit 5, Mockito, AssertJ, MockMvc) | [Spring Test](https://spring.io) |
| `spotbugs-annotations` | 4.8.6 | Static analysis annotations | [SpotBugs Team](https://spotbugs.github.io/) |

---

## 9. AI Tool Documentation

In accordance with course guidelines for team projects, team DINA utilized "human-in-the-loop" AI-assisted software development tools to accelerate boilerplate scaffolding, styling compliance, and test generation. In alignment with Andrej Karpathy's guidelines against unguided "vibe coding", all AI-generated suggestions were strictly directed by human prompts, reviewed for correctness, validated through our test suites, and audited against static analysis standards.

- **AI Tools Employed:** 
  - **Claude 5 Sonnet** (via Claude Code CLI and Cursor IDE) for build file scaffolding, domain modeling, validation algorithms, unit test doubles, and Operation 4 (`POST /plans/generate`) boilerplate/helper blocks (fluent builders, defensive-copy setters, grade mapping, test fixtures, Postman assertions).
  - **Claude Opus 5.5** (via Claude Code CLI) for Operation 1 tests, Operation 5 tests, Postman requests, and README section, and Operation 6 implementation/tests.
  - **GitHub Copilot** (via GitHub Student Developer Pack) for contextual inline auto-completion and test fixture generation.
- **Where Obtained:** Personal student developer subscriptions and GitHub Student Developer Pack.
- **How Utilized:** Pair-programming workflow where human developers defined system architecture, interfaces, and constraints, prompted the LLM for initial implementation drafts, and manually reviewed, debugged, and formatted the outputs to adhere to COMS 4156 style policies.
- **Prompt Details & Transcripts:** Detailed prompts, configurations, and conversation logs are documented in [`docs/ai_usage_log.md`](docs/ai_usage_log.md).
- **Code Marking:** Rather than ambiguous blanket file markings, AI-assisted code is explicitly demarcated at the granular method and block level using clear banner comments (e.g., `// [AI-Assisted: Claude 5 Sonnet] <Task>`), cleanly distinguishing human-engineered architecture from AI-assisted boilerplate and helpers. A comprehensive mapping is documented in [`docs/ai_usage_log.md`](docs/ai_usage_log.md).
- **Token Consumption Metrics (for University Data Collection):**
  - **Total Tokens Used:** **~231,200 tokens** across all tools (Scaffolding: 28k, Domain models: 35k, Services: 38k, Unit & Mock testing: 66k, API tests & docs: 20k, Operation 4: 44.2k). See breakdown in [`docs/ai_usage_log.md`](docs/ai_usage_log.md).

## 10. TODOs
- Connect the application repositories to PostgreSQL. The endpoints still use
  `AcademicDataStore`.
