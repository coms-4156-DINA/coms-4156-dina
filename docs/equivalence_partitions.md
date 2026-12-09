# Complete Equivalence Partitions, Boundary Values & Test Reuse Matrix

This document specifies input equivalence partitions, boundary values (`below`, `at`, `above`), expected outcomes, and mapped unit/API/integration/Postman tests across **all six core operations (Operations 1–6)** and the **Multi-Instance Client Workspace endpoints (`/clients`, `/plans/saved`)**, plus the **Test Reuse Matrix** documenting how mock-based tests are re-executed against the real `AcademicDataStore` and live PostgreSQL (`PostgresCourseRepository` / `PostgresClientTrackingRepository`).

---

## 1. Operation 1 — Search & Retrieve Courses (`CourseService`, `GET /courses`, `GET /courses/{courseId}`)

### 1.1 Unit Partitions (`CourseService`)
| Input / Parameter | Partition / Condition | Boundary / Representative Values | Expected Outcome | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- | :--- |
| `department` | Null, blank, or case-insensitive filter | `null`, `"coms"`, `"COMS"` | Matches exact dept or skips filter | `CourseServiceTest#testSearchCoursesWithSeededCatalog`, `ServiceClassAndInternalIntegrationTest#testCourseSearchAndRequirementsRealCatalogReuse` |
| `level` | Below/at zero invalid boundary vs min valid boundary | `-1` (below), `0` (at), `1` (above zero / min valid), `4000` | Rejects `<= 0` with `IllegalArgumentException` (0 repo calls); valid queries repo | `CourseServiceTest#testSearchCoursesInvalidLevel`, `CourseServiceTest#testSearchCoursesNumericBoundaries`, `CourseServiceTest#testSearchCoursesWithSeededCatalog` |
| `credits` | Below/at zero invalid boundary vs min valid boundary | `0` (at invalid), `-3` (below), `1` (min valid), `3` | Rejects `<= 0` with `IllegalArgumentException` (0 repo calls); valid queries repo | `CourseServiceTest#testSearchCoursesInvalidCredits`, `CourseServiceTest#testSearchCoursesNumericBoundaries` |
| `term`, `keyword` | Null vs matching substring across ID/title/description | `"FALL"`, `"FALL2026"`, `"software"` | Sorted deterministically by `courseId` ascending | `CourseServiceTest#testSearchCoursesSortedById`, `CourseServiceTest#testSearchCoursesWithSeededCatalog` |
| `courseId` | Present (any case), missing, null | `"COMSW4156"`, `"comsw4156"`, `"NON_EXISTENT"`, `null` | `Optional<Course>` present or empty | `CourseServiceTest#testGetCourseByIdFound`, `CourseServiceTest#testGetCourseByIdNotFound`, `AcademicDataStoreTest#testFindCourseById` |

### 1.2 API Partitions (`GET /courses`, `GET /courses/{courseId}`)
| Endpoint & Scenario | Partition / Boundary Tested | Expected HTTP Status & Body | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- |
| `GET /courses` (no filters) | Empty query string | `200 OK`; full sorted catalog array | `CourseControllerTest#testGetCourses`, Postman #1 |
| `GET /courses` (valid filters) | `department=COMS&level=4000&keyword=software` | `200 OK`; filtered courses | `CourseControllerTest#testGetCoursesWithFilters`, `ServiceClassAndInternalIntegrationTest#testFullHttpPipelineAndSimultaneousInMemoryClients`, Postman #2 |
| `GET /courses` (invalid bounds / non-numeric) | `level=0`, `level=-1`, `level=abc` | `400 Bad Request` | `CourseControllerTest#testGetCoursesInvalidFilter`, `CourseControllerTest#testGetCoursesNonNumericLevel` |
| `GET /courses/{courseId}` (found / missing) | `"COMSW4156"` vs `"COMSW9999"` | `200 OK` vs `404 Not Found` | `CourseControllerTest#testGetCourseByIdFound`, `CourseControllerTest#testGetCourseByIdNotFound`, Postman #3, #4 |

---

## 2. Operation 2 — Validate Semester Schedule (`PlanValidationService`, `POST /plans/validation`)

