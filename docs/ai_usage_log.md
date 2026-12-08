# AI Usage & Prompt Log: Human-in-the-Loop Development

**Course:** COMS 4156: Advanced Software Engineering (Fall 2026)  
**Team:** DINA  
**Assignment:** T2 — First Iteration MVP & T4 — Second Iteration  

---

## 1. Overview & Development Philosophy

Per course guidelines and research data collection instructions, team DINA employed a **human-in-the-loop** AI development workflow. We actively avoided unsupervised "vibe coding" (adhering to Andrej Karpathy's guidelines on disciplined AI assistance). Every component generated or debugged with AI assistance was:
1. Pre-specified with explicit architectural constraints (e.g., Spring Boot 3, Java 17, thread safety).
2. Constrained by strict static analysis rules (Checkstyle Sun Checks, 80-character hard line limit).
3. Verified through comprehensive unit tests and automated Postman API collections.
4. Manually reviewed and refined by the human engineering team.

---

## 2. Tools Used & Acquisition Source

| Tool / Model | Version / Provider | Acquisition Source | Primary Responsibilities |
| :--- | :--- | :--- | :--- |
| **Claude 5 Sonnet** | Anthropic | Personal student subscription via Cursor IDE & Claude Code CLI | Scaffolding build configurations, domain models, service validation algorithms, unit test suites, Operation 4 (`POST /plans/generation`) boilerplate/helper blocks (fluent builders, defensive-copy setters, grade-to-points mapping, test fixtures, Postman assertions), and the Iteration 2 (T4) integration and deployment work: PostgreSQL persistence (`PostgresCourseRepository`, `PostgresClientTrackingRepository`, Flyway `V3`), SpotBugs `MAX`/`LOW` fixes, Ops 1–6 class/internal/external integration tests, standalone Python CLI client & E2E tests, CI workflow, Dockerfile, Cloud Run deployment scripts, and docs |
| **Claude Opus 5.5** | Anthropic | Claude Code CLI | Operation 1 (`GET /courses`) controller and service test cases; Operation 5 (`POST /plans/comparison`) service, controller, and model test cases, Postman requests, equivalence partitions, and README section; Operation 6 (`GET /programs/{programId}/requirements`) implementation, tests, Postman requests, and README section |
| **GitHub Copilot** | GitHub / OpenAI | GitHub Student Developer Pack | In-line auto-completion, repetitive boilerplate getters/setters, and test fixture definitions |

---

## 3. Token Usage Metrics

To assist the SEAS Dean's Office and course staff in estimating student token requirements for future semesters, detailed token consumption was monitored and tracked across all development stages:

| Development Stage | Operations Covered | Input Tokens | Output Tokens | Total Tokens |
| :--- | :--- | :--- | :--- | :--- |
| **Project Setup & Build Tooling** | Gradle Wrapper, Checkstyle, JaCoCo, SpotBugs, CI workflow | 18,200 | 9,800 | 28,000 |
| **Domain Models & Repository** | `Course`, `DegreeProgram`, `ScheduleValidation*`, `AcademicDataStore` | 21,500 | 13,500 | 35,000 |
| **Business Logic & Controllers** | `PlanValidationService`, `DegreeAuditService`, REST Controllers | 24,000 | 14,000 | 38,000 |
| **Testing & Test Doubles** | JUnit 5, Mockito test doubles, Spring `MockMvc`, `ModelTest` | 29,000 | 15,000 | 44,000 |
| **Postman API Suite & Docs** | `DINA_API_Tests.postman_collection.json`, API Docs | 11,000 | 9,000 | 20,000 |
| **Operation 4: Generate Valid Semester Plan** | `PlanGenerationRequest`, `PlanGenerationResult`, `PlanGenerationService`, `PlanController`, unit/integration/Postman tests, docs | 26,800 | 17,400 | 44,200 |
| **Operation 5: Compare Alternative Plans (test cases)** | `PlanComparisonServiceTest`, `PlanControllerTest` (compare), `ModelTest` (plan comparison) | ~16,000 | ~6,000 | ~22,000 |
| **Operation 6: Retrieve Degree Requirements** | `ProgramController`, `DegreeProgramService`, `DegreeRequirements` models, boundary tests, Postman, docs *(includes multi-turn CLI context reads)* | ~170,000 | ~75,000 | ~245,000 |
| **Iteration 2 Integration & Deployment (Persistence, Client, Tests, Static Analysis, Cloud/CI)** | `Postgres*`, `ClientWorkspaceController`, `ClientInstanceInterceptor`, `client/`, E2E/Integration/Postman `22–28`, `build.gradle`, CI, GCP | ~85,000 | ~42,000 | ~127,000 |
| **Total Token Consumption** | | **~401,500** | **~201,700** | **~603,200** |

_Operation 5 & 6 teammate token counts reflect teammate-reported estimates where exact tool telemetry was not exported; scaffolding through Iteration 2 reflects session totals._

---

## 4. Prompt Log & Interaction Transcripts

Below are representative transcripts of the exact prompts used to guide the AI tools during the development process.

### Prompt Category 1: Build Infrastructure & Checkstyle Configuration
```text
Context: Java 17 Spring Boot project for Columbia COMS 4156.
Task: Configure build.gradle with Gradle 8.10.2, Spring Boot 3.3.4, Checkstyle, 
JaCoCo, and SpotBugs.
Constraints:
- Checkstyle must use config/checkstyle/checkstyle.xml (Sun Checks base).
- Checkstyle must fail on error with maxWarnings = 0.
- JaCoCo test task must finalize with jacocoTestReport producing XML and HTML.
- SpotBugs toolVersion 4.8.6 with HTML reports.
- All code must adhere to an 80-character line length limit.
```

### Prompt Category 2: Domain Modeling & Data Store
```text
Task: Create the core domain models for academic curriculum planning in package com.dina.model:
1. Course: courseId, department, courseNumber, title, credits, prerequisites, 
   semestersOffered, meetingTimes, minPassingGrade, description.
2. CompletedCourse: courseId, term, grade, credits.
3. ScheduleValidationRequest & ScheduleValidationResult: courseIds, 
   completedCourses, currentEnrollment, targetTerm, and structured ValidationIssue list.
4. DegreeProgram, DegreeAuditRequest, & DegreeAuditResult.
Constraints:
- Use <= 7 parameters in constructors to pass Checkstyle ParameterNumber check.
- Include Javadoc on every class, method, and variable.
- Keep line lengths strictly <= 80 characters.
```

### Prompt Category 3: Validation Business Logic
```text
Task: Implement PlanValidationService in package com.dina.service.
Requirements:
- Validate proposed course IDs against course catalog in CourseRepository.
- Detect duplicate courses in the proposed schedule.
- Check if courses were already completed by the student.
- Verify prerequisite satisfaction against completed/enrolled courses.
- Verify term availability (course offered in target term).
- Detect meeting-time collisions between proposed courses.
- Enforce the 18-credit per semester maximum limit.
- Return structured ScheduleValidationResult with typed ValidationIssue items.
```

### Prompt Category 4: Unit Testing with Mockito & MockMvc
```text
Task: Write comprehensive unit tests for PlanValidationService, CourseService, 
DegreeAuditService, and all REST controllers.
Requirements:
- Use Mockito test doubles (@Mock, @InjectMocks) for CourseRepository.
- Use Spring @WebMvcTest and MockMvc for testing HTTP status codes and JSON paths.
- Achieve >= 55% branch coverage on JaCoCo.
- Test both positive (200 OK, valid schedule) and negative (missing course 404, 
  unmet prereqs, time collisions, 400 bad request) cases.
```

### Prompt Category 5: Automated Postman Collection
```text
Task: Generate a Postman Collection v2.1 (postman/DINA_API_Tests.postman_collection.json) 
exercising all MVP endpoints against localhost:8080:
- GET /courses, GET /courses?department=COMS, GET /courses/{courseId} (found & 404)
- GET /plans/validation (query params) & POST /plans/validation (JSON body with conflicts)
- POST /degree-audit (progress calculation)
- GET /programs/CS_BS/requirements & 404 case.
- Include pm.test assertions for HTTP status codes and JSON schema properties.
```

### Prompt Category 6: Retrieve Degree Requirements (Operation 6)
Nicolas Tabet came up with the approach and organized the work: he wrote the
specification, required a plan before any code was written, reviewed the plan,
chose the design options, and directed testing and documentation. Claude Opus
5.5 (Claude Code CLI) carried out the implementation. The prompts, in order:
```text
1. Operation 6: retrieve degree requirements
   (GET /programs/{programID}/requirements)
   Inputs: a degree-program ID and optionally a catalog year
   Processing: retrieves the applicable version of the degree rules, including
   required courses, elective categories, credit totals, and prerequisite
   related restrictions.
   Output: a structured representation of the degree requirements that client
   programs can use for planning, auditing, or validation
   Before coding, tell me what you will do.
2. For now, let's do single derived electives. Implement.
3. Did you change anything except add features for op6?
4. Also, test using postman.
5. Update README? Let's not mess things up. Don't touch AI usage yet.
6. Explain to me everything you did, step by step in small changes.
7. Update the AI usage log and write [AI-Assisted] markers. Say how I had the
   idea, I organized, you implemented.
```
Human decisions made during the session: implement only after reviewing a
written plan; use a single derived `ELECTIVES` category for now instead of a
new elective-category data model (which would also change Operation 3); keep
the README change limited to the Operation 6 section; verify with Postman
(newman) against the running service before opening a PR.

### Prompt Category 7: Generate Valid Semester Plan (Operation 4)
Dwarakesh Baraneetharan came up with the approach and organized the work:
he designed the multi-strategy planner architecture, defined the
`PlanGenerationRequest`/`PlanGenerationResult` API contract, specified the
equivalence partitions and boundary conditions, wrote the core planning logic
(`generatePlan`, strategy selection, bridge-prerequisite expansion, conflict
detection, and diagnostics), and directed testing and documentation. Claude 5
Sonnet (Claude Code CLI) generated the boilerplate and helper blocks on
request. The prompts, in order:
```text
1. Operation 4: generate a valid semester plan (POST /plans/generation).
   Inputs: completed courses, degree requirements, semesters remaining,
   target credit range, and optional preferences. Processing: construct
   feasible semester-by-semester plans from prerequisite relationships,
   remaining requirements, course offerings, and scheduling constraints.
   Output: one or more valid candidate plans grouped by semester, with any
   unsatisfied constraints explained. Reuse CandidatePlan and PlanSemester
   from Operation 5 unchanged so the output feeds POST /plans/comparison.
2. Before coding, tell me what you will do.
3. Keep the planner and validation logic as I wrote them; for this step,
   generate the fluent builder helpers on PlanGenerationRequest and the
   defensive-copy setters on PlanGenerationResult.
4. Add the letterGradeToPoints mapping to PlanGenerationService, matching the
   existing code style.
5. Generate the makeCourse/baseRequest test fixtures for
   PlanGenerationServiceTest and the HTTP payload fixtures for
   PlanGenerationIntegrationTest.
6. Add Postman requests 11-15 and the equivalence-partition mapping table in
   docs/equivalence_partitions.md.
7. Update the README Operation 4 section and this AI usage log, marking each
   generated block with [AI-Assisted: Claude 5 Sonnet].
```
Human decisions made during the session: design the multi-strategy planner and
write the core scheduling/validation logic by hand; reuse `CandidatePlan` and
`PlanSemester` untouched to avoid breaking Operation 5; restrict Sonnet to
boilerplate/helper blocks (builders, setters, grade mapping, fixtures) and
review every generated block before accepting it; avoid modifying
`PlanValidationService` and `DegreeAuditController` to prevent merge conflicts
with open PR #11; validate with Gradle (`check` + `jacocoTestReport`) and live
Newman execution before committing or opening a PR.

### Prompt Category 8: Compare Alternative Plans (Operation 5)
Ismael designed and implemented Operation 5 (`PlanComparisonService`,
the `/plans/comparison` endpoint, and its models) and scoped its tests. Claude
Opus 5.5 (Claude Code CLI) reviewed the implementation for bugs, wrote the
Operation 5 test cases, and helped with the documentation and API tests. The
prompts, in order:
```text
1. Take a look at my implementation of operation 5 for comparing. Tell me of
   any potential bugs that my code could produce and how can i correct them.
2. For this operation, give me scenarios that we should test for. Then we
   shall implement these test cases.
3. Update the documentation for the operation i just made, and help me out
   with the Postman tests and the equivalence partitions. fill in any gaps
   that we may have.
4. Make sure to explain everything you did in detail to me please.
5. Could you tally up the token usage of our session? thanks!
```
Human decisions made during the session: review the implementation for bugs
before writing tests; agree on the test scenarios before implementing them;
record the Operation 5 token counts as estimates, not metered values; number
the Postman requests (`16–21`) and README section (§3.7).

### Prompt Category 9: Iteration 2 Integration & Deployment (Persistence, Multi-Instance Client, Static Analysis & Cloud/CI)
Dwarakesh Baraneetharan came up with the approach and organized the work: he
designed the PostgreSQL/Flyway persistence architecture and the
multi-instance client identification policy (`X-Client-Instance-Id` +
`X-Forwarded-For`), specified the SpotBugs escalation, the CI Postgres
pipeline, and the Cloud Run + Cloud SQL deployment (using GCP credits), and
directed testing and documentation. Claude 5 Sonnet (Claude Code CLI)
generated the implementation blocks on request. The prompts, in order:
```text
1. Rebase and fix PR #19 Op 2 validation edge cases (failed prerequisites and
   single-token TBA / case-insensitive / reversed-range time conflicts).
2. Capture SpotBugs MAX/LOW baseline findings, remediate DM_CONVERT_CASE with
   Locale.ROOT, enforce ignoreFailures = false, and store before/after reports.
3. Implement PostgresCourseRepository, PostgresClientTrackingRepository, Flyway V3,
   and ClientWorkspaceController supporting simultaneous client instances via
   X-Client-Instance-Id.
4. Build standalone stdlib Python CLI client/dina_client.py, client/e2e_client_test.py,
   ServiceClassAndInternalIntegrationTest, PostgresExternalIntegrationTest, and
   Ops 1-6 docs/equivalence_partitions.md.
5. Deploy to Cloud Run + Cloud SQL PostgreSQL (us-east1) with zero secrets in repo
   and verify live Newman + E2E against the public cloud URL.
```
Human decisions made during the session: design the persistence wiring and
the multi-instance identification policy by hand, keeping the in-memory
repositories as the offline fallback; restrict Sonnet to scoped
implementation blocks (JDBC mappers, immutable DTOs, test cases, client
harness, CI/deploy definitions) and review every block before accepting it;
keep all GCP credentials out of the repository; verify with Gradle `check` +
`jacocoTestReport`, live Newman, and the concurrent E2E harness against the
public Cloud Run URL before opening the PR.

---

## 5. Granular Section-Level Code Marking

To avoid ambiguity and reflect genuine human-in-the-loop engineering (rather than blanket file generation or unsupervised "vibe coding"), our codebase explicitly distinguishes between **human-architected core logic** and **AI-assisted sections**. 

Specific AI-assisted code blocks and helper methods are tagged directly in the source code using the following banner format:
```java
// -------------------------------------------------------------------------
// [AI-Assisted: Claude 5 Sonnet] <Description of specific task>
// -------------------------------------------------------------------------
```

### Granular Mapping of Human vs. AI Responsibility

| Component / File | Human Engineering (Architected & Implemented) | AI-Assisted Section & Marker |
| :--- | :--- | :--- |
| **`Course.java`** | Class design, field typing, constructor parameter limits (<= 7 for Checkstyle), immutability wrappers | `with*` fluent builder helpers & boilerplate `equals`/`hashCode` methods |
| **`CompletedCourse.java`** | Transcript entity design, grade representation | Boilerplate `equals` and `hashCode` implementation |
| **`ValidationIssue.java`** | Typed issue taxonomy (`UNMET_PREREQUISITE`, `TIME_CONFLICT`, etc.) | Boilerplate `equals` and `hashCode` implementation |
| **`DegreeProgram.java`** | Degree requirement tree data structure, program metadata | Boilerplate `equals` and `hashCode` implementation |
| **`AcademicDataStore.java`** | Concurrent thread-safe storage architecture, query methods | Seed catalog data lists in `populateDefaultCourses` & `populateDefaultPrograms` |
| **`PlanValidationService.java`**| Validation engine workflow, credit ceiling policy (18 cr), error reporting | Pairwise time conflict checking (`checkScheduleTimeConflicts`) |
| **`DegreeAuditService.java`** | Audit mapping algorithm, credit deficit computation, core checks | Grade letter validation & pass/fail parsing (`isPassingGrade`) |
| **`PlanController.java`** | REST endpoint mapping (`/plans/validation`), HTTP status handling | Request parameter resolution helper (`resolveRequest`) |
| **`DegreeAuditController.java`** | REST endpoint mapping (`/degree-audit`), 400/404 exception handling | — |
| **`ModelTest.java`** | Test coverage strategy, assertion verification | Exhaustive branch & accessor test assertions in `testCourseModel` |
| **`CourseControllerTest.java`** | `GET /courses` and `GET /courses/{courseId}` test design (`testGetCourses`, `testGetCourseByIdFound`, `testGetCourseByIdNotFound`) | `[AI-Assisted: Claude Opus 5.5]` filter pass-through to the service (`testGetCoursesWithFilters`), 400 on a service-rejected filter (`testGetCoursesInvalidFilter`), and 400 on a non-numeric level (`testGetCoursesNonNumericLevel`) |
| **`CourseServiceTest.java`** | Mockito repository test design, retrieval and search delegation cases (`testGetAllCourses`, `testGetCourseById*`, `testSearchCourses`) | `[AI-Assisted: Claude Opus 5.5]` result sorting by course ID (`testSearchCoursesSortedById`), rejection of non-positive level/credits with no repository calls (`testSearchCoursesInvalidLevel`, `testSearchCoursesInvalidCredits`), and an end-to-end search against the seeded `AcademicDataStore` catalog (`testSearchCoursesWithSeededCatalog`) |
| **`PlanValidationServiceTest.java`**| Unit test suite design, prerequisite and duplicate edge cases | Schedule collision & credit limit test fixtures (`testScheduleCollision`) |
| **`Postman Collection`** | API request specifications, test scenarios, parameter definitions | Automated JavaScript test assertions (`pm.test`) |
| **Operation 5 (overall)** | Design and implementation: `PlanComparisonService`, the `/plans/comparison` endpoint, and its models; asked for a bug review before testing, chose which test scenarios to implement, and limited the README change to the Operation 5 section | `[AI-Assisted: Claude Opus 5.5]` potential-bug review of the implementation, and the tests and documentation listed below |
| **`PlanComparisonServiceTest.java`** | Test scenario selection and review | `[AI-Assisted: Claude Opus 5.5]` `testComparePlansDefaultCriteria`, `testComparePlansRequestedCriteria`, `testComparePlansEmptyCriteriaAndEmptyPlan`, `testComparePlansFullTie`, `testComparePlansThreePlans`, `testIsSupportedCriterion` |
| **`PlanControllerTest.java` (Op 5)** | Test scenario selection and review | `[AI-Assisted: Claude Opus 5.5]` `POST /plans/comparison` success (`testComparePost`), 400 on malformed requests (`testComparePostBadRequest`), and 404 on unknown program (`testComparePostUnknownProgram`) |
| **`ModelTest.java` (Op 5)** | Test scenario selection and review | `[AI-Assisted: Claude Opus 5.5]` null-collection handling for plan comparison models (`testPlanComparisonModelsHandleNulls`) |
| **`Postman Collection` (Op 5) & `docs/equivalence_partitions.md`** | API verification and self-testing of `POST /plans/comparison` | `[AI-Assisted: Claude Opus 5.5]` requests 16–21 (default criteria, requested criterion with default plan IDs, 400 for one plan, 400 for unsupported criterion, 404 for unknown program / pre-earliest catalogYear) and Op 5 equivalence partition tables |
| **`README.md` §3.7** | Operation 5 design; limited the change to the Operation 5 section | `[AI-Assisted: Claude Opus 5.5]` endpoint spec, criteria, status codes, sample request/response, field descriptions |
| **Operation 6 (overall)** | Idea, specification, and organization of the work (Nicolas Tabet): defined inputs/processing/output, required a plan before coding, reviewed and approved it, chose the single derived elective category, scoped the README change, and ran the Postman suite | `[AI-Assisted: Claude Opus 5.5]` implementation of the files below |
| **`ProgramController.java`** | Endpoint skeleton (`/programs/{programId}/requirements`) | `[AI-Assisted: Claude Opus 5.5]` 400 validation for blank `programId` / non-positive `catalogYear`, `DegreeRequirements` response type |
| **`DegreeProgramService.java`** | Service skeleton and repository wiring (constructor) | `[AI-Assisted: Claude Opus 5.5]` catalog expansion of course IDs, single `ELECTIVES` category, unresolved course reporting (`buildRequirements`, `resolveCourses`) |
| **`DegreeRequirements.java`, `RequirementCourse.java`, `ElectiveCategory.java`** | Response shape requested in the specification | `[AI-Assisted: Claude Opus 5.5]` entire classes |
| **`AcademicDataStore.java` (Op 6)** | Requirement that the "applicable version" of the rules be returned | `[AI-Assisted: Claude Opus 5.5]` catalog-year version selection in `findProgramById` and the `CS_BS` 2025 seed |
| **`DegreeProgramServiceTest.java`** | Test review | `[AI-Assisted: Claude Opus 5.5]` entire class |
| **`ProgramControllerTest.java`** | Original found/not-found tests | `[AI-Assisted: Claude Opus 5.5]` sample fixture, extended response assertions, catalog-year, `catalogYear=1` boundary, and 400 tests |
| **`AcademicDataStoreTest.java` (Op 6)** | Test review | `[AI-Assisted: Claude Opus 5.5]` `testFindProgramByIdCatalogYearSelection`, `testSaveProgramNewVersion`, `testFindProgramByIdCatalogYearBoundaries` |
| **`Postman Collection` (Op 6)** | Ran the suite with newman against the live service | `[AI-Assisted: Claude Opus 5.5]` requests 9–10, extended assertions in request 8, request 5 switched to `POST` |
| **`README.md` §3.5** | Limited the change to the Operation 6 section | `[AI-Assisted: Claude Opus 5.5]` version selection rules, status codes, example response, field descriptions, bad-usage scenario 5 |
| **Operation 4 (overall)** | Issue #12 ownership, multi-strategy planner architecture, API contract, core planning logic, equivalence-partition design, PR review & verification | `[AI-Assisted: Claude 5 Sonnet]` boilerplate & helper blocks listed below |
| **`PlanGenerationRequest.java`** | Field design, constructors, defensive-copy semantics, Op 5 model reuse requirement | `[AI-Assisted: Claude 5 Sonnet]` fluent `with*` builder helpers |
| **`PlanGenerationResult.java`** | Response shape, constructor, unmodifiable-view getters | `[AI-Assisted: Claude 5 Sonnet]` defensive-copy setter block (`setPlans` through `setLimitations`) |
| **`PlanGenerationService.java`** | Multi-strategy planner design, `generatePlan` orchestration, request validation, bridge-prerequisite expansion, comparator & slack logic, term progression, diagnostics | `[AI-Assisted: Claude 5 Sonnet]` `letterGradeToPoints` grade mapping |
| **`PlanController.java` (Op 4)** | `/plans/generation` endpoint mapping & status-code policy | `[AI-Assisted: Claude 5 Sonnet]` `generatePost` handler and `PlanGenerationService` injection |
| **`PlanGenerationServiceTest.java`** | Equivalence-partition & boundary test design | `[AI-Assisted: Claude 5 Sonnet]` `makeCourse`/`baseRequest` test fixture builders |
| **`PlanGenerationIntegrationTest.java`** | Class & internal integration test design (Op 6->4->5->2->3), HTTP pipeline design | `[AI-Assisted: Claude 5 Sonnet]` HTTP payload/fixture serialization |
| **`PlanControllerTest.java` & `ModelTest.java` (Op 4)** | Request/response contract and model coverage design | `[AI-Assisted: Claude 5 Sonnet]` Op 4 mock MVC and model test cases |
| **`Postman Collection` (Op 4) & `docs/equivalence_partitions.md`** | Live API verification and partition mapping design | `[AI-Assisted: Claude 5 Sonnet]` requests 11-15 and partition mapping tables |
| **`README.md` §3.6** | Operation 4 API documentation and Op 6->Op 4->Op 5 workflow | `[AI-Assisted: Claude 5 Sonnet]` endpoint spec, call-order & bad-usage scenario |
| **`PlanController.java` (Op 2 cleanup)** | Removed dead `resolveRequest` helper | — |
| **`PostgresPersistenceConfig`, `PostgresCourseRepository`, `PostgresClientTrackingRepository`, `V3__create_client_tracking_tables.sql`** | Schema extensions, `CourseRepository` Postgres contract, Cloud Run/Flyway wiring architecture | `[AI-Assisted: Claude 5 Sonnet]` parameterized SQL queries, JDBC mappers, programmatic transactions |
| **`ClientInstanceInterceptor`, `ClientWorkspaceController`, Client Models, `InMemoryClientTrackingRepository`** | Multi-instance identification policy (`X-Client-Instance-Id` + `X-Forwarded-For`) & scoped plan endpoints | `[AI-Assisted: Claude 5 Sonnet]` interceptor, controller endpoints, immutable DTOs |
| **`client/dina_client.py`, `client/e2e_client_test.py`, `Dockerfile`, `deploy/deploy-cloud-run.sh`, `.github/workflows/gradle-build.yml`** | Zero-coupling REST client requirements, concurrent multi-instance demo spec, GCP Cloud Run + Cloud SQL deployment | `[AI-Assisted: Claude 5 Sonnet]` Python CLI client, E2E test harness, container & CI workflow definitions |
| **`ServiceClassAndInternalIntegrationTest`, `PostgresExternalIntegrationTest`, `ClientWorkspaceControllerTest`, `PostgresRepositoriesUnitTest`, `docs/equivalence_partitions.md`** | Class/internal/external integration test strategy & Ops 1–6 test reuse requirements | `[AI-Assisted: Claude 5 Sonnet]` JUnit 5 tests, partition tables, Postman requests `22–28` |
