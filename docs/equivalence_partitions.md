# Operations 4 & 5 Equivalence Partitions & Boundary Test Mapping

This document specifies the input equivalence partitions, boundary values (`below`, `at`, `above`), and test mappings for **Operation 4 (`POST /plans/generate`)** at both the unit (`PlanGenerationService`) and API (`PlanController` / `PlanGenerationIntegrationTest`) levels (sections 1–2), and for **Operation 5 (`POST /plans/compare`)** at both the unit (`PlanComparisonService`) and API (`PlanController` / Postman) levels (sections 3–4).

---

## 1. Unit-Level Equivalence Partitions (`PlanGenerationService`)

| Input / Parameter | Partition / Condition | Boundary / Representative Values | Expected Outcome | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- | :--- |
| `request` | Null request object | `null` | Throws `IllegalArgumentException` | `PlanGenerationServiceTest#testProgramAndCatalogYearValidationPartitions` |
| `programId` + `degreeRequirements` | Both missing or blank | `programId=null`, `"   "`, `degreeRequirements=null` | Throws `IllegalArgumentException` | `PlanGenerationServiceTest#testProgramAndCatalogYearValidationPartitions` |
| `programId` (stored lookup) | Valid known program ID | `"CS_BS"`, `"CS_MS"`, `"SIMPLE"` | Resolves program and plans courses | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions`, `PlanGenerationIntegrationTest#testClassCsBsFourSemesterFromScratch` |
| `programId` (stored lookup) | Unknown program ID | `"UNKNOWN"`, `"CIVIL_ENG"` | Throws `NoSuchElementException` | `PlanGenerationServiceTest#testProgramAndCatalogYearValidationPartitions` |
| `degreeRequirements` (inline) | Blank ID with blank `request.programId`; negative credits/year | `programId=" "`, `totalCreditsRequired=-1`, `catalogYear=-2026` | Throws `IllegalArgumentException` | `PlanGenerationServiceTest#testProgramAndCatalogYearValidationPartitions` |
| `degreeRequirements` (inline) | Valid inline program (with fallback `request.programId`) | `DegreeProgram(null, ..., 2026, 20, ...)` + `programId="INLINE_CS"` | Uses inline rules with `programId="INLINE_CS"` | `PlanGenerationServiceTest#testInlineRequirementsAndUnsatisfiedExplanations` |
| `catalogYear` | Non-positive (invalid) | `0` (below min), `-5` (negative) | Throws `IllegalArgumentException` | `PlanGenerationServiceTest#testProgramAndCatalogYearValidationPartitions` |
| `catalogYear` | Null or positive | `null`, `1` (min boundary), `2026` | Resolves matching/latest version | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions` |
| `semestersRemaining` | Null, below min, above max | `null`, `0` (below 1), `13` (above 12) | Throws `IllegalArgumentException` | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions` |
| `semestersRemaining` | Valid range `[1, 12]` | `1` (min), `2`–`4` (interior), `12` (max) | Generates up to `N` non-empty terms | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions`, `PlanGenerationServiceTest#testPrerequisiteChainAndTermProgression` |
| `minCreditsPerSemester` | Below min or above max | `-1` (below 0), `19` (above 18) | Throws `IllegalArgumentException` | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions` |
| `minCreditsPerSemester` | Valid range `[0, 18]` (`<= max`) | `null` (defaults to `0`), `0` (min), `9`, `18` (max) | Enforces target minimum or explains shortfall | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions`, `PlanGenerationServiceTest#testInlineRequirementsAndUnsatisfiedExplanations` |
| `maxCreditsPerSemester` | Below min, above max, or `< minCredits` | `0` (below 1), `19` (above 18), `min=15, max=12` | Throws `IllegalArgumentException` | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions` |
| `maxCreditsPerSemester` | Valid range `[1, 18]` | `null` (defaults to `18`), `4`, `15`, `18` (max) | Caps semester load at `<= maxCreditsPerSemester` | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions`, `PlanGenerationServiceTest#testUnschedulableEdgeCasesAndAlreadyCompletedDegree` |
| `courseLoad` | Null (defaults to `BALANCED`) or supported value | `null`, `"LIGHT"`, `"BALANCED"`, `"heavy"` | Adjusts soft credit cap and strategy order | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions`, `PlanGenerationServiceTest#testTranscriptGradeRulesRetakesAndInProgress`, `PlanGenerationServiceTest#testStaticHelperValidators` |
| `courseLoad` | Blank or unsupported enum | `""`, `"EXTREME"` | Throws `IllegalArgumentException` | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions`, `PlanGenerationServiceTest#testStaticHelperValidators` |
| `startTerm` | Null (defaults to `FALL2026`) or valid `SEASONYYYY` | `null`, `"FALL2026"`, `"SPRING2027"`, `"fall2026"` | Advances term sequence accurately | `PlanGenerationServiceTest#testPrerequisiteChainAndTermProgression`, `PlanGenerationServiceTest#testStaticHelperValidators` |
| `startTerm` | Blank or malformed term | `" "`, `"WINTER2026"`, `"FALL26"` | Throws `IllegalArgumentException` | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions`, `PlanGenerationServiceTest#testStaticHelperValidators` |
| `maxPlans` | Below min or above max | `0` (below 1), `6` (above 5) | Throws `IllegalArgumentException` | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions` |
| `maxPlans` | Valid range `[1, 5]` | `null` (defaults to `3`), `1` (min), `5` (max) | Returns up to `maxPlans` distinct valid plans | `PlanGenerationServiceTest#testNumericAndEnumBoundaryPartitions` |
| `completedCourses` | Passing vs failing/withdrawn/retake/duplicate | `"A"`, `"A-"`, `"F"`, `"W"`, `"C"` (< `"B-"`), `credits=0` | Only passing courses satisfy prereqs/credits once | `PlanGenerationServiceTest#testTranscriptGradeRulesRetakesAndInProgress` |
| `inProgressCourses` & `excludedCourses` | In-progress / excluded required / excluded prereq | `inProgress=["C4"]`, `excluded=["EXCLUDED_REQ", "EXCL_PRE"]` | Skips in-progress; explains blocked required courses | `PlanGenerationServiceTest#testTranscriptGradeRulesRetakesAndInProgress`, `PlanGenerationServiceTest#testMissingOrExcludedPrerequisiteBlocksRequiredCourse` |
| Schedule / Graph Constraints | Overlapping times, adjacent/different days, unparseable strings, cycles, missing catalog courses | `MW 9:00-10:15` vs `W 10:00-11:00`, `MW 10:15-11:30`, `TBA`, `P1<->P2` | Separates conflicting courses; terminates cycles safely with explanations | `PlanGenerationServiceTest#testTimeConflictAvoidanceAndNonOverlappingSchedules`, `PlanGenerationServiceTest#testUnparseableMeetingTimeFallback`, `PlanGenerationServiceTest#testUnschedulableEdgeCasesAndAlreadyCompletedDegree` |