### 2.1 Unit Partitions (`PlanValidationService`)
| Input / Parameter | Partition / Condition | Boundary / Representative Values | Expected Outcome | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- | :--- |
| `request` / `courseIds` | Null request or empty course list | `null`, `[]` | `valid=false`, `EMPTY_SCHEDULE` | `PlanValidationServiceTest#testEmptyScheduleRequest`, `PlanValidationServiceTest#testTimeBoundaryAndCaseInsensitiveDaysAndEmptyList` |
| `courseIds` elements | Null/blank strings, duplicates, unknown ID | `null`, `" "`, `["COMSW1004","COMSW1004"]`, `"COMSW9999"` | Skips blanks; flags `DUPLICATE_COURSE` / `UNKNOWN_COURSE` without aborting remaining checks | `PlanValidationServiceTest#testNullAndBlankCourseIdsSkipped`, `testDuplicateCourse`, `testUnknownCourseDoesNotStopValidation` |
| `completedCourses` | Passing grade vs failed/withdrawn grade vs duplicate retake | `"A"`, `"B"` vs `"F"` | Passing satisfies prereqs & flags `ALREADY_COMPLETED`; `"F"` does NOT satisfy prereqs & allows retake | `PlanValidationServiceTest#testValidPlan`, `testAlreadyCompletedCourse`, `testFailedCoursesDoNotSatisfyPrerequisites` |
| `currentEnrollment` | Prerequisite currently in progress | `currentEnrollment=["COMSW1004"]` | Satisfies prereq for `COMSW3134` | `PlanValidationServiceTest#testPrerequisiteSatisfiedByCurrentEnrollment` |
| `targetTerm` | Null/blank vs matching vs unoffered term | `null`, `"FALL2026"` (`FALL` vs `SPRING`-only) | Null skips check; mismatch flags `TERM_UNAVAILABLE` | `PlanValidationServiceTest#testNullTargetTermSkipsTermCheck`, `PlanValidationServiceTest#testTermUnavailable` |
| Total semester credits | Within limit (`<= 18`), exact max (`18`), above max (`19+`) | `17` (below), `18` (at), `19`/`20` (above) | `<= 18` allowed; `> 18` flags `CREDIT_LIMIT_EXCEEDED` | `PlanValidationServiceTest#testCreditLimitBoundaryAllowed`, `PlanValidationServiceTest#testCreditLimitExceeded` |
| `meetingTimes` | Disjoint days, adjacent touching (`11:25`), 1-digit hour (`9:00`), case-insensitive days (`mw`), malformed matching (`TBA` vs `tba`, `MW TBA-10:15`), mismatched malformed (`TBA` vs `TBD`), reversed range (`14:00-12:00`) | Touching=`10:10-11:25` & `11:25-12:40`, `9:00-10:15` vs `10:00-11:00`, `"TBA"` vs `" tba "` | Touching/different-day/reversed/mismatched -> no conflict; overlaps & matching malformed -> `TIME_CONFLICT` | `PlanValidationServiceTest#testTimeBoundaryAndCaseInsensitiveDaysAndEmptyList`, `testOneDigitHourOverlap`, `testSingleTokenMalformedTimesConflict`, `testReversedTimeRangeDoesNotConflict`, `testIdenticalMalformedMeetingTimesConflict`, `testDifferentMalformedMeetingTimesDoNotConflict` |

### 2.2 API Partitions (`POST /plans/validation`)
| Endpoint & Scenario | Partition / Boundary Tested | Expected HTTP Status & Body | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- |
| `POST /plans/validation` (valid) | Satisfied prereq, offered term, `<= 18` credits | `200 OK`, `valid: true`, `issues: []` | `PlanControllerTest#testValidatePost`, Postman #5 |
| `POST /plans/validation` (violations / failed prereq) | Time conflict, unmet prereq, failed prior `grade: "F"` | `200 OK`, `valid: false`, typed `issues` list | `PlanControllerTest#testValidatePostReturnsIssues`, `ServiceClassAndInternalIntegrationTest#testFullHttpPipelineAndSimultaneousInMemoryClients`, Postman #6, #22 |
| `POST /plans/validation` (malformed JSON / unsupported `GET`) | Broken JSON body; `GET /plans/validation` | `400 Bad Request`; `405 Method Not Allowed` | `PlanControllerTest#testValidatePostMalformedJson`, `PlanControllerTest#testValidateGetNotSupported` |

