package com.dina.repository;

import com.dina.model.Course;
import com.dina.model.DegreeProgram;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * PostgreSQL-backed implementation of {@link CourseRepository}.
 * Active whenever {@code spring.datasource.url} is non-blank, matching
 * {@link com.dina.config.PostgresPersistenceConfig}.
 */
@Repository
@Primary
@ConditionalOnExpression("!'${spring.datasource.url:}'.trim().isEmpty()")
public final class PostgresCourseRepository implements CourseRepository {

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] PostgreSQL CourseRepository impl
    // -------------------------------------------------------------------------

    /** SQL fetching all courses for a university ordered by ID. */
    private static final String SQL_FIND_ALL_COURSES =
            "SELECT course_id, department, course_number, title, credits, "
            + "min_passing_grade, description, meeting_times "
            + "FROM course WHERE university_id = ? ORDER BY course_id";

    /** SQL fetching a single course by normalized course ID. */
    private static final String SQL_FIND_COURSE_BY_ID =
            "SELECT course_id, department, course_number, title, credits, "
            + "min_passing_grade, description, meeting_times "
            + "FROM course WHERE university_id = ? AND UPPER(course_id) = ?";

    /** SQL filtering courses on indexed scalar columns. */
    private static final String SQL_SEARCH_COURSES =
            "SELECT course_id, department, course_number, title, credits, "
            + "min_passing_grade, description, meeting_times "
            + "FROM course WHERE university_id = ? "
            + "AND (?::text IS NULL OR UPPER(department) = ?) "
            + "AND (?::integer IS NULL "
            + "OR (course_number / 1000) = (?::integer / 1000)) "
            + "AND (?::integer IS NULL OR credits = ?::integer) "
            + "ORDER BY course_id";

    /** SQL loading all prerequisite edges for a university. */
    private static final String SQL_FIND_ALL_PREREQS =
            "SELECT course_id, prerequisite_course_id "
            + "FROM course_prerequisite WHERE university_id = ? "
            + "ORDER BY course_id, prerequisite_course_id";

    /** SQL loading prerequisite edges for one course. */
    private static final String SQL_FIND_COURSE_PREREQS =
            "SELECT prerequisite_course_id FROM course_prerequisite "
            + "WHERE university_id = ? AND UPPER(course_id) = ? "
            + "ORDER BY prerequisite_course_id";

    /** SQL loading all offering patterns for a university. */
    private static final String SQL_FIND_ALL_OFFERINGS =
            "SELECT course_id, semester FROM course_offering_pattern "
            + "WHERE university_id = ? ORDER BY course_id, semester";

    /** SQL loading offering patterns for one course. */
    private static final String SQL_FIND_COURSE_OFFERINGS =
            "SELECT semester FROM course_offering_pattern "
            + "WHERE university_id = ? AND UPPER(course_id) = ? "
            + "ORDER BY semester";

    /** SQL resolving exact or newest applicable degree program version. */
    private static final String SQL_FIND_PROGRAM =
            "SELECT program_id, catalog_year, name, "
            + "total_credits_required, min_passing_grade "
            + "FROM degree_program WHERE university_id = ? "
            + "AND UPPER(program_id) = ? "
            + "AND (?::integer IS NULL OR catalog_year <= ?::integer) "
            + "ORDER BY catalog_year DESC LIMIT 1";

    /** SQL loading degree program course requirements by kind. */
    private static final String SQL_FIND_PROGRAM_REQS =
            "SELECT course_id, requirement_kind FROM degree_requirement "
            + "WHERE university_id = ? AND UPPER(program_id) = ? "
            + "AND catalog_year = ? ORDER BY course_id";

    /** SQL ensuring default university row exists before upserts. */
    private static final String SQL_ENSURE_UNIVERSITY =
            "INSERT INTO university (university_id, name, location) "
            + "VALUES (?, 'Columbia University', NULL) "
            + "ON CONFLICT (university_id) DO NOTHING";

    /** SQL upserting a course record. */
    private static final String SQL_UPSERT_COURSE =
            "INSERT INTO course (university_id, course_id, department, "
            + "course_number, title, credits, min_passing_grade, "
            + "description, meeting_times) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) "
            + "ON CONFLICT (university_id, course_id) DO UPDATE SET "
            + "department = EXCLUDED.department, "
            + "course_number = EXCLUDED.course_number, "
            + "title = EXCLUDED.title, credits = EXCLUDED.credits, "
            + "min_passing_grade = EXCLUDED.min_passing_grade, "
            + "description = EXCLUDED.description, "
            + "meeting_times = EXCLUDED.meeting_times";

    /** SQL deleting existing course prerequisites before re-insert. */
    private static final String SQL_DELETE_PREREQS =
            "DELETE FROM course_prerequisite "
            + "WHERE university_id = ? AND course_id = ?";

    /** SQL inserting a course prerequisite edge. */
    private static final String SQL_INSERT_PREREQ =
            "INSERT INTO course_prerequisite "
            + "(university_id, course_id, prerequisite_course_id) "
            + "VALUES (?, ?, ?) ON CONFLICT DO NOTHING";

    /** SQL deleting existing offering patterns before re-insert. */
    private static final String SQL_DELETE_OFFERINGS =
            "DELETE FROM course_offering_pattern "
            + "WHERE university_id = ? AND course_id = ?";

    /** SQL inserting an offering pattern row. */
    private static final String SQL_INSERT_OFFERING =
            "INSERT INTO course_offering_pattern "
            + "(university_id, course_id, semester) "
            + "VALUES (?, ?, ?) ON CONFLICT DO NOTHING";

    /** SQL upserting a degree program version. */
    private static final String SQL_UPSERT_PROGRAM =
            "INSERT INTO degree_program (university_id, program_id, "
            + "catalog_year, name, total_credits_required, min_passing_grade) "
            + "VALUES (?, ?, ?, ?, ?, ?) "
            + "ON CONFLICT (university_id, program_id, catalog_year) "
            + "DO UPDATE SET name = EXCLUDED.name, "
            + "total_credits_required = EXCLUDED.total_credits_required, "
            + "min_passing_grade = EXCLUDED.min_passing_grade";

    /** SQL deleting degree requirement rows for a program version. */
    private static final String SQL_DELETE_PROGRAM_REQS =
            "DELETE FROM degree_requirement WHERE university_id = ? "
            + "AND program_id = ? AND catalog_year = ?";

    /** SQL inserting a degree requirement mapping row. */
    private static final String SQL_INSERT_PROGRAM_REQ =
            "INSERT INTO degree_requirement (university_id, program_id, "
            + "catalog_year, course_id, requirement_kind) "
            + "VALUES (?, ?, ?, ?, ?) "
            + "ON CONFLICT (university_id, program_id, catalog_year, "
            + "course_id) DO UPDATE SET "
            + "requirement_kind = EXCLUDED.requirement_kind";

    /** JDBC template executing parameterized SQL queries. */
    private final JdbcTemplate jdbcTemplate;

    /** Transaction template for atomic catalog writes. */
    private final TransactionTemplate transactionTemplate;

    /** Tenant university ID scoped in relational queries. */
    private final String universityId;

    /**
     * Constructs PostgresCourseRepository with JDBC and transaction beans.
     *
     * @param jdbcTemplate JDBC template connected to PostgreSQL
     * @param transactionTemplate programmatic transaction template
     * @param universityId university identifier (default: columbia)
     */
    @SuppressFBWarnings(
            value = "EI_EXPOSE_REP2",
            justification = "Spring-managed singleton beans"
    )
    public PostgresCourseRepository(
            final JdbcTemplate jdbcTemplate,
            final TransactionTemplate transactionTemplate,
            @Value("${dina.university-id:columbia}") final String universityId
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
        this.universityId = (universityId == null || universityId.isBlank())
                ? "columbia" : universityId.trim();
    }

    @Override
    public List<Course> findAllCourses() {
        final Map<String, List<String>> prereqs = loadAllPrereqs();
        final Map<String, List<String>> offerings = loadAllOfferings();
        return jdbcTemplate.query(
                SQL_FIND_ALL_COURSES,
                ps -> ps.setString(1, universityId),
                (rs, rowNum) -> mapCourse(rs, prereqs, offerings));
    }

    @Override
    public Optional<Course> findCourseById(final String courseId) {
        if (courseId == null || courseId.isBlank()) {
            return Optional.empty();
        }
        final String normId = courseId.trim().toUpperCase(Locale.ROOT);
        final List<String> prereqs = jdbcTemplate.query(
                SQL_FIND_COURSE_PREREQS,
                ps -> {
                    ps.setString(1, universityId);
                    ps.setString(2, normId);
                },
                (rs, rowNum) -> rs.getString("prerequisite_course_id"));
        final List<String> offerings = jdbcTemplate.query(
                SQL_FIND_COURSE_OFFERINGS,
                ps -> {
                    ps.setString(1, universityId);
                    ps.setString(2, normId);
                },
                (rs, rowNum) -> rs.getString("semester"));
        final List<Course> rows = jdbcTemplate.query(
                SQL_FIND_COURSE_BY_ID,
                ps -> {
                    ps.setString(1, universityId);
                    ps.setString(2, normId);
                },
                (rs, rowNum) -> buildCourse(rs, prereqs, offerings));
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    @Override
    public List<Course> searchCourses(
            final String department,
            final Integer level,
            final Integer credits,
            final String term,
            final String keyword
    ) {
        final String normDept = (department == null || department.isBlank())
                ? null : department.trim().toUpperCase(Locale.ROOT);
        final Map<String, List<String>> prereqs = loadAllPrereqs();
        final Map<String, List<String>> offerings = loadAllOfferings();
        final List<Course> candidates = jdbcTemplate.query(
                SQL_SEARCH_COURSES,
                ps -> {
                    ps.setString(1, universityId);
                    ps.setObject(2, normDept, Types.VARCHAR);
                    ps.setObject(3, normDept, Types.VARCHAR);
                    ps.setObject(4, level, Types.INTEGER);
                    ps.setObject(5, level, Types.INTEGER);
                    ps.setObject(6, credits, Types.INTEGER);
                    ps.setObject(7, credits, Types.INTEGER);
                },
                (rs, rowNum) -> mapCourse(rs, prereqs, offerings));

        final List<Course> filtered = new ArrayList<>();
        for (final Course course : candidates) {
            if (matchesTermAndKeyword(course, term, keyword)) {
                filtered.add(course);
            }
        }
        return filtered;
    }

    @Override
    public Optional<DegreeProgram> findProgramById(
            final String programId,
            final Integer catalogYear
    ) {
        if (programId == null || programId.isBlank()) {
            return Optional.empty();
        }
        final String normProgram =
                programId.trim().toUpperCase(Locale.ROOT);
        final List<DegreeProgram> matches = jdbcTemplate.query(
                SQL_FIND_PROGRAM,
                ps -> {
                    ps.setString(1, universityId);
                    ps.setString(2, normProgram);
                    ps.setObject(3, catalogYear, Types.INTEGER);
                    ps.setObject(4, catalogYear, Types.INTEGER);
                },
                (rs, rowNum) -> {
                    final String resolvedId = rs.getString("program_id");
                    final int resolvedYear = rs.getInt("catalog_year");
                    final List<String> required = new ArrayList<>();
                    final List<String> electives = new ArrayList<>();
                    loadProgramRequirements(
                            resolvedId, resolvedYear, required, electives);
                    return new DegreeProgram(
                            resolvedId,
                            rs.getString("name"),
                            resolvedYear,
                            rs.getInt("total_credits_required"),
                            required,
                            electives,
                            rs.getString("min_passing_grade"));
                });
        return matches.isEmpty()
                ? Optional.empty() : Optional.of(matches.get(0));
    }

    @Override
    public void saveCourse(final Course course) {
        if (course == null || course.getCourseId() == null
                || course.getCourseId().isBlank()) {
            return;
        }
        final String normId =
                course.getCourseId().trim().toUpperCase(Locale.ROOT);
        final String dept = course.getDepartment() == null
                ? "" : course.getDepartment().trim().toUpperCase(Locale.ROOT);
        final String minGrade = (course.getMinPassingGrade() == null
                || course.getMinPassingGrade().isBlank())
                ? "C-" : course.getMinPassingGrade().trim();
        final String[] times = course.getMeetingTimes().toArray(new String[0]);

        transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.update(SQL_ENSURE_UNIVERSITY, universityId);
            jdbcTemplate.update(SQL_UPSERT_COURSE, ps -> {
                ps.setString(1, universityId);
                ps.setString(2, normId);
                ps.setString(3, dept);
                ps.setInt(4, course.getCourseNumber());
                ps.setString(5, course.getTitle());
                ps.setInt(6, course.getCredits());
                ps.setString(7, minGrade);
                ps.setString(8, course.getDescription());
                final Array sqlArr =
                        ps.getConnection().createArrayOf("text", times);
                ps.setArray(9, sqlArr);
            });

            jdbcTemplate.update(SQL_DELETE_PREREQS, universityId, normId);
            for (final String prereq : course.getPrerequisites()) {
                if (prereq != null && !prereq.isBlank()) {
                    jdbcTemplate.update(SQL_INSERT_PREREQ, universityId, normId,
                            prereq.trim().toUpperCase(Locale.ROOT));
                }
            }

            jdbcTemplate.update(SQL_DELETE_OFFERINGS, universityId, normId);
            for (final String sem : course.getSemestersOffered()) {
                if (sem != null && !sem.isBlank()) {
                    jdbcTemplate.update(SQL_INSERT_OFFERING, universityId,
                            normId, sem.trim().toUpperCase(Locale.ROOT));
                }
            }
        });
    }

    @Override
    public void saveProgram(final DegreeProgram program) {
        if (program == null || program.getProgramId() == null
                || program.getProgramId().isBlank()) {
            return;
        }
        final String normProgram =
                program.getProgramId().trim().toUpperCase(Locale.ROOT);
        final String minGrade = (program.getMinPassingGrade() == null
                || program.getMinPassingGrade().isBlank())
                ? "C-" : program.getMinPassingGrade().trim();

        transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.update(SQL_ENSURE_UNIVERSITY, universityId);
            jdbcTemplate.update(SQL_UPSERT_PROGRAM,
                    universityId,
                    normProgram,
                    program.getCatalogYear(),
                    program.getProgramName(),
                    program.getTotalCreditsRequired(),
                    minGrade);

            jdbcTemplate.update(SQL_DELETE_PROGRAM_REQS,
                    universityId, normProgram, program.getCatalogYear());
            for (final String courseId : program.getRequiredCourseIds()) {
                if (courseId != null && !courseId.isBlank()) {
                    jdbcTemplate.update(SQL_INSERT_PROGRAM_REQ,
                            universityId, normProgram,
                            program.getCatalogYear(),
                            courseId.trim().toUpperCase(Locale.ROOT),
                            "REQUIRED");
                }
            }
            for (final String courseId : program.getElectiveCourseIds()) {
                if (courseId != null && !courseId.isBlank()) {
                    jdbcTemplate.update(SQL_INSERT_PROGRAM_REQ,
                            universityId, normProgram,
                            program.getCatalogYear(),
                            courseId.trim().toUpperCase(Locale.ROOT),
                            "ELECTIVE");
                }
            }
        });
    }

    private Map<String, List<String>> loadAllPrereqs() {
        final Map<String, List<String>> map = new HashMap<>();
        jdbcTemplate.query(
                SQL_FIND_ALL_PREREQS,
                ps -> ps.setString(1, universityId),
                rs -> {
                    final String cid = rs.getString("course_id");
                    final String pid = rs.getString("prerequisite_course_id");
                    map.computeIfAbsent(cid, k -> new ArrayList<>()).add(pid);
                });
        return map;
    }

    private Map<String, List<String>> loadAllOfferings() {
        final Map<String, List<String>> map = new HashMap<>();
        jdbcTemplate.query(
                SQL_FIND_ALL_OFFERINGS,
                ps -> ps.setString(1, universityId),
                rs -> {
                    final String cid = rs.getString("course_id");
                    final String sem = rs.getString("semester");
                    map.computeIfAbsent(cid, k -> new ArrayList<>()).add(sem);
                });
        return map;
    }

    private void loadProgramRequirements(
            final String programId,
            final int catalogYear,
            final List<String> required,
            final List<String> electives
    ) {
        final String normProgram =
                programId.trim().toUpperCase(Locale.ROOT);
        jdbcTemplate.query(
                SQL_FIND_PROGRAM_REQS,
                ps -> {
                    ps.setString(1, universityId);
                    ps.setString(2, normProgram);
                    ps.setInt(3, catalogYear);
                },
                rs -> {
                    final String cid = rs.getString("course_id");
                    final String kind = rs.getString("requirement_kind");
                    if ("ELECTIVE".equalsIgnoreCase(kind)) {
                        electives.add(cid);
                    } else {
                        required.add(cid);
                    }
                });
    }

    private Course mapCourse(
            final ResultSet rs,
            final Map<String, List<String>> prereqs,
            final Map<String, List<String>> offerings
    ) throws SQLException {
        final String cid = rs.getString("course_id");
        return buildCourse(
                rs,
                prereqs.getOrDefault(cid, List.of()),
                offerings.getOrDefault(cid, List.of()));
    }

    private Course buildCourse(
            final ResultSet rs,
            final List<String> prereqs,
            final List<String> offerings
    ) throws SQLException {
        final List<String> meetingTimes = new ArrayList<>();
        final Array arr = rs.getArray("meeting_times");
        if (arr != null) {
            final Object raw = arr.getArray();
            if (raw instanceof String[]) {
                meetingTimes.addAll(Arrays.asList((String[]) raw));
            } else if (raw instanceof Object[]) {
                for (final Object item : (Object[]) raw) {
                    if (item != null) {
                        meetingTimes.add(item.toString());
                    }
                }
            }
        }
        return new Course(
                rs.getString("course_id"),
                rs.getString("department"),
                rs.getInt("course_number"),
                rs.getString("title"),
                rs.getInt("credits"),
                prereqs
        ).withSemestersOffered(offerings)
         .withMeetingTimes(meetingTimes)
         .withMinPassingGrade(rs.getString("min_passing_grade"))
         .withDescription(rs.getString("description"));
    }

    private boolean matchesTermAndKeyword(
            final Course course,
            final String term,
            final String keyword
    ) {
        if (term != null && !term.isBlank()) {
            final String normalizedTerm =
                    term.trim().toUpperCase(Locale.ROOT);
            boolean offered = false;
            for (final String sem : course.getSemestersOffered()) {
                if (normalizedTerm.contains(sem)
                        || sem.contains(normalizedTerm)) {
                    offered = true;
                    break;
                }
            }
            if (!offered) {
                return false;
            }
        }
        if (keyword != null && !keyword.isBlank()) {
            final String lower = keyword.trim().toLowerCase(Locale.ROOT);
            final boolean titleMatch = course.getTitle() != null
                    && course.getTitle().toLowerCase(Locale.ROOT)
                            .contains(lower);
            final boolean descMatch = course.getDescription() != null
                    && course.getDescription().toLowerCase(Locale.ROOT)
                            .contains(lower);
            final boolean idMatch = course.getCourseId() != null
                    && course.getCourseId().toLowerCase(Locale.ROOT)
                            .contains(lower);
            return titleMatch || descMatch || idMatch;
        }
        return true;
    }
}
