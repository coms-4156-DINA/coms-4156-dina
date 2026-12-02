package com.dina.service;

import com.dina.model.Course;
import com.dina.model.DegreeProgram;
import com.dina.model.DegreeRequirements;
import com.dina.model.ElectiveCategory;
import com.dina.model.RequirementCourse;
import com.dina.repository.CourseRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Service providing degree requirements retrieval.
*/
@Service
public final class DegreeProgramService {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] Requirements expansion (Op 6)
    // The constant and all methods except the constructor were written
    // with AI assistance.
    // -------------------------------------------------------------------------

    /** Name of the single elective category derived from a program. */
    public static final String DEFAULT_ELECTIVE_CATEGORY = "ELECTIVES";

    /** Repository for accessing degree programs. */
    private final CourseRepository courseRepository;

    /**
     * Constructs DegreeProgramService with repository.
     *
     * @param courseRepository course data repository
     */
    public DegreeProgramService(final CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    /**
     * Retrieves degree requirements for a given program ID and catalog year.
     * The applicable version is the exact catalog year if present,
     * otherwise the newest version not later than the requested year,
     * or the newest version when no year is given.
     *
     * @param programId degree program identifier
     * @param catalogYear optional catalog year
     * @return optional containing structured requirements if found
     */
    public Optional<DegreeRequirements> getProgramRequirements(
            final String programId,
            final Integer catalogYear
    ) {
        return courseRepository.findProgramById(programId, catalogYear)
                .map(this::buildRequirements);
    }

    /**
     * Expands a program's course IDs into catalog-backed requirements.
     *
     * @param program degree program version
     * @return structured degree requirements
     */
    private DegreeRequirements buildRequirements(
            final DegreeProgram program
    ) {
        final List<String> unresolved = new ArrayList<>();
        final List<RequirementCourse> required =
                resolveCourses(program.getRequiredCourseIds(), unresolved);
        final List<RequirementCourse> electives =
                resolveCourses(program.getElectiveCourseIds(), unresolved);
        final List<ElectiveCategory> categories = Collections.singletonList(
                new ElectiveCategory(DEFAULT_ELECTIVE_CATEGORY, electives));
        return new DegreeRequirements(
                program, required, categories, unresolved);
    }

    /**
     * Looks up each course ID in the catalog, collecting missing IDs.
     *
     * @param courseIds course IDs to resolve
     * @param unresolved accumulator for IDs not found in the catalog
     * @return resolved courses in input order
     */
    private List<RequirementCourse> resolveCourses(
            final List<String> courseIds,
            final List<String> unresolved
    ) {
        final List<RequirementCourse> resolved = new ArrayList<>();
        for (final String courseId : courseIds) {
            final Optional<Course> course =
                    courseRepository.findCourseById(courseId);
            if (course.isPresent()) {
                resolved.add(new RequirementCourse(course.get()));
            } else if (!unresolved.contains(courseId)) {
                unresolved.add(courseId);
            }
        }
        return resolved;
    }
}