---

## 3. Operation 3 — Degree Progress Audit (`DegreeAuditService`, `POST /degree-audit`)

### 3.1 Unit Partitions (`DegreeAuditService`)
| Input / Parameter | Partition / Condition | Boundary / Representative Values | Expected Outcome | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- | :--- |
| `request` / `programId` | Null request, null `programId`, unknown program | `null`, `CIVIL_ENG` | Throws `IllegalArgumentException` | `DegreeAuditServiceTest#testAuditNullValidationAndCatalogCreditFallback`, `testAuditUnknownProgram` |
| `completedCourses` grades | Passing above min (`A`), below program min (`C` < `B-`), explicit fail (`F`), unrecognized (`Z` with vs without min grade), `credits <= 0` fallback | `"A"`, `"C"` (min `B-`), `"F"`, `"Z"`, `credits=0` | Only passing grades >= min count; `credits <= 0` resolves from course catalog; unrecognized passes only if program has no min | `DegreeAuditServiceTest#testAuditCompleteDegree`, `testAuditGradeBelowProgramMinimum`, `testAuditFailingGradeIgnored`, `testAuditGarbageGradeFailsWithMinimum`, `testAuditGarbageGradePassesWithoutMinimum`, `testAuditNullValidationAndCatalogCreditFallback` |
| Retakes & duplicates | Fail after pass, pass after fail, identical duplicate entry | `["A", "C"]`, `["C", "A"]`, `["A", "A"]` | Earlier pass preserved; retake pass succeeds; no double-counted credits | `DegreeAuditServiceTest#testAuditRetakeKeepsEarlierPass`, `testAuditRetakeImprovementCounts`, `testAuditDuplicatePassingCourseNoDoubleCount` |
| `inProgressCourses` & electives | Core in progress vs core complete with credit deficit | `inProgress=["COMSW4118"]`, `elective=["COMSW4118"]` | Tagged `(IN PROGRESS)`, omitted from `coursesStillNeeded`; reports elective deficit & options | `DegreeAuditServiceTest#testAuditInProgressCourseTaggedAndExcluded`, `testAuditElectiveTracking` |

### 3.2 API Partitions (`POST /degree-audit`)
| Endpoint & Scenario | Partition / Boundary Tested | Expected HTTP Status & Body | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- |
| `POST /degree-audit` (valid) | Known `CS_MS` + transcript | `200 OK` with `creditsEarned`, `requirements` | `DegreeAuditControllerTest#testAuditPostSuccess`, Postman #7 |
| `POST /degree-audit` (null / blank `programId`) | `programId=null`, `"   "` | `400 Bad Request` | `DegreeAuditControllerTest#testAuditPostNullProgramId`, `testAuditPostBlankProgramId` |
| `POST /degree-audit` (unknown program) | `programId="UNKNOWN"` | `404 Not Found` | `DegreeAuditControllerTest#testAuditPostUnknownProgramId`, Postman #23 |

---

## 4. Operation 4 — Generate Valid Semester Plans (`PlanGenerationService`, `POST /plans/generation`)

### 4.1 Unit-Level Equivalence Partitions (`PlanGenerationService`)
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

### 4.2 API-Level Equivalence Partitions (`POST /plans/generation`)
| Endpoint & Scenario | Partition / Boundary Tested | Expected HTTP Status & Body | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- |
| `POST /plans/generation` (valid request) | Valid `CS_BS` / `CS_MS` payload with completed courses, credit bounds, preferences, `maxPlans` | `200 OK`; JSON contains `programId`, `catalogYear`, `degreeCompletable`, non-empty `plans` in `CandidatePlan`/`PlanSemester` format, and constraint explanations | `PlanControllerTest#testGeneratePostSuccessAndPayloadForwarding`, `PlanGenerationIntegrationTest#testHttpEndToEndPipelineAndApiBoundaries`, Postman #11, #13 |
| `POST /plans/generation` -> `POST /plans/comparison` | Interoperability partition: Op 4 output piped directly into Op 5 | `200 OK`; all generated plans evaluate as `feasible: true` with `issues: []` | `PlanGenerationIntegrationTest#testHttpEndToEndPipelineAndApiBoundaries`, Postman #12 |
| `POST /plans/generation` (malformed JSON / invalid bounds) | Malformed JSON; `semestersRemaining` = `0`, `13`; `maxCreditsPerSemester` = `19`; `min > max`; invalid `courseLoad`/`startTerm`; `maxPlans` = `6` | `400 Bad Request` | `PlanControllerTest#testGeneratePostBadRequest`, `PlanGenerationIntegrationTest#testHttpEndToEndPipelineAndApiBoundaries`, Postman #14 |
| `POST /plans/generation` (unknown program / pre-earliest catalogYear) | `programId="CIVIL_ENG"` or `programId="CS_BS", catalogYear=2020` | `404 Not Found` | `PlanControllerTest#testGeneratePostUnknownProgram`, `PlanGenerationIntegrationTest#testHttpEndToEndPipelineAndApiBoundaries`, Postman #15 |

