package com.dina.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.dina.model.CompletedCourse;
import com.dina.model.Course;
import com.dina.model.DegreeProgram;
import com.dina.model.PlanGenerationRequest;
import com.dina.model.PlanGenerationResult;
import com.dina.model.PlanSemester;
import com.dina.repository.CourseRepository;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for PlanGenerationService covering equivalence partitions,
 * boundary conditions, prerequisite scheduling, conflict avoidance,
 * transcript grade rules, and limitation reporting.
 */
@ExtendWith(MockitoExtension.class)
public final class PlanGenerationServiceTest {

    /** Mock repository test double. */
    @Mock
    private CourseRepository courseRepository;

    /** Service under test. */
    private PlanGenerationService service;

    /**
     * Initializes service with mocked repository before each test.
     */
    @BeforeEach
    public void setUp() {
        service = new PlanGenerationService(courseRepository);
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Test fixture builders
    // -------------------------------------------------------------------------

    private static Course makeCourse(
            final String id,
            final String dept,
            final int credits,
            final List<String> prereqs,
            final List<String> semesters,
            final String meetingTime
    ) {
        return new Course(id, dept, 1000, "Title " + id, credits, prereqs)
                .withSemestersOffered(semesters)
                .withMeetingTimes(meetingTime == null
                        ? Collections.emptyList()
                        : Collections.singletonList(meetingTime))
                .withMinPassingGrade("C-");
    }

    private static PlanGenerationRequest baseRequest(
            final String programId,
            final Integer semesters
    ) {
        return new PlanGenerationRequest(
                programId, Collections.emptyList(), semesters, "FALL2026");
    }

    /**
     * Partition P1/P2/P3 (Request, programId, inline requirements, year):
     * verifies invalid partitions and boundary values throw
     * IllegalArgumentException or NoSuchElementException.
     */
    @Test
    public void testProgramAndCatalogYearValidationPartitions() {
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(null));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(baseRequest(null, 2)));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(baseRequest("   ", 2)));

        final DegreeProgram blankInline = new DegreeProgram(
                " ", "Blank", 2026, 6, null, null, "C-");
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(baseRequest(" ", 2)
                        .withDegreeRequirements(blankInline)));

        final DegreeProgram negativeCredits = new DegreeProgram(
                "CUSTOM", "Bad", 2026, -1, null, null, "C-");
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(baseRequest("CUSTOM", 2)
                        .withDegreeRequirements(negativeCredits)));

        final DegreeProgram negativeYear = new DegreeProgram(
                "CUSTOM", "Bad", -2026, 6, null, null, "C-");
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(baseRequest("CUSTOM", 2)
                        .withDegreeRequirements(negativeYear)));

        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withCatalogYear(0)));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withCatalogYear(-5)));

        when(courseRepository.findProgramById("UNKNOWN", null))
                .thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class,
                () -> service.generatePlan(baseRequest("UNKNOWN", 2)));
    }

    /**
     * Partition P4/P5/P6/P7/P8 (semestersRemaining, credit bounds, startTerm,
     * courseLoad, maxPlans): tests invalid boundaries (below min and above
     * max) and valid boundary values (1, 12, 0, 18, 5).
     */
    @Test
    public void testNumericAndEnumBoundaryPartitions() {
        // Below and above semestersRemaining [1, 12]
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(baseRequest("CS_BS", null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(baseRequest("CS_BS", 0)));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(baseRequest("CS_BS", 13)));

        // Below and above minCreditsPerSemester [0, 18]
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withCreditRange(-1, 12)));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withCreditRange(19, 18)));

        // Below and above maxCreditsPerSemester [1, 18] and min > max
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withCreditRange(0, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withCreditRange(0, 19)));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withCreditRange(15, 12)));

        // Invalid courseLoad and startTerm
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withCourseLoad("")));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withCourseLoad("EXTREME")));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withStartTerm("WINTER2026")));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withStartTerm(" ")));

        // Below and above maxPlans [1, 5]
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withMaxPlans(0)));
        assertThrows(IllegalArgumentException.class,
                () -> service.generatePlan(
                        baseRequest("CS_BS", 2).withMaxPlans(6)));

        // Valid upper/lower boundaries (semesters=1 & 12, credits=[18,18],
        // maxPlans=5)
        final DegreeProgram simple = new DegreeProgram(
                "SIMPLE", "Simple", 2026, 3,
                Collections.singletonList("C1"),
                Collections.emptyList(), "C-");
        when(courseRepository.findProgramById("SIMPLE", 1))
                .thenReturn(Optional.of(simple));
        when(courseRepository.findCourseById("C1"))
                .thenReturn(Optional.of(makeCourse("C1", "COMS", 3,
                        Collections.emptyList(),
                        Collections.singletonList("FALL"),
                        "MW 10:10-11:25")));

        final PlanGenerationResult minBoundary = service.generatePlan(
                baseRequest("SIMPLE", 1)
                        .withCatalogYear(1)
                        .withCreditRange(0, 18)
                        .withMaxPlans(1));
        assertTrue(minBoundary.isDegreeCompletable());
        assertEquals(1, minBoundary.getPlans().size());

        final DegreeProgram maxTest = new DegreeProgram(
                "MAXP", "Max", 2026, 18,
                Collections.singletonList("BIG"),
                Collections.emptyList(), "C-");
        when(courseRepository.findProgramById("MAXP", null))
                .thenReturn(Optional.of(maxTest));
        when(courseRepository.findCourseById("BIG"))
                .thenReturn(Optional.of(makeCourse("BIG", "COMS", 18,
                        Collections.emptyList(),
                        Collections.singletonList("SPRING"),
                        "MW 10:10-11:25")));

        final PlanGenerationResult maxBoundary = service.generatePlan(
                new PlanGenerationRequest("MAXP", null, 12, null)
                        .withCreditRange(18, 18)
                        .withCourseLoad("heavy")
                        .withMaxPlans(5));
        assertTrue(maxBoundary.isDegreeCompletable());
        assertEquals(1, maxBoundary.getPlans().size());
        assertTrue(maxBoundary.getLimitations().stream()
                .anyMatch(s -> s.contains("out of 5 requested")));
    }

    /**
     * Tests helper validators for term and courseLoad directly.
     */
    @Test
    public void testStaticHelperValidators() {
        assertTrue(PlanGenerationService.isSupportedCourseLoad("light"));
        assertTrue(PlanGenerationService.isSupportedCourseLoad(" BALANCED "));
        assertTrue(PlanGenerationService.isSupportedCourseLoad("HEAVY"));
        assertFalse(PlanGenerationService.isSupportedCourseLoad(null));
        assertFalse(PlanGenerationService.isSupportedCourseLoad(" "));
        assertFalse(PlanGenerationService.isSupportedCourseLoad("NONE"));

        assertTrue(PlanGenerationService.isValidTerm("fall2026"));
        assertTrue(PlanGenerationService.isValidTerm("SPRING2027"));
        assertTrue(PlanGenerationService.isValidTerm("SUMMER2028"));
        assertFalse(PlanGenerationService.isValidTerm(null));
        assertFalse(PlanGenerationService.isValidTerm(" "));
        assertFalse(PlanGenerationService.isValidTerm("FALL26"));
    }

    /**
     * Tests prerequisite ordering, term offerings, summer progression, and
     * multi-semester generation across valid semesters.
     */
    @Test
    public void testPrerequisiteChainAndTermProgression() {
        final DegreeProgram prog = new DegreeProgram(
                "CHAIN", "Chain Program", 2026, 9,
                Arrays.asList("C1", "C2", "C3"),
                Collections.emptyList(), "C-");
        when(courseRepository.findProgramById("CHAIN", null))
                .thenReturn(Optional.of(prog));
        when(courseRepository.findCourseById("C1"))
                .thenReturn(Optional.of(makeCourse("C1", "COMS", 3,
                        Collections.emptyList(),
                        Collections.singletonList("SPRING"),
                        "MW 09:00-10:15")));
        when(courseRepository.findCourseById("C2"))
                .thenReturn(Optional.of(makeCourse("C2", "COMS", 3,
                        Collections.singletonList("C1"),
                        Collections.singletonList("SUMMER"),
                        "TR 09:00-10:15")));
        when(courseRepository.findCourseById("C3"))
                .thenReturn(Optional.of(makeCourse("C3", "COMS", 3,
                        Collections.singletonList("C2"),
                        Collections.singletonList("FALL"),
                        "MW 11:00-12:15")));

        final PlanGenerationResult res = service.generatePlan(
                baseRequest("CHAIN", 3)
                        .withStartTerm("SPRING2027")
                        .withIncludeSummer(true));

        assertTrue(res.isDegreeCompletable());
        assertTrue(res.getRemainingUnscheduledCourses().isEmpty());
        final List<PlanSemester> sems = res.getPlans().get(0).getSemesters();
        assertEquals(3, sems.size());
        assertEquals("SPRING2027", sems.get(0).getTerm());
        assertEquals(List.of("C1"), sems.get(0).getCourseIds());
        assertEquals("SUMMER2027", sems.get(1).getTerm());
        assertEquals(List.of("C2"), sems.get(1).getCourseIds());
        assertEquals("FALL2027", sems.get(2).getTerm());
        assertEquals(List.of("C3"), sems.get(2).getCourseIds());
    }

    /**
     * Tests time-overlap detection prevents placing overlapping courses in
     * the same semester while allowing different days and adjacent times.
     */
    @Test
    public void testTimeConflictAvoidanceAndNonOverlappingSchedules() {
        final DegreeProgram prog = new DegreeProgram(
                "TIME", "Time Program", 2026, 12,
                Arrays.asList("MORN", "OVERLAP", "ADJACENT", "DIFFDAY"),
                Collections.emptyList(), "C-");
        when(courseRepository.findProgramById("TIME", null))
                .thenReturn(Optional.of(prog));
        when(courseRepository.findCourseById("MORN"))
                .thenReturn(Optional.of(makeCourse("MORN", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "MW 9:00-10:15")));
        when(courseRepository.findCourseById("OVERLAP"))
                .thenReturn(Optional.of(makeCourse("OVERLAP", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "W 10:00-11:00")));
        when(courseRepository.findCourseById("ADJACENT"))
                .thenReturn(Optional.of(makeCourse("ADJACENT", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "MW 10:15-11:30")));
        when(courseRepository.findCourseById("DIFFDAY"))
                .thenReturn(Optional.of(makeCourse("DIFFDAY", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "TR 9:00-10:15")));

        final PlanGenerationResult res = service.generatePlan(
                baseRequest("TIME", 2).withCourseLoad("HEAVY"));

        assertTrue(res.isDegreeCompletable());
        final List<PlanSemester> sems = res.getPlans().get(0).getSemesters();
        assertEquals(2, sems.size());
        assertFalse(sems.get(0).getCourseIds().contains("MORN")
                && sems.get(0).getCourseIds().contains("OVERLAP"));
        final Set<String> allScheduled = new HashSet<>();
        for (final PlanSemester sem : sems) {
            allScheduled.addAll(sem.getCourseIds());
        }
        assertEquals(Set.of("MORN", "OVERLAP", "ADJACENT", "DIFFDAY"),
                allScheduled);
    }

    /**
     * Tests unparseable meeting-time fallback handles identical and distinct
     * non-standard time strings safely.
     */
    @Test
    public void testUnparseableMeetingTimeFallback() {
        final DegreeProgram prog = new DegreeProgram(
                "TBA", "TBA Program", 2026, 9,
                Arrays.asList("A1", "A2", "A3"),
                Collections.emptyList(), "C-");
        when(courseRepository.findProgramById("TBA", null))
                .thenReturn(Optional.of(prog));
        when(courseRepository.findCourseById("A1"))
                .thenReturn(Optional.of(makeCourse("A1", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "TBA")));
        when(courseRepository.findCourseById("A2"))
                .thenReturn(Optional.of(makeCourse("A2", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "tba")));
        when(courseRepository.findCourseById("A3"))
                .thenReturn(Optional.of(makeCourse("A3", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "ARRANGED")));

        final PlanGenerationResult res = service.generatePlan(
                baseRequest("TBA", 2).withCourseLoad("HEAVY"));
        assertTrue(res.isDegreeCompletable());
        final List<String> sem1 =
                res.getPlans().get(0).getSemesters().get(0).getCourseIds();
        assertFalse(sem1.contains("A1") && sem1.contains("A2"));
    }

    /**
     * Tests transcript filtering: failing grades, grades below minimum,
     * withdrawals, retakes, duplicate credits, and in-progress courses.
     */
    @Test
    public void testTranscriptGradeRulesRetakesAndInProgress() {
        final DegreeProgram prog = new DegreeProgram(
                "TRANS", "Transcript Check", 2026, 9,
                Arrays.asList("C1", "C2", "C3", "C4"),
                Collections.emptyList(), "B-");
        when(courseRepository.findProgramById("TRANS", null))
                .thenReturn(Optional.of(prog));
        when(courseRepository.findCourseById("C1"))
                .thenReturn(Optional.of(makeCourse("C1", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "MW 10:10-11:25")));
        when(courseRepository.findCourseById("C2"))
                .thenReturn(Optional.of(makeCourse("C2", "COMS", 3,
                        Collections.singletonList("C1"),
                        Collections.emptyList(), "TR 10:10-11:25")));
        when(courseRepository.findCourseById("C3"))
                .thenReturn(Optional.of(makeCourse("C3", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "MW 13:10-14:25")));
        when(courseRepository.findCourseById("C4"))
                .thenReturn(Optional.of(makeCourse("C4", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "TR 13:10-14:25")));

        final List<CompletedCourse> history = Arrays.asList(
                new CompletedCourse("C1", "FALL2024", "F", 3),
                new CompletedCourse("C1", "SPRING2025", "C", 3),
                new CompletedCourse("C3", "FALL2025", "A", 0),
                new CompletedCourse("C3", "SPRING2026", "A-", 3),
                new CompletedCourse("C4", "FALL2025", "W", 3),
                new CompletedCourse(null, "FALL2025", "A", 3));

        final PlanGenerationResult res = service.generatePlan(
                new PlanGenerationRequest("TRANS", history, 2, "FALL2026")
                        .withInProgressCourses(
                                Collections.singletonList("C4"))
                        .withCourseLoad("LIGHT"));

        // C1 failed ("C" < "B-"), C3 passed once (3 cr), C4 is in progress.
        final Set<String> scheduled = new HashSet<>();
        for (final PlanSemester sem : res.getPlans().get(0).getSemesters()) {
            scheduled.addAll(sem.getCourseIds());
        }
        assertTrue(scheduled.contains("C1"));
        assertTrue(scheduled.contains("C2"));
        assertFalse(scheduled.contains("C3"));
        assertFalse(scheduled.contains("C4"));
        assertTrue(res.getLimitations().stream()
                .anyMatch(s -> s.contains("In-progress courses")));
    }

    /**
     * Tests inline degreeRequirements, bridge prerequisite inclusion,
     * preferred departments, excluded courses, and unsatisfied explanations.
     */
    @Test
    public void testInlineRequirementsAndUnsatisfiedExplanations() {
        final DegreeProgram custom = new DegreeProgram(
                null, "Inline Track", 2026, 20,
                Arrays.asList("ADV", "EXCLUDED_REQ", "MISSING_REQ"),
                Arrays.asList("MATH_EL", "COMS_EL", "MISSING_EL"),
                "C-");

        when(courseRepository.findCourseById("BRIDGE"))
                .thenReturn(Optional.of(makeCourse("BRIDGE", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "MW 08:40-09:55")));
        when(courseRepository.findCourseById("ADV"))
                .thenReturn(Optional.of(makeCourse("ADV", "COMS", 3,
                        Collections.singletonList("BRIDGE"),
                        Collections.emptyList(), "TR 08:40-09:55")));
        when(courseRepository.findCourseById("MISSING_REQ"))
                .thenReturn(Optional.empty());
        when(courseRepository.findCourseById("MISSING_EL"))
                .thenReturn(Optional.empty());
        when(courseRepository.findCourseById("MATH_EL"))
                .thenReturn(Optional.of(makeCourse("MATH_EL", "MATH", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "MW 11:40-12:55")));
        when(courseRepository.findCourseById("COMS_EL"))
                .thenReturn(Optional.of(makeCourse("COMS_EL", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        "TR 11:40-12:55")));

        final PlanGenerationResult res = service.generatePlan(
                new PlanGenerationRequest("INLINE_CS",
                        Collections.emptyList(), 2, "FALL2026")
                        .withDegreeRequirements(custom)
                        .withPreferredDepartments(List.of("MATH"))
                        .withExcludedCourses(List.of("EXCLUDED_REQ"))
                        .withCreditRange(9, 15));

        assertFalse(res.isDegreeCompletable());
        assertEquals("INLINE_CS", res.getProgramId());
        assertTrue(res.getRemainingUnscheduledCourses()
                .contains("EXCLUDED_REQ"));
        assertTrue(res.getRemainingUnscheduledCourses()
                .contains("MISSING_REQ"));
        assertTrue(res.getUnsatisfiedConstraints().stream()
                .anyMatch(s -> s.contains("excluded by request")));
        assertTrue(res.getUnsatisfiedConstraints().stream()
                .anyMatch(s -> s.contains("not found in the course catalog")));
        assertTrue(res.getUnsatisfiedConstraints().stream()
                .anyMatch(s -> s.contains("credit deficit")));
        assertTrue(res.getUnsatisfiedConstraints().stream()
                .anyMatch(s -> s.contains("below target minimum")));
        assertTrue(res.getLimitations().stream()
                .anyMatch(s -> s.contains("BRIDGE")));
        assertTrue(res.getLimitations().stream()
                .anyMatch(s -> s.contains("MISSING_EL")));
    }

    /**
     * Tests circular prerequisites, insufficient semesters, course larger than
     * maxCreditsPerSemester, and already-completed degrees terminate safely
     * with accurate explanations.
     */
    @Test
    public void testUnschedulableEdgeCasesAndAlreadyCompletedDegree() {
        final DegreeProgram circularProg = new DegreeProgram(
                "CIRC", "Circular", 2026, 6,
                Arrays.asList("P1", "P2", "TOOBIG"),
                Collections.emptyList(), "C-");
        when(courseRepository.findProgramById("CIRC", null))
                .thenReturn(Optional.of(circularProg));
        when(courseRepository.findCourseById("P1"))
                .thenReturn(Optional.of(makeCourse("P1", "COMS", 3,
                        Collections.singletonList("P2"),
                        Collections.emptyList(), null)));
        when(courseRepository.findCourseById("P2"))
                .thenReturn(Optional.of(makeCourse("P2", "COMS", 3,
                        Collections.singletonList("P1"),
                        Collections.emptyList(), null)));
        when(courseRepository.findCourseById("TOOBIG"))
                .thenReturn(Optional.of(makeCourse("TOOBIG", "COMS", 5,
                        Collections.emptyList(), Collections.emptyList(),
                        null)));

        final PlanGenerationResult blocked = service.generatePlan(
                baseRequest("CIRC", 2).withCreditRange(0, 4));
        assertFalse(blocked.isDegreeCompletable());
        assertTrue(blocked.getPlans().isEmpty());
        assertEquals(List.of("P1", "P2", "TOOBIG"),
                blocked.getRemainingUnscheduledCourses());
        assertTrue(blocked.getUnsatisfiedConstraints().stream()
                .anyMatch(s -> s.contains("exceeds maxCreditsPerSemester")));

        // Already completed degree
        final DegreeProgram doneProg = new DegreeProgram(
                "DONE", "Done", 2026, 3,
                Collections.singletonList("DONE1"),
                Collections.emptyList(), "C-");
        when(courseRepository.findProgramById("DONE", null))
                .thenReturn(Optional.of(doneProg));
        when(courseRepository.findCourseById("DONE1"))
                .thenReturn(Optional.of(makeCourse("DONE1", "COMS", 3,
                        Collections.emptyList(), Collections.emptyList(),
                        null)));

        final PlanGenerationResult done = service.generatePlan(
                new PlanGenerationRequest("DONE",
                        Collections.singletonList(new CompletedCourse(
                                "DONE1", "FALL2025", "A", 3)),
                        2, "FALL2026"));
        assertTrue(done.isDegreeCompletable());
        assertTrue(done.getPlans().isEmpty());
        assertTrue(done.getLimitations().stream()
                .anyMatch(s -> s.contains("already satisfied")));
    }

    /**
     * Tests missing or excluded prerequisite on a required course blocks that
     * required course cleanly with explanation.
     */
    @Test
    public void testMissingOrExcludedPrerequisiteBlocksRequiredCourse() {
        final DegreeProgram prog = new DegreeProgram(
                "BLK", "Blocked", 2026, 6,
                Arrays.asList("REQ1", "REQ2"),
                Collections.emptyList(), "C-");
        when(courseRepository.findProgramById("BLK", null))
                .thenReturn(Optional.of(prog));
        when(courseRepository.findCourseById("REQ1"))
                .thenReturn(Optional.of(makeCourse("REQ1", "COMS", 3,
                        Collections.singletonList("GHOST_PRE"),
                        Collections.emptyList(), null)));
        when(courseRepository.findCourseById("GHOST_PRE"))
                .thenReturn(Optional.empty());
        when(courseRepository.findCourseById("REQ2"))
                .thenReturn(Optional.of(makeCourse("REQ2", "COMS", 3,
                        Collections.singletonList("EXCL_PRE"),
                        Collections.emptyList(), null)));

        final PlanGenerationResult res = service.generatePlan(
                baseRequest("BLK", 2)
                        .withExcludedCourses(List.of("EXCL_PRE")));
        assertFalse(res.isDegreeCompletable());
        assertEquals(List.of("REQ1", "REQ2"),
                res.getRemainingUnscheduledCourses());
        assertTrue(res.getUnsatisfiedConstraints().stream()
                .anyMatch(s -> s.contains("GHOST_PRE")));
        assertTrue(res.getUnsatisfiedConstraints().stream()
                .anyMatch(s -> s.contains("EXCL_PRE")));
    }
}
