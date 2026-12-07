package com.dina.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dina.model.Course;
import com.dina.model.DegreeProgram;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for AcademicDataStore repository.
 */
public final class AcademicDataStoreTest {

    /** Repository instance under test. */
    private AcademicDataStore dataStore;

    /**
     * Initializes fresh AcademicDataStore before each test.
     */
    @BeforeEach
    public void setUp() {
        dataStore = new AcademicDataStore();
    }

    /**
     * Tests default catalog has seeded courses.
     */
    @Test
    public void testFindAllCourses() {
        final List<Course> all = dataStore.findAllCourses();
        assertNotNull(all);
        assertTrue(all.size() >= 10);
    }

    /**
     * Tests findCourseById for existing and missing course.
     */
    @Test
    public void testFindCourseById() {
        final Optional<Course> found =
                dataStore.findCourseById("COMSW4156");
        assertTrue(found.isPresent());
        assertEquals("COMS", found.get().getDepartment());

        final Optional<Course> missing =
                dataStore.findCourseById("NON_EXISTENT");
        assertFalse(missing.isPresent());
    }

    /**
     * Tests searchCourses with various filters.
     */
    @Test
    public void testSearchCourses() {
        // Filter by department
        final List<Course> comsCourses = dataStore.searchCourses(
                "COMS", null, null, null, null);
        assertFalse(comsCourses.isEmpty());
        for (final Course c : comsCourses) {
            assertEquals("COMS", c.getDepartment());
        }

        // Filter by level
        final List<Course> level4000 = dataStore.searchCourses(
                null, 4000, null, null, null);
        assertFalse(level4000.isEmpty());
        for (final Course c : level4000) {
            assertEquals(4, c.getCourseNumber() / 1000);
        }

        // Filter by keyword
        final List<Course> software = dataStore.searchCourses(
                null, null, null, null, "software");
        assertFalse(software.isEmpty());
        assertEquals("COMSW4156", software.get(0).getCourseId());
    }

    /**
     * Tests findProgramById retrieves seeded programs.
     */
    @Test
    public void testFindProgramById() {
        final Optional<DegreeProgram> csBs =
                dataStore.findProgramById("CS_BS", 2026);
        assertTrue(csBs.isPresent());
        assertEquals(120, csBs.get().getTotalCreditsRequired());

        final Optional<DegreeProgram> csMs =
                dataStore.findProgramById("CS_MS", null);
        assertTrue(csMs.isPresent());
        assertEquals(30, csMs.get().getTotalCreditsRequired());

        final Optional<DegreeProgram> missing =
                dataStore.findProgramById("CIVIL_ENG", null);
        assertFalse(missing.isPresent());
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] Op 6 catalog-year selection tests
    // The tests below were written with AI assistance.
    // -------------------------------------------------------------------------

    /**
     * Tests catalog-year version selection for a program with several
     * seeded versions.
     */
    @Test
    public void testFindProgramByIdCatalogYearSelection() {
        // Exact match on an older version.
        assertEquals(2025, dataStore.findProgramById("CS_BS", 2025)
                .get().getCatalogYear());
        assertEquals(124, dataStore.findProgramById("CS_BS", 2025)
                .get().getTotalCreditsRequired());

        // No year: newest version.
        assertEquals(2026, dataStore.findProgramById("CS_BS", null)
                .get().getCatalogYear());

        // Later year than any version: newest version not after it.
        assertEquals(2026, dataStore.findProgramById("CS_BS", 2030)
                .get().getCatalogYear());

        // Earlier than every version: nothing applies.
        assertFalse(dataStore.findProgramById("CS_BS", 2020).isPresent());

        // Case-insensitive program ID.
        assertEquals(2025, dataStore.findProgramById("cs_bs", 2025)
                .get().getCatalogYear());

        // Null program ID.
        assertFalse(dataStore.findProgramById(null, 2026).isPresent());
    }

    /**
     * Tests a saved program version becomes the newest applicable one.
     */
    @Test
    public void testSaveProgramNewVersion() {
        dataStore.saveProgram(new DegreeProgram(
                "CS_BS", "BS CS", 2028, 118,
                null, null, "C-"));

        assertEquals(2028, dataStore.findProgramById("CS_BS", null)
                .get().getCatalogYear());
        assertEquals(2026, dataStore.findProgramById("CS_BS", 2027)
                .get().getCatalogYear());
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] Catalog-year version boundary tests
    // The test below was written with AI assistance.
    // -------------------------------------------------------------------------

    /**
     * Tests below/at/above boundaries around the earliest (2025) and
     * newest (2026) seeded CS_BS catalog versions.
     */
    @Test
    public void testFindProgramByIdCatalogYearBoundaries() {
        // Lowest valid year: earlier than every version.
        assertFalse(dataStore.findProgramById("CS_BS", 1).isPresent());

        // Earliest version: below (2024), at (2025).
        assertFalse(dataStore.findProgramById("CS_BS", 2024).isPresent());
        assertEquals(2025, dataStore.findProgramById("CS_BS", 2025)
                .get().getCatalogYear());

        // Newest version: at (2026), above (2027).
        assertEquals(2026, dataStore.findProgramById("CS_BS", 2026)
                .get().getCatalogYear());
        assertEquals(2026, dataStore.findProgramById("CS_BS", 2027)
                .get().getCatalogYear());
    }
}