---

## 5. Operation 5 — Compare Alternative Plans (`PlanComparisonService`, `POST /plans/comparison`)

### 5.1 Unit-Level Equivalence Partitions (`PlanComparisonService`)
| Input / Parameter | Partition / Condition | Boundary / Representative Values | Expected Outcome | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- | :--- |
| `criteria` | Null or empty (defaults to all three) | `null`, `[]` | Ranks `REQUIREMENTS_SATISFIED`, `CREDIT_BALANCE`, `CONFLICTS`, in that order | `PlanComparisonServiceTest#testComparePlansDefaultCriteria` (`null`), `testComparePlansEmptyCriteriaAndEmptyPlan` (`[]`), Postman #16 |
| `criteria` | Supported names in any case or with whitespace | `" credit_balance"`, `"Requirements_Satisfied"`, `" conflicts "` | Trimmed and upper-cased; only requested criteria ranked, in request order | `PlanComparisonServiceTest#testComparePlansRequestedCriteria`, `testIsSupportedCriterion` |
| `criteria` (name check) | Unsupported or null name | `"COST"`, `null` | `isSupportedCriterion` returns `false` | `PlanComparisonServiceTest#testIsSupportedCriterion` |
| `planId` | Present vs null/blank | `"SPLIT"`, `null`, `" "` | Echoed back or defaulted to `PLAN_<position>` | `PlanComparisonServiceTest#testComparePlansDefaultCriteria`, `testComparePlansRequestedCriteria` |
| `semesters` | Carry-forward vs empty | 2 semesters (`FALL2026` -> `SPRING2027`), `[]` | Earlier semesters feed later prereqs; empty plan yields `0` credits/`0` spread | `PlanComparisonServiceTest#testComparePlansDefaultCriteria`, `testComparePlansEmptyCriteriaAndEmptyPlan`, `ServiceClassAndInternalIntegrationTest#testPlanComparisonInternalAssemblyWithoutMocks` |
| Ranking & ties | Feasible vs infeasible, tie-breaker, full tie, `3` plans | `SEQUENCED` vs `RUSHED`, identical metrics, `3` plans | Feasible wins; ties broken by higher credits then request order | `PlanComparisonServiceTest#testComparePlansFullTie`, `testComparePlansThreePlans`, `ServiceClassAndInternalIntegrationTest#testPlanComparisonInternalAssemblyWithoutMocks` |
| Model collections | Null lists and maps on every Op 5 model | `setPlans(null)`, `setCriteria(null)`, `setIssues(null)` | Replaced by empty collections (no `NullPointerException`) | `ModelTest#testPlanComparisonModelsHandleNulls` |

### 5.2 API-Level Equivalence Partitions (`POST /plans/comparison`)
| Endpoint & Scenario | Partition / Boundary Tested | Expected HTTP Status & Body | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- |
| `POST /plans/comparison` (valid request, default criteria) | `CS_MS` payload with `2` plans (min): feasible `SEQUENCED` and `RUSHED` | `200 OK`; `[FALL2026]`-tagged issue; `SEQUENCED` wins all criteria | `PlanControllerTest#testComparePost`, `ServiceClassAndInternalIntegrationTest#testPlanComparisonInternalAssemblyWithoutMocks`, Postman #16 |
| `POST /plans/comparison` (requested criterion, no IDs) | `"criteria": ["credit_balance"]`; omitted `planId` | `200 OK`; `PLAN_1`/`PLAN_2`; `CREDIT_BALANCE` only | Postman #17 |
| `POST /plans/comparison` (missing program / `< 2` plans / bad criterion / broken JSON) | `programId=null`/`" "`, `0` or `1` plans, `["COST"]`, `[null]`, broken JSON | `400 Bad Request` | `PlanControllerTest#testComparePostBadRequest`, Postman #18, #19 |
| `POST /plans/comparison` (unknown program / pre-earliest year) | `programId="CIVIL_ENG"`, `CS_BS` `2020` | `404 Not Found` | `PlanControllerTest#testComparePostUnknownProgram`, Postman #20, #21 |

