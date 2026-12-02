package com.dina.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Structured representation of a degree program's requirements for a
 * specific catalog year, returned by Operation 6. Course IDs are
 * expanded with catalog details so clients can plan, audit, or validate
 * without further lookups.
 */
public final class DegreeRequirements {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] Op 6 response model
    // This class was written with AI assistance.
    // -------------------------------------------------------------------------

    /** Identifier for the degree program (e.g., CS_BS). */
    private final String programId;

    /** Full title of the degree program. */
    private final String programName;

    /** Catalog year of the version that was applied. */
    private final int catalogYear;

    /** Total credits required to complete the degree. */
    private final int totalCreditsRequired;

    /** Minimum passing grade accepted for degree credit. */
    private final String minPassingGrade;

    /** Mandatory core courses with catalog details. */
    private final List<RequirementCourse> requiredCourses;

    /** Sum of credits across all resolved required courses. */
    private final int requiredCoursesCredits;

    /** Elective categories with their eligible courses. */
    private final List<ElectiveCategory> electiveCategories;

    /** Program course IDs that were not found in the catalog. */
    private final List<String> unresolvedCourseIds;

    /**
     * Constructs DegreeRequirements from a program and resolved courses.
     *
     * @param program degree program version being described
     * @param requiredCourses resolved required courses
     * @param electiveCategories elective categories
     * @param unresolvedCourseIds course IDs missing from the catalog
     */
    public DegreeRequirements(
            final DegreeProgram program,
            final List<RequirementCourse> requiredCourses,
            final List<ElectiveCategory> electiveCategories,
            final List<String> unresolvedCourseIds
    ) {
        this.programId = program.getProgramId();
        this.programName = program.getProgramName();
        this.catalogYear = program.getCatalogYear();
        this.totalCreditsRequired = program.getTotalCreditsRequired();
        this.minPassingGrade = program.getMinPassingGrade();
        this.requiredCourses = requiredCourses == null
                ? new ArrayList<>() : new ArrayList<>(requiredCourses);
        this.electiveCategories = electiveCategories == null
                ? new ArrayList<>() : new ArrayList<>(electiveCategories);
        this.unresolvedCourseIds = unresolvedCourseIds == null
                ? new ArrayList<>() : new ArrayList<>(unresolvedCourseIds);
        int sum = 0;
        for (final RequirementCourse course : this.requiredCourses) {
            sum += course.getCredits();
        }
        this.requiredCoursesCredits = sum;
    }

    /**
     * Gets the program ID.
     *
     * @return program ID
     */
    public String getProgramId() {
        return programId;
    }

    /**
     * Gets the program name.
     *
     * @return program name
     */
    public String getProgramName() {
        return programName;
    }

    /**
     * Gets the applied catalog year.
     *
     * @return catalog year
     */
    public int getCatalogYear() {
        return catalogYear;
    }

    /**
     * Gets the total credits required for the degree.
     *
     * @return total credits required
     */
    public int getTotalCreditsRequired() {
        return totalCreditsRequired;
    }

    /**
     * Gets the program-wide minimum passing grade.
     *
     * @return minimum passing grade
     */
    public String getMinPassingGrade() {
        return minPassingGrade;
    }

    /**
     * Gets the required courses.
     *
     * @return unmodifiable list of required courses
     */
    public List<RequirementCourse> getRequiredCourses() {
        return Collections.unmodifiableList(requiredCourses);
    }

    /**
     * Gets the total credits of the resolved required courses.
     *
     * @return required course credits
     */
    public int getRequiredCoursesCredits() {
        return requiredCoursesCredits;
    }

    /**
     * Gets the elective categories.
     *
     * @return unmodifiable list of elective categories
     */
    public List<ElectiveCategory> getElectiveCategories() {
        return Collections.unmodifiableList(electiveCategories);
    }

    /**
     * Gets program course IDs not found in the catalog.
     *
     * @return unmodifiable list of unresolved course IDs
     */
    public List<String> getUnresolvedCourseIds() {
        return Collections.unmodifiableList(unresolvedCourseIds);
    }
}
