package com.dina.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A named group of elective courses that can count toward a degree.
 */
public final class ElectiveCategory {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] Op 6 response model
    // This class was written with AI assistance.
    // -------------------------------------------------------------------------

    /** Category name (e.g., ELECTIVES). */
    private final String name;

    /** Courses that belong to this category. */
    private final List<RequirementCourse> courses;

    /**
     * Constructs an ElectiveCategory.
     *
     * @param name category name
     * @param courses courses in the category
     */
    public ElectiveCategory(
            final String name,
            final List<RequirementCourse> courses
    ) {
        this.name = name;
        this.courses = courses == null
                ? new ArrayList<>() : new ArrayList<>(courses);
    }

    /**
     * Gets the category name.
     *
     * @return category name
     */
    public String getName() {
        return name;
    }

    /**
     * Gets the courses in this category.
     *
     * @return unmodifiable list of courses
     */
    public List<RequirementCourse> getCourses() {
        return Collections.unmodifiableList(courses);
    }
}