---

## 6. Operation 6 — Retrieve Degree Requirements (`DegreeProgramService`, `GET /programs/{programId}/requirements`)

### 6.1 Unit Partitions (`DegreeProgramService` & Repository Version Selection)
| Input / Parameter | Partition / Condition | Boundary / Representative Values | Expected Outcome | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- | :--- |
| `programId` | Known (case-insensitive) vs unknown vs null | `"CS_BS"`, `"cs_bs"`, `"UNKNOWN"`, `null` | Returns expanded requirements or empty `Optional` | `DegreeProgramServiceTest#testRequirementsAreExpanded`, `testUnknownProgramReturnsEmpty`, `AcademicDataStoreTest#testFindProgramByIdCatalogYearSelection`, `PostgresExternalIntegrationTest#testPostgresCourseRepositoryMatchesCatalogContract` |
| `catalogYear` | Null (newest), exact match (`2025`, `2026`), between/above versions (`2027`, `2030`), below earliest (`1`, `2020`, `2024`) | `null`, `1` (lowest valid), `2024` (below earliest), `2025` (at earliest), `2026` (at newest), `2027` (above newest), `2030` | Resolves newest version `<= catalogYear` or empty if below earliest | `AcademicDataStoreTest#testFindProgramByIdCatalogYearSelection`, `testFindProgramByIdCatalogYearBoundaries`, `testSaveProgramNewVersion`, `ServiceClassAndInternalIntegrationTest#testCourseSearchAndRequirementsRealCatalogReuse`, `PostgresExternalIntegrationTest#testPostgresCourseRepositoryMatchesCatalogContract` |
| Catalog expansion | Present courses, unresolved course IDs, empty required/elective lists | `"GHOST"`, `null`/`[]` | Separates `unresolvedCourseIds`; totals required credits cleanly | `DegreeProgramServiceTest#testUnresolvedCourseIds`, `DegreeProgramServiceTest#testEmptyProgram`, `DegreeProgramServiceTest#testModelNullLists` |

### 6.2 API Partitions (`GET /programs/{programId}/requirements`)
| Endpoint & Scenario | Partition / Boundary Tested | Expected HTTP Status & Body | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- |
| `GET /programs/{programId}/requirements` (found / with `catalogYear`) | `CS_BS`, `catalogYear=2025`, `catalogYear=2026` | `200 OK`; `requiredCourses`, `electiveCategories`, `resolved` credits | `ProgramControllerTest#testGetProgramRequirementsFound`, `testGetProgramRequirementsWithCatalogYear`, Postman #8, #9 |
| `GET /programs/{programId}/requirements?catalogYear=1` (min valid year) | Lowest valid year (`1`, above `0`); earlier than every version | Passes validation and reaches service; `404 Not Found` | `ProgramControllerTest#testGetProgramRequirementsMinimumValidYear` |
| `GET /programs/{programId}/requirements` (invalid inputs) | `programId=" "`, `catalogYear=0`, `catalogYear=-1`, `catalogYear=abc` | `400 Bad Request` | `ProgramControllerTest#testGetProgramRequirementsBlankId`, `testGetProgramRequirementsInvalidYear`, `testGetProgramRequirementsNonNumericYear` |
| `GET /programs/{programId}/requirements` (not found / pre-earliest) | `CIVIL_ENG`, `CS_BS` `2020` | `404 Not Found` | `ProgramControllerTest#testGetProgramRequirementsNotFound`, Postman #10 |

---

## 7. Multi-Instance Client Workspace & Saved Plans (`/clients`, `/plans/saved`)

