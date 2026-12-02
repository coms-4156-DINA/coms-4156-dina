package com.dina.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Catalog details for a course that appears in a degree requirement,
 * including the prerequisite-related restrictions clients need for
 * planning (prerequisites, offered semesters, minimum passing grade).
 */
public final class RequirementCourse {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] Op 6 response model
    // This class was written with AI assistance.
    // -------------------------------------------------------------------------

    /** Unique course identifier (e.g., COMSW4156). */
    private final String courseId;

    /** Course title. */
    private final String title;

    /** Number of credits the course is worth. */
    private final int credits;

    /** Course IDs that must be completed before taking this course. */
    private final List<String> prerequisites;

    /** Semesters in which the course is offered (e.g., FALL). */
    private final List<String> semestersOffered;

    /** Minimum grade required to pass the course. */
    private final String minPassingGrade;

    /**
     * Constructs a RequirementCourse from a catalog course.
     *
     * @param course catalog course to copy details from
     */
    public RequirementCourse(final Course course) {
        this.courseId = course.getCourseId();
        this.title = course.getTitle();
        this.credits = course.getCredits();
        this.prerequisites = new ArrayList<>(course.getPrerequisites());
        this.semestersOffered =
                new ArrayList<>(course.getSemestersOffered());
        this.minPassingGrade = course.getMinPassingGrade();
    }

    /**
     * Gets the course ID.
     *
     * @return course ID
     */
    public String getCourseId() {
        return courseId;
    }

    /**
     * Gets the course title.
     *
     * @return course title
     */
    public String getTitle() {
        return title;
    }

    /**
     * Gets the course credits.
     *
     * @return credits
     */
    public int getCredits() {
        return credits;
    }

    /**
     * Gets the prerequisite course IDs.
     *
     * @return unmodifiable list of prerequisite course IDs
     */
    public List<String> getPrerequisites() {
        return Collections.unmodifiableList(prerequisites);
    }

    /**
     * Gets the semesters the course is offered.
     *
     * @return unmodifiable list of semesters
     */
    public List<String> getSemestersOffered() {
        return Collections.unmodifiableList(semestersOffered);
    }

    /**
     * Gets the minimum passing grade.
     *
     * @return minimum passing grade
     */
    public String getMinPassingGrade() {
        return minPassingGrade;
    }
}
