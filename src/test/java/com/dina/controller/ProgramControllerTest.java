package com.dina.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dina.model.Course;
import com.dina.model.DegreeProgram;
import com.dina.model.DegreeRequirements;
import com.dina.model.ElectiveCategory;
import com.dina.model.RequirementCourse;
import com.dina.service.DegreeProgramService;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * WebMvc unit tests for ProgramController retrieving degree requirements.
*/
@WebMvcTest(ProgramController.class)
public final class ProgramControllerTest {

    /** MockMvc test harness. */
    @Autowired
    private MockMvc mockMvc;

    /** Mocked DegreeProgramService. */
    @MockBean
    private DegreeProgramService degreeProgramService;

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] Op 6 controller tests
    // The sample fixture, the extended assertions in
    // testGetProgramRequirementsFound, and the catalog-year and 400 tests
    // below were written with AI assistance.
    // -------------------------------------------------------------------------

    /**
     * Builds sample requirements for a given catalog year.
     *
     * @param year catalog year
     * @return degree requirements
     */
    private static DegreeRequirements sample(final int year) {
        final DegreeProgram prog = new DegreeProgram(
                "CS_BS", "BS CS", year, 120,
                Collections.singletonList("COMSW3134"),
                Collections.singletonList("COMSW4701"), "C-");
        final RequirementCourse req = new RequirementCourse(new Course(
                "COMSW3134", "COMS", 3134, "Data Structures", 3,
                Collections.singletonList("COMSW1004"))
                .withSemestersOffered(Arrays.asList("FALL", "SPRING"))
                .withMinPassingGrade("C-"));
        final RequirementCourse elective = new RequirementCourse(new Course(
                "COMSW4701", "COMS", 4701, "AI", 3,
                Collections.singletonList("COMSW3134")));
        return new DegreeRequirements(prog,
                Collections.singletonList(req),
                Collections.singletonList(new ElectiveCategory(
                        "ELECTIVES", Collections.singletonList(elective))),
                Collections.emptyList());
    }

    /**
     * Tests GET /programs/{programId}/requirements when program is found.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testGetProgramRequirementsFound() throws Exception {
        when(degreeProgramService.getProgramRequirements("CS_BS", null))
                .thenReturn(Optional.of(sample(2026)));

        mockMvc.perform(get("/programs/CS_BS/requirements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.programId").value("CS_BS"))
                .andExpect(jsonPath("$.catalogYear").value(2026))
                .andExpect(jsonPath("$.totalCreditsRequired").value(120))
                .andExpect(jsonPath("$.minPassingGrade").value("C-"))
                .andExpect(jsonPath("$.requiredCoursesCredits").value(3))
                .andExpect(jsonPath("$.requiredCourses[0].courseId")
                        .value("COMSW3134"))
                .andExpect(jsonPath("$.requiredCourses[0].credits")
                        .value(3))
                .andExpect(jsonPath("$.requiredCourses[0].prerequisites[0]")
                        .value("COMSW1004"))
                .andExpect(jsonPath(
                        "$.requiredCourses[0].semestersOffered[0]")
                        .value("FALL"))
                .andExpect(jsonPath("$.electiveCategories[0].name")
                        .value("ELECTIVES"))
                .andExpect(jsonPath(
                        "$.electiveCategories[0].courses[0].courseId")
                        .value("COMSW4701"))
                .andExpect(jsonPath("$.unresolvedCourseIds").isEmpty());
    }

    /**
     * Tests catalogYear query parameter is passed to the service.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testGetProgramRequirementsWithCatalogYear()
            throws Exception {
        when(degreeProgramService.getProgramRequirements("CS_BS", 2025))
                .thenReturn(Optional.of(sample(2025)));

        mockMvc.perform(get("/programs/CS_BS/requirements")
                        .param("catalogYear", "2025"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.catalogYear").value(2025));
    }

    /**
     * Tests GET /programs/{programId}/requirements when program not found.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testGetProgramRequirementsNotFound() throws Exception {
        when(degreeProgramService.getProgramRequirements("UNKNOWN", null))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/programs/UNKNOWN/requirements"))
                .andExpect(status().isNotFound());
    }

    /**
     * Tests non-positive catalog years are rejected with 400.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testGetProgramRequirementsInvalidYear() throws Exception {
        mockMvc.perform(get("/programs/CS_BS/requirements")
                        .param("catalogYear", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/programs/CS_BS/requirements")
                        .param("catalogYear", "-2026"))
                .andExpect(status().isBadRequest());
        verify(degreeProgramService, never())
                .getProgramRequirements(any(), any());
    }

    /**
     * Tests non-numeric catalog year is rejected with 400.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testGetProgramRequirementsNonNumericYear()
            throws Exception {
        mockMvc.perform(get("/programs/CS_BS/requirements")
                        .param("catalogYear", "abc"))
                .andExpect(status().isBadRequest());
    }

    /**
     * Tests blank program ID is rejected with 400.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testGetProgramRequirementsBlankId() throws Exception {
        mockMvc.perform(get("/programs/{id}/requirements", " "))
                .andExpect(status().isBadRequest());
        verify(degreeProgramService, never())
                .getProgramRequirements(any(), any());
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] catalogYear lower-boundary test
    // The test below was written with AI assistance.
    // -------------------------------------------------------------------------

    /**
     * Tests the smallest valid catalog year (1) passes validation and
     * reaches the service, unlike 0 which is rejected with 400.
     *
     * @throws Exception if request fails
     */
    @Test
    public void testGetProgramRequirementsMinimumValidYear()
            throws Exception {
        when(degreeProgramService.getProgramRequirements("CS_BS", 1))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/programs/CS_BS/requirements")
                        .param("catalogYear", "1"))
                .andExpect(status().isNotFound());
        verify(degreeProgramService).getProgramRequirements("CS_BS", 1);
    }
}