---

## 2. API-Level Equivalence Partitions (`POST /plans/generate`)

| Endpoint & Scenario | Partition / Boundary Tested | Expected HTTP Status & Body | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- |
| `POST /plans/generate` (valid request) | Valid `CS_BS` / `CS_MS` payload with completed courses, credit bounds, preferences, `maxPlans` | `200 OK`; JSON contains `programId`, `catalogYear`, `degreeCompletable`, non-empty `plans` in `CandidatePlan`/`PlanSemester` format, and constraint explanations | `PlanControllerTest#testGeneratePostSuccessAndPayloadForwarding`, `PlanGenerationIntegrationTest#testHttpEndToEndPipelineAndApiBoundaries`, Postman #11, #13 |
| `POST /plans/generate` -> `POST /plans/compare` | Interoperability partition: Op 4 output piped directly into Op 5 | `200 OK`; all generated plans evaluate as `feasible: true` with `issues: []` | `PlanGenerationIntegrationTest#testHttpEndToEndPipelineAndApiBoundaries`, Postman #12 |
| `POST /plans/generate` (malformed JSON / invalid bounds) | Malformed JSON; `semestersRemaining` = `0`, `13`; `maxCreditsPerSemester` = `19`; `min > max`; invalid `courseLoad`/`startTerm`; `maxPlans` = `6` | `400 Bad Request` | `PlanControllerTest#testGeneratePostBadRequest`, `PlanGenerationIntegrationTest#testHttpEndToEndPipelineAndApiBoundaries`, Postman #14 |
| `POST /plans/generate` (unknown program / pre-earliest catalogYear) | `programId="CIVIL_ENG"` or `programId="CS_BS", catalogYear=2020` | `404 Not Found` | `PlanControllerTest#testGeneratePostUnknownProgram`, `PlanGenerationIntegrationTest#testHttpEndToEndPipelineAndApiBoundaries`, Postman #15 |

---

## 3. Unit-Level Equivalence Partitions (`PlanComparisonService`)