### 7.1 Unit, Repository & API Partitions
| Input / Endpoint | Partition / Condition | Boundary / Representative Values | Expected Outcome | Mapped Test Method(s) |
| :--- | :--- | :--- | :--- | :--- |
| `X-Client-Instance-Id` | Explicit instance ID vs omitted fallback | `"cli-a"`, `"cli-b"`, omitted (resolved via IP) | Tracks independent `ClientInstanceSummary` rows and echoes header | `ClientWorkspaceControllerTest#testListClients`, `InMemoryClientTrackingRepositoryTest#testMultiInstanceIsolationAndHistory`, `PostgresExternalIntegrationTest#testHttpMultiClientIsolationPersistedInPostgres` |
| `GET /clients/me`, `GET /clients/{id}` | Valid positive `limit`, zero/negative `limit` boundary, unknown instance | `limit=1`, `20`, `0` (at zero), `-1` (below), `"missing"` | `200 OK` (trimmed list) / `400 Bad Request` / `404 Not Found` | `ClientWorkspaceControllerTest#testGetMyClientActivityAndBoundaries`, `testGetClientById`, `InMemoryClientTrackingRepositoryTest#testMultiInstanceIsolationAndHistory`, Postman #26 |
| `POST /plans/saved` | Valid payload, blank `programId`/`planId`, `catalogYear <= 0`, unknown program | `catalogYear=0` (at), `2026` (valid), `"UNKNOWN"` | `201 Created` / `400 Bad Request` / `404 Not Found` | `ClientWorkspaceControllerTest#testSavedPlanLifecycleAndPartitions`, Postman #24, #25 |
| `GET` / `DELETE /plans/saved` | Same `planId` across concurrent instances (`cli-a` vs `cli-b`) | `alice:GRAD_PLAN`, `bob:GRAD_PLAN` | Complete per-instance isolation (`204` own delete, `404` other instance) | `InMemoryClientTrackingRepositoryTest#testSavedPlanScoping`, `ServiceClassAndInternalIntegrationTest#testFullHttpPipelineAndSimultaneousInMemoryClients`, `PostgresExternalIntegrationTest#testHttpMultiClientIsolationPersistedInPostgres`, Postman #26, #28 |

---

## 8. Test Reuse & Integration Coverage Matrix

| Category | Real Collaborators Wired (No Mocks) | Reused Scenarios Documented | Test Class |
| :--- | :--- | :--- | :--- |
| **Class Tests (Op 4 & Multi-Unit Models)** | `PlanGenerationService` + `AcademicDataStore` + `ModelTest` | Exercises scheduling constraints, prerequisite depth, cycle safety, and defensive-copy models end to end | `PlanGenerationIntegrationTest` |
| **Class & Internal Integration Tests (Ops 1, 2, 3, 5, 6)** | `CourseService`, `PlanValidationService`, `DegreeAuditService`, `PlanComparisonService`, `DegreeProgramService`, `AcademicDataStore`, `InMemoryClientTrackingRepository`, `MockMvc` | Directly reuses unit & controller test cases from `CourseServiceTest`, `PlanValidationServiceTest`, `DegreeAuditServiceTest`, `PlanComparisonServiceTest`, and `ProgramControllerTest` with Mockito test doubles replaced by real `AcademicDataStore` + real cross-service calls | `ServiceClassAndInternalIntegrationTest`, `PlanGenerationIntegrationTest` |
| **External Resource Integration Tests (Live PostgreSQL 16 + Flyway V1–V3)** | `PostgresPersistenceConfig`, Flyway `V1`–`V3`, `PostgresCourseRepository`, `PostgresClientTrackingRepository`, `MockMvc` | Directly reuses repository contracts from `AcademicDataStoreTest` and HTTP multi-instance API isolation scenarios backed by real PostgreSQL tables (`course`, `degree_program`, `client_instance`, `client_request_log`, `saved_plan`) | `PostgresExternalIntegrationTest` |
| **End-to-End Client/Service Tests** | Independent `client/dina_client.py` CLI processes over HTTP against live DINA server (local + Cloud Run + Cloud SQL) | Automated multi-instance E2E test harness + manual checklist | [`client/e2e_client_test.py`](../client/e2e_client_test.py), [`client/README.md`](../client/README.md) |
