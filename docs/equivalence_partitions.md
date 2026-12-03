# Operation 4 Equivalence Partitions & Boundary Test Mapping

This document specifies the input equivalence partitions, boundary values (`below`, `at`, `above`), and test mappings for **Operation 4 (`POST /plans/generate`)** at both the unit (`PlanGenerationService`) and API (`PlanController` / `PlanGenerationIntegrationTest`) levels.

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