| Input / Parameter | Partition / Condition | Boundary / Representative Values | Expected Outcome | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- | :--- |
| `criteria` | Null or empty (defaults to all three) | `null`, `[]` | Ranks `REQUIREMENTS_SATISFIED`, `CREDIT_BALANCE`, `CONFLICTS`, in that order | `PlanComparisonServiceTest#testComparePlansDefaultCriteria` (`null`), `PlanComparisonServiceTest#testComparePlansEmptyCriteriaAndEmptyPlan` (`[]`), Postman #16 (omitted) |
| `criteria` | Supported names in any case or with whitespace | `" credit_balance"`, `"Requirements_Satisfied"`, `" conflicts "` | Trimmed and upper-cased; only requested criteria ranked, in request order | `PlanComparisonServiceTest#testComparePlansRequestedCriteria`, `PlanComparisonServiceTest#testIsSupportedCriterion` |
| `criteria` (name check) | Unsupported or null name | `"COST"`, `null` | `isSupportedCriterion` returns `false` | `PlanComparisonServiceTest#testIsSupportedCriterion` |
| `planId` | Present and non-blank | `"SPLIT"`, `"EVEN"` | ID echoed back unchanged | `PlanComparisonServiceTest#testComparePlansDefaultCriteria` |
| `planId` | Null or blank (defaults to `PLAN_<position>`) | `null`, `" "` | Named by 1-based position (`PLAN_1`, `PLAN_2`) | `PlanComparisonServiceTest#testComparePlansDefaultCriteria`, `PlanComparisonServiceTest#testComparePlansRequestedCriteria` |
| `semesters` | Multi-semester plan (carry-forward) | 2 semesters (`FALL2026` -> `SPRING2027`) | Semester *n* treats transcript + semesters `1..n-1` (grade `A`, credits `0`) as completed | `PlanComparisonServiceTest#testComparePlansDefaultCriteria` |
| `semesters` | Empty plan | `[]` (0 semesters) | `totalCredits = 0`, `creditSpread = 0`, feasible, audited on transcript only | `PlanComparisonServiceTest#testComparePlansEmptyCriteriaAndEmptyPlan` |
| Validation issues | None vs at least one | `0` (at), `1` (above) | `feasible = true` / `false`; each message prefixed with `[<term>] ` | `PlanComparisonServiceTest#testComparePlansDefaultCriteria` |
| `creditSpread` | Even vs uneven load | `[6, 6]` -> `0` (min), `[9, 3]` -> `6` | `CREDIT_BALANCE` picks the smaller spread among feasible plans | `PlanComparisonServiceTest#testComparePlansRequestedCriteria` |
| Ranking | Feasible vs infeasible | One feasible, one infeasible plan | Feasible plan wins every default criterion | `PlanComparisonServiceTest#testComparePlansDefaultCriteria` |
| Ranking (tie-breakers) | Equal outstanding count, different credits toward degree | `outstanding = 1` for both; `creditsTowardDegree` `12` vs `9` | `REQUIREMENTS_SATISFIED` picks the higher credits | `PlanComparisonServiceTest#testComparePlansRequestedCriteria` |
| Ranking (full tie) | All metrics equal | Two identical plans | Plan listed first wins | `PlanComparisonServiceTest#testComparePlansFullTie` |
| `plans` | Above the minimum count | `3` plans | Every plan evaluated; best chosen among all | `PlanComparisonServiceTest#testComparePlansThreePlans` |
| `programId` | Unknown program ID | `"CIVIL_ENG"` | `DegreeAuditService` throws `IllegalArgumentException` | `PlanControllerTest#testComparePostUnknownProgram` (mocked), Postman #20 |
| Model collections | Null lists and maps on every Op 5 model | `setPlans(null)`, `setCriteria(null)`, `setIssues(null)` | Replaced by empty collections (no `NullPointerException`) | `ModelTest#testPlanComparisonModelsHandleNulls` |

---

## 4. API-Level Equivalence Partitions (`POST /plans/compare`)

| Endpoint & Scenario | Partition / Boundary Tested | Expected HTTP Status & Body | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- |
| `POST /plans/compare` (valid request, default criteria) | `CS_MS` payload with `2` plans (min): feasible `SEQUENCED` and `RUSHED` with an unmet prerequisite | `200 OK`; per-plan metrics, `[FALL2026]`-tagged `UNMET_PREREQUISITE`, all three criteria -> `SEQUENCED` | `PlanControllerTest#testComparePost`, Postman #16 |
| `POST /plans/compare` (requested criterion, no plan IDs) | `"criteria": ["credit_balance"]`; `planId` omitted | `200 OK`; IDs `PLAN_1`/`PLAN_2`; `bestPlanByCriterion` has only `CREDIT_BALANCE` | Postman #17 |
| `POST /plans/compare` (missing program) | `programId` = `null`, `" "` | `400 Bad Request` | `PlanControllerTest#testComparePostBadRequest` |
| `POST /plans/compare` (too few plans) | `1` plan (below 2); `0` plans | `400 Bad Request` | `PlanControllerTest#testComparePostBadRequest`, Postman #18 (`1` plan) |
| `POST /plans/compare` (unsupported criterion) | `["COST"]`, `[null]` | `400 Bad Request` | `PlanControllerTest#testComparePostBadRequest`, Postman #19 |
| `POST /plans/compare` (malformed JSON) | Unparseable body | `400 Bad Request` | `PlanControllerTest#testComparePostBadRequest` |
| `POST /plans/compare` (unknown program) | `programId="CIVIL_ENG"` | `404 Not Found` | `PlanControllerTest#testComparePostUnknownProgram`, Postman #20 |
| `POST /plans/compare` (pre-earliest catalogYear) | `programId="CS_BS", catalogYear=2020` | `404 Not Found` | Postman #21 |
