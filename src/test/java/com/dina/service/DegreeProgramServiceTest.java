package com.dina.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.dina.model.Course;
import com.dina.model.DegreeProgram;
import com.dina.model.DegreeRequirements;
import com.dina.model.ElectiveCategory;
import com.dina.model.RequirementCourse;
import com.dina.repository.CourseRepository;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for DegreeProgramService building degree requirements.
 */
@ExtendWith(MockitoExtension.class)
public final class DegreeProgramServiceTest {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] Op 6 service tests
    // This test class was written with AI assistance.
    // -------------------------------------------------------------------------

    /** Mock repository test double. */
    @Mock
    private CourseRepository courseRepository;

    /** DegreeProgramService under test. */
    private DegreeProgramService service;

    /**
     * Test setup.
     */
    @BeforeEach
    public void setUp() {
        service = new DegreeProgramService(courseRepository);
    }

    /**
     * Builds a catalog course for stubbing.
     *
     * @param id course ID
     * @param credits course credits
     * @param prereqs prerequisite IDs
     * @return course
     */
    private static Course course(
            final String id,
            final int credits,
            final String... prereqs
    ) {
        return new Course(id, "COMS", 1000, "Title " + id, credits,
                Arrays.asList(prereqs))
                .withSemestersOffered(Arrays.asList("FALL", "SPRING"))
                .withMinPassingGrade("C-");
    }

    /**
     * Tests unknown program returns empty.
     */
    @Test
    public void testUnknownProgramReturnsEmpty() {
        when(courseRepository.findProgramById("UNKNOWN", null))
                .thenReturn(Optional.empty());

        assertFalse(service.getProgramRequirements("UNKNOWN", null)
                .isPresent());
    }

    /**
     * Tests required and elective courses are expanded with catalog
     * details and required credits are summed.
     */
    @Test
    public void testRequirementsAreExpanded() {
        final DegreeProgram prog = new DegreeProgram(
                "CS_BS", "BS CS", 2026, 120,
                Arrays.asList("A1", "B2"),
                Collections.singletonList("E1"), "C-");
        when(courseRepository.findProgramById("CS_BS", 2026))
                .thenReturn(Optional.of(prog));
        when(courseRepository.findCourseById("A1"))
                .thenReturn(Optional.of(course("A1", 3)));
        when(courseRepository.findCourseById("B2"))
                .thenReturn(Optional.of(course("B2", 4, "A1")));
        when(courseRepository.findCourseById("E1"))
                .thenReturn(Optional.of(course("E1", 3, "B2")));

        final Optional<DegreeRequirements> opt =
                service.getProgramRequirements("CS_BS", 2026);
        assertTrue(opt.isPresent());
        final DegreeRequirements req = opt.get();

        assertEquals("CS_BS", req.getProgramId());
        assertEquals("BS CS", req.getProgramName());
        assertEquals(2026, req.getCatalogYear());
        assertEquals(120, req.getTotalCreditsRequired());
        assertEquals("C-", req.getMinPassingGrade());
        assertEquals(7, req.getRequiredCoursesCredits());
        assertTrue(req.getUnresolvedCourseIds().isEmpty());

        assertEquals(2, req.getRequiredCourses().size());
        final RequirementCourse b2 = req.getRequiredCourses().get(1);
        assertEquals("B2", b2.getCourseId());
        assertEquals("Title B2", b2.getTitle());
        assertEquals(4, b2.getCredits());
        assertEquals(Collections.singletonList("A1"),
                b2.getPrerequisites());
        assertEquals(Arrays.asList("FALL", "SPRING"),
                b2.getSemestersOffered());
        assertEquals("C-", b2.getMinPassingGrade());

        assertEquals(1, req.getElectiveCategories().size());
        final ElectiveCategory cat = req.getElectiveCategories().get(0);
        assertEquals(DegreeProgramService.DEFAULT_ELECTIVE_CATEGORY,
                cat.getName());
        assertEquals(1, cat.getCourses().size());
        assertEquals("E1", cat.getCourses().get(0).getCourseId());
    }

    /**
     * Tests course IDs missing from the catalog are reported once and
     * excluded from credit totals.
     */
    @Test
    public void testUnresolvedCourseIds() {
        final DegreeProgram prog = new DegreeProgram(
                "CS_BS", "BS CS", 2026, 120,
                Arrays.asList("A1", "GHOST"),
                Collections.singletonList("GHOST"), "C-");
        when(courseRepository.findProgramById("CS_BS", null))
                .thenReturn(Optional.of(prog));
        when(courseRepository.findCourseById("A1"))
                .thenReturn(Optional.of(course("A1", 3)));
        when(courseRepository.findCourseById("GHOST"))
                .thenReturn(Optional.empty());

        final DegreeRequirements req =
                service.getProgramRequirements("CS_BS", null).get();

        assertEquals(1, req.getRequiredCourses().size());
        assertEquals(3, req.getRequiredCoursesCredits());
        assertTrue(req.getElectiveCategories().get(0)
                .getCourses().isEmpty());
        assertEquals(Collections.singletonList("GHOST"),
                req.getUnresolvedCourseIds());
    }

    /**
     * Tests a program with no courses yields empty lists.
     */
    @Test
    public void testEmptyProgram() {
        final DegreeProgram prog = new DegreeProgram(
                "EMPTY", "Empty", 2026, 0, null, null, "D");
        when(courseRepository.findProgramById("EMPTY", null))
                .thenReturn(Optional.of(prog));

        final DegreeRequirements req =
                service.getProgramRequirements("EMPTY", null).get();

        assertTrue(req.getRequiredCourses().isEmpty());
        assertEquals(0, req.getRequiredCoursesCredits());
        assertEquals(1, req.getElectiveCategories().size());
        assertTrue(req.getElectiveCategories().get(0)
                .getCourses().isEmpty());
    }

    /**
     * Tests DegreeRequirements and ElectiveCategory tolerate null lists.
     */
    @Test
    public void testModelNullLists() {
        final DegreeProgram prog = new DegreeProgram(
                "X", "X", 2026, 1, null, null, "D");
        final DegreeRequirements req =
                new DegreeRequirements(prog, null, null, null);
        assertTrue(req.getRequiredCourses().isEmpty());
        assertTrue(req.getElectiveCategories().isEmpty());
        assertTrue(req.getUnresolvedCourseIds().isEmpty());

        final ElectiveCategory cat = new ElectiveCategory("N", null);
        assertTrue(cat.getCourses().isEmpty());
    }
}
