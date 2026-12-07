package com.dina.service;

import com.dina.model.CandidatePlan;
import com.dina.model.CompletedCourse;
import com.dina.model.Course;
import com.dina.model.DegreeProgram;
import com.dina.model.PlanGenerationRequest;
import com.dina.model.PlanGenerationResult;
import com.dina.model.PlanSemester;
import com.dina.repository.CourseRepository;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * Service constructing valid multi-semester candidate plans (Operation 4)
 * from student transcript history, degree requirements, prerequisite graphs,
 * term offerings, meeting-time constraints, credit bounds, and preferences.
 */
@Service
public final class PlanGenerationService {

    /** Maximum number of semesters that can be planned in one request. */
    public static final int MAX_SEMESTERS = 12;

    /** Maximum credits allowed per semester. */
    public static final int MAX_CREDITS_PER_SEMESTER =
            PlanValidationService.MAX_CREDITS_PER_SEMESTER;

    /** Default maximum candidate plans to generate per request. */
    public static final int DEFAULT_MAX_PLANS = 3;

    /** Upper bound on candidate plans generated per request. */
    public static final int MAX_CANDIDATE_PLANS = 5;

    /** Default starting academic term when none is specified. */
    public static final String DEFAULT_START_TERM = "FALL2026";

    /** Soft credit target for light course load preference. */
    public static final int LIGHT_LOAD_CREDITS = 12;

    /** Soft credit target for balanced course load preference. */
    public static final int BALANCED_LOAD_CREDITS = 15;

    /** Fallback credit value when catalog credits are unavailable. */
    private static final int DEFAULT_COURSE_CREDITS = 3;

    /** Light course load identifier. */
    private static final String LOAD_LIGHT = "LIGHT";

    /** Balanced course load identifier. */
    private static final String LOAD_BALANCED = "BALANCED";

    /** Heavy course load identifier. */
    private static final String LOAD_HEAVY = "HEAVY";

    /** Supported academic term pattern (e.g., FALL2026). */
    private static final Pattern TERM_PATTERN = Pattern.compile(
            "^(FALL|SPRING|SUMMER)(\\d{4})$", Pattern.CASE_INSENSITIVE);

    /** Supported meeting time pattern (e.g., MW 10:10-11:25). */
    private static final Pattern MEETING_PATTERN = Pattern.compile(
            "^([A-Za-z]+)\\s+(\\d{1,2}:\\d{2})-(\\d{1,2}:\\d{2})$");

    /** Flexible hour:minute parser for meeting times. */
    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("H:mm");

    /** Repository providing catalog courses and degree programs. */
    private final CourseRepository courseRepository;

    /**
     * Constructs PlanGenerationService with the backing repository.
     *
     * @param courseRepository course and program repository
     */
    public PlanGenerationService(final CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    /**
     * Checks whether a course load preference value is valid.
     *
     * @param courseLoad course load string
     * @return true if LIGHT, BALANCED, or HEAVY (case-insensitive)
     */
    public static boolean isSupportedCourseLoad(final String courseLoad) {
        if (courseLoad == null || courseLoad.isBlank()) {
            return false;
        }
        final String upper = courseLoad.trim().toUpperCase(Locale.ROOT);
        return LOAD_LIGHT.equals(upper)
                || LOAD_BALANCED.equals(upper)
                || LOAD_HEAVY.equals(upper);
    }

    /**
     * Checks whether a term string follows SEASONYYYY format.
     *
     * @param term academic term string
     * @return true if formatted as FALL/SPRING/SUMMER followed by 4 digits
     */
    public static boolean isValidTerm(final String term) {
        if (term == null || term.isBlank()) {
            return false;
        }
        return TERM_PATTERN.matcher(term.trim()).matches();
    }

    /**
     * Generates one or more valid semester-by-semester candidate plans.
     *
     * @param request plan generation inputs and constraints
     * @return generated candidate plans and constraint/limitation explanations
     * @throws IllegalArgumentException if request parameters are malformed
     * @throws NoSuchElementException if the requested degree program is absent
     */
    public PlanGenerationResult generatePlan(
            final PlanGenerationRequest request
    ) {
        validateRequest(request);
        final DegreeProgram program = resolveProgram(request);
        final PlanningContext ctx = buildPlanningContext(request, program);
        final List<PlanStrategy> strategies =
                selectStrategies(ctx.courseLoad, ctx.maxPlans);

        final List<CandidatePlan> distinctPlans = new ArrayList<>();
        final Set<String> seenSignatures = new HashSet<>();
        List<String> bestMissingRequired = null;
        int bestPlannedCredits = 0;

        for (final PlanStrategy strategy : strategies) {
            final SimulationOutcome outcome = simulatePlan(strategy, ctx);
            if (!outcome.plan.getSemesters().isEmpty()) {
                final String sig = buildSignature(outcome.plan);
                if (seenSignatures.add(sig)
                        && distinctPlans.size() < ctx.maxPlans) {
                    distinctPlans.add(outcome.plan);
                }
            }
            if (isBetterOutcome(
                    outcome, bestMissingRequired, bestPlannedCredits)) {
                bestMissingRequired = outcome.unscheduledRequired;
                bestPlannedCredits = outcome.plannedCredits;
            }
        }

        final List<String> finalMissing = bestMissingRequired == null
                ? Collections.emptyList() : bestMissingRequired;
        final List<String> unsatisfied = new ArrayList<>(
                ctx.unsatisfiedConstraints);
        final List<String> limitations = new ArrayList<>(ctx.limitations);

        diagnoseOutcome(
                ctx, distinctPlans, finalMissing, bestPlannedCredits,
                unsatisfied, limitations);

        final boolean completable = finalMissing.isEmpty()
                && (ctx.earnedCredits + bestPlannedCredits)
                        >= program.getTotalCreditsRequired();

        return new PlanGenerationResult(
                program.getProgramId(),
                program.getCatalogYear(),
                completable,
                distinctPlans,
                finalMissing,
                unsatisfied,
                limitations
        );
    }

    private void validateRequest(final PlanGenerationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException(
                    "Plan generation request cannot be null.");
        }
        final boolean blankProgramId = request.getProgramId() == null
                || request.getProgramId().isBlank();
        final DegreeProgram inline = request.getDegreeRequirements();
        if (blankProgramId && inline == null) {
            throw new IllegalArgumentException(
                    "Either programId or degreeRequirements is required.");
        }
        if (inline != null) {
            final boolean blankInlineId = inline.getProgramId() == null
                    || inline.getProgramId().isBlank();
            if (blankProgramId && blankInlineId) {
                throw new IllegalArgumentException(
                        "Inline degreeRequirements must specify programId.");
            }
            if (inline.getTotalCreditsRequired() < 0
                    || inline.getCatalogYear() < 0) {
                throw new IllegalArgumentException(
                        "Inline program credits and year cannot be negative.");
            }
        }
        if (request.getCatalogYear() != null && request.getCatalogYear() <= 0) {
            throw new IllegalArgumentException(
                    "catalogYear must be a positive integer.");
        }
        validateNumericBounds(request);
        if (request.getCourseLoad() != null
                && !isSupportedCourseLoad(request.getCourseLoad())) {
            throw new IllegalArgumentException(
                    "Unsupported courseLoad; expected LIGHT, BALANCED, "
                            + "or HEAVY.");
        }
        if (request.getStartTerm() != null
                && !isValidTerm(request.getStartTerm())) {
            throw new IllegalArgumentException(
                    "Invalid startTerm; expected FALLYYYY, SPRINGYYYY, "
                            + "or SUMMERYYYY.");
        }
    }

    private void validateNumericBounds(final PlanGenerationRequest request) {
        final Integer semesters = request.getSemestersRemaining();
        if (semesters == null || semesters <= 0
                || semesters > MAX_SEMESTERS) {
            throw new IllegalArgumentException(
                    "semestersRemaining must be between 1 and "
                            + MAX_SEMESTERS + ".");
        }
        final Integer minCredits = request.getMinCreditsPerSemester();
        if (minCredits != null && (minCredits < 0
                || minCredits > MAX_CREDITS_PER_SEMESTER)) {
            throw new IllegalArgumentException(
                    "minCreditsPerSemester must be between 0 and "
                            + MAX_CREDITS_PER_SEMESTER + ".");
        }
        final Integer maxCredits = request.getMaxCreditsPerSemester();
        if (maxCredits != null && (maxCredits <= 0
                || maxCredits > MAX_CREDITS_PER_SEMESTER)) {
            throw new IllegalArgumentException(
                    "maxCreditsPerSemester must be between 1 and "
                            + MAX_CREDITS_PER_SEMESTER + ".");
        }
        final int effectiveMin = minCredits == null ? 0 : minCredits;
        final int effectiveMax = maxCredits == null
                ? MAX_CREDITS_PER_SEMESTER : maxCredits;
        if (effectiveMin > effectiveMax) {
            throw new IllegalArgumentException(
                    "minCreditsPerSemester cannot exceed "
                            + "maxCreditsPerSemester.");
        }
        final Integer maxPlans = request.getMaxPlans();
        if (maxPlans != null
                && (maxPlans <= 0 || maxPlans > MAX_CANDIDATE_PLANS)) {
            throw new IllegalArgumentException(
                    "maxPlans must be between 1 and "
                            + MAX_CANDIDATE_PLANS + ".");
        }
    }

    private DegreeProgram resolveProgram(final PlanGenerationRequest request) {
        final DegreeProgram inline = request.getDegreeRequirements();
        if (inline != null) {
            if (inline.getProgramId() == null
                    || inline.getProgramId().isBlank()) {
                inline.setProgramId(request.getProgramId().trim());
            }
            return inline;
        }
        final Optional<DegreeProgram> found = courseRepository.findProgramById(
                request.getProgramId().trim(), request.getCatalogYear());
        return found.orElseThrow(() -> new NoSuchElementException(
                "Degree program not found: " + request.getProgramId()));
    }

    private PlanningContext buildPlanningContext(
            final PlanGenerationRequest request,
            final DegreeProgram program
    ) {
        final int minCredits = request.getMinCreditsPerSemester() == null
                ? 0 : request.getMinCreditsPerSemester();
        final int maxCredits = request.getMaxCreditsPerSemester() == null
                ? MAX_CREDITS_PER_SEMESTER
                : request.getMaxCreditsPerSemester();
        final String courseLoad = request.getCourseLoad() == null
                ? LOAD_BALANCED
                : request.getCourseLoad().trim().toUpperCase(Locale.ROOT);
        final int maxPlans = request.getMaxPlans() == null
                ? DEFAULT_MAX_PLANS : request.getMaxPlans();
        final String startTerm = request.getStartTerm() == null
                ? DEFAULT_START_TERM
                : request.getStartTerm().trim().toUpperCase(Locale.ROOT);
        final List<String> terms = buildTermSequence(
                startTerm, request.getSemestersRemaining(),
                request.isIncludeSummer());
        final PlanningContext ctx = new PlanningContext(
                program, minCredits, maxCredits, courseLoad, maxPlans, terms);

        for (final String dept : request.getPreferredDepartments()) {
            if (dept != null && !dept.isBlank()) {
                ctx.preferredDepartments.add(
                        dept.trim().toUpperCase(Locale.ROOT));
            }
        }
        for (final String excl : request.getExcludedCourses()) {
            if (excl != null && !excl.isBlank()) {
                ctx.excludedIds.add(excl.trim().toUpperCase(Locale.ROOT));
            }
        }
        populateTranscript(request, program, ctx);
        populateCoursePool(program, ctx);
        ctx.initDownstreamDepth(computeDownstreamDepths(ctx.catalogCourses));
        return ctx;
    }

    private void populateTranscript(
            final PlanGenerationRequest request,
            final DegreeProgram program,
            final PlanningContext ctx
    ) {
        final Map<String, Integer> creditsByCourse = new HashMap<>();
        int earned = 0;
        for (final CompletedCourse cc : request.getCompletedCourses()) {
            if (cc == null || cc.getCourseId() == null
                    || cc.getCourseId().isBlank()) {
                continue;
            }
            final String id = cc.getCourseId().trim().toUpperCase(Locale.ROOT);
            final Optional<Course> optCourse =
                    courseRepository.findCourseById(id);
            final String courseMin = optCourse
                    .map(Course::getMinPassingGrade).orElse(null);
            if (meetsMinimumGrade(
                    cc.getGrade(), program.getMinPassingGrade(), courseMin)) {
                int credits = cc.getCredits();
                if (credits <= 0) {
                    credits = optCourse.map(Course::getCredits)
                            .orElse(DEFAULT_COURSE_CREDITS);
                }
                final Integer prev = creditsByCourse.put(id, credits);
                earned += credits - (prev == null ? 0 : prev);
                ctx.alreadyKnownIds.add(id);
            }
        }
        ctx.initEarnedCredits(earned);

        final List<String> trackedInProgress = new ArrayList<>();
        for (final String inProg : request.getInProgressCourses()) {
            if (inProg != null && !inProg.isBlank()) {
                final String norm = inProg.trim().toUpperCase(Locale.ROOT);
                if (ctx.alreadyKnownIds.add(norm)) {
                    trackedInProgress.add(norm);
                }
            }
        }
        if (!trackedInProgress.isEmpty()) {
            ctx.limitations.add("In-progress courses " + trackedInProgress
                    + " were treated as prerequisite-satisfying and excluded "
                    + "from future semesters.");
        }
    }

    private void populateCoursePool(
            final DegreeProgram program,
            final PlanningContext ctx
    ) {
        final Set<String> mandatoryIds = new LinkedHashSet<>();
        final Deque<String> queue = new ArrayDeque<>();

        for (final String rawId : program.getRequiredCourseIds()) {
            if (rawId == null || rawId.isBlank()) {
                continue;
            }
            final String id = rawId.trim().toUpperCase(Locale.ROOT);
            if (ctx.alreadyKnownIds.contains(id)
                    || !ctx.requiredIds.add(id)) {
                continue;
            }
            if (ctx.excludedIds.contains(id)) {
                ctx.blockedRequiredIds.add(id);
                ctx.unsatisfiedConstraints.add("Required course " + id
                        + " was excluded by request preferences.");
                continue;
            }
            final Optional<Course> opt = courseRepository.findCourseById(id);
            if (opt.isEmpty()) {
                ctx.blockedRequiredIds.add(id);
                ctx.unsatisfiedConstraints.add("Required course " + id
                        + " was not found in the course catalog.");
                continue;
            }
            ctx.catalogCourses.put(id, opt.get());
            mandatoryIds.add(id);
            queue.add(id);
        }

        expandBridgePrerequisites(queue, mandatoryIds, ctx);
        ctx.mandatoryIds.addAll(mandatoryIds);

        final List<String> missingElectives = new ArrayList<>();
        for (final String rawId : program.getElectiveCourseIds()) {
            if (rawId == null || rawId.isBlank()) {
                continue;
            }
            final String id = rawId.trim().toUpperCase(Locale.ROOT);
            if (ctx.alreadyKnownIds.contains(id)
                    || ctx.excludedIds.contains(id)
                    || ctx.mandatoryIds.contains(id)) {
                continue;
            }
            final Optional<Course> opt = courseRepository.findCourseById(id);
            if (opt.isPresent()) {
                ctx.catalogCourses.put(id, opt.get());
                ctx.electiveIds.add(id);
            } else {
                missingElectives.add(id);
            }
        }
        if (!missingElectives.isEmpty()) {
            ctx.limitations.add("Program elective course(s) "
                    + missingElectives
                    + " were not found in the course catalog.");
        }
    }

    private void expandBridgePrerequisites(
            final Deque<String> queue,
            final Set<String> mandatoryIds,
            final PlanningContext ctx
    ) {
        final List<String> addedBridges = new ArrayList<>();
        while (!queue.isEmpty()) {
            final String id = queue.poll();
            final Course course = ctx.catalogCourses.get(id);
            if (course == null) {
                continue;
            }
            for (final String rawPrereq : course.getPrerequisites()) {
                if (rawPrereq == null || rawPrereq.isBlank()) {
                    continue;
                }
                final String prereq = rawPrereq.trim().toUpperCase(Locale.ROOT);
                if (ctx.alreadyKnownIds.contains(prereq)) {
                    continue;
                }
                if (ctx.excludedIds.contains(prereq)) {
                    markBlockedIfRequired(id, prereq,
                            "excluded by preferences", ctx);
                    continue;
                }
                if (ctx.catalogCourses.containsKey(prereq)) {
                    continue;
                }
                final Optional<Course> optPrereq =
                        courseRepository.findCourseById(prereq);
                if (optPrereq.isPresent()) {
                    ctx.catalogCourses.put(prereq, optPrereq.get());
                    mandatoryIds.add(prereq);
                    addedBridges.add(prereq);
                    queue.add(prereq);
                } else {
                    markBlockedIfRequired(id, prereq,
                            "missing from the course catalog", ctx);
                }
            }
        }
        if (!addedBridges.isEmpty()) {
            ctx.limitations.add("Included prerequisite course(s) "
                    + addedBridges
                    + " not explicitly listed in program requirements "
                    + "to unlock required courses.");
        }
    }

    private void markBlockedIfRequired(
            final String courseId,
            final String prereqId,
            final String reason,
            final PlanningContext ctx
    ) {
        if (ctx.requiredIds.contains(courseId)) {
            ctx.blockedRequiredIds.add(courseId);
        }
        ctx.unsatisfiedConstraints.add("Course " + courseId
                + " requires prerequisite " + prereqId + ", which is "
                + reason + ".");
    }

    private SimulationOutcome simulatePlan(
            final PlanStrategy strategy,
            final PlanningContext ctx
    ) {
        final Set<String> completed = new HashSet<>(ctx.alreadyKnownIds);
        final List<PlanSemester> semesters = new ArrayList<>();
        int plannedCredits = 0;

        for (int idx = 0; idx < ctx.terms.size(); idx++) {
            final String term = ctx.terms.get(idx);
            final int remainingTerms = ctx.terms.size() - idx;
            final boolean needMoreCredits = (ctx.earnedCredits
                    + plannedCredits) < ctx.program.getTotalCreditsRequired();
            final boolean hasPendingRequired =
                    hasUncompleted(ctx.requiredIds, completed,
                            ctx.blockedRequiredIds);

            if (!hasPendingRequired && !needMoreCredits) {
                break;
            }

            final int softTarget = computeSemesterSoftCap(
                    strategy, ctx, completed, remainingTerms, plannedCredits);
            final List<Course> eligible = findEligibleCourses(
                    term, completed, ctx, needMoreCredits);
            eligible.sort(buildComparator(strategy, ctx, remainingTerms - 1));

            final List<Course> chosen = new ArrayList<>();
            int termCredits = 0;

            for (final Course candidate : eligible) {
                if (chosen.contains(candidate)) {
                    continue;
                }
                if (termCredits + candidate.getCredits() > ctx.maxCredits) {
                    continue;
                }
                if (hasTimeConflictWithList(candidate, chosen)) {
                    continue;
                }
                final boolean zeroSlack = hasZeroSlack(
                        candidate, remainingTerms - 1, ctx);
                final boolean belowSoft = termCredits < softTarget;
                final boolean needMin = termCredits < ctx.minCredits;
                if (strategy == PlanStrategy.FRONT_LOADED
                        || belowSoft || needMin || zeroSlack) {
                    chosen.add(candidate);
                    termCredits += candidate.getCredits();
                }
            }

            if (!chosen.isEmpty()) {
                final List<String> ids = new ArrayList<>();
                for (final Course c : chosen) {
                    ids.add(c.getCourseId());
                    completed.add(normalizeId(c.getCourseId()));
                }
                semesters.add(new PlanSemester(term, ids));
                plannedCredits += termCredits;
            }
        }

        final List<String> unscheduledRequired = new ArrayList<>();
        for (final String reqId : ctx.requiredIds) {
            if (!completed.contains(reqId)) {
                unscheduledRequired.add(reqId);
            }
        }
        return new SimulationOutcome(
                new CandidatePlan(strategy.planId, semesters),
                unscheduledRequired,
                plannedCredits
        );
    }

    private int computeSemesterSoftCap(
            final PlanStrategy strategy,
            final PlanningContext ctx,
            final Set<String> completed,
            final int remainingTerms,
            final int plannedCredits
    ) {
        if (strategy == PlanStrategy.FRONT_LOADED) {
            return ctx.maxCredits;
        }
        int remainingPoolCredits = 0;
        for (final String id : ctx.mandatoryIds) {
            if (!completed.contains(id)
                    && !ctx.blockedRequiredIds.contains(id)) {
                final Course c = ctx.catalogCourses.get(id);
                if (c != null) {
                    remainingPoolCredits += c.getCredits();
                }
            }
        }
        final int deficit = Math.max(0,
                ctx.program.getTotalCreditsRequired()
                        - (ctx.earnedCredits + plannedCredits));
        int electiveCreditsRemaining = 0;
        for (final String id : ctx.electiveIds) {
            if (!completed.contains(id)) {
                final Course c = ctx.catalogCourses.get(id);
                if (c != null) {
                    electiveCreditsRemaining += c.getCredits();
                }
            }
        }
        final int targetTotal = Math.max(remainingPoolCredits,
                Math.min(deficit, remainingPoolCredits
                        + electiveCreditsRemaining));
        final int avg = (targetTotal + remainingTerms - 1) / remainingTerms;
        int cap = Math.max(ctx.minCredits, Math.min(ctx.maxCredits, avg));

        if (strategy == PlanStrategy.LIGHT_START
                || LOAD_LIGHT.equals(ctx.courseLoad)) {
            final int lightCap = Math.min(cap, LIGHT_LOAD_CREDITS);
            cap = Math.min(ctx.maxCredits,
                    Math.max(ctx.minCredits, lightCap));
        } else if (LOAD_BALANCED.equals(ctx.courseLoad)
                && strategy == PlanStrategy.BALANCED_LOAD) {
            final int balCap = Math.min(
                    Math.max(cap, DEFAULT_COURSE_CREDITS),
                    BALANCED_LOAD_CREDITS);
            cap = Math.min(ctx.maxCredits,
                    Math.max(ctx.minCredits, balCap));
        }
        return cap;
    }

    private List<Course> findEligibleCourses(
            final String term,
            final Set<String> completed,
            final PlanningContext ctx,
            final boolean needMoreCredits
    ) {
        final List<Course> eligible = new ArrayList<>();
        for (final String id : ctx.mandatoryIds) {
            addIfEligible(id, term, completed, ctx, eligible);
        }
        if (needMoreCredits || ctx.minCredits > 0) {
            for (final String id : ctx.electiveIds) {
                addIfEligible(id, term, completed, ctx, eligible);
            }
        }
        return eligible;
    }

    private void addIfEligible(
            final String id,
            final String term,
            final Set<String> completed,
            final PlanningContext ctx,
            final List<Course> eligible
    ) {
        if (completed.contains(id) || ctx.blockedRequiredIds.contains(id)) {
            return;
        }
        final Course course = ctx.catalogCourses.get(id);
        if (course == null || !isOfferedInTerm(course, term)) {
            return;
        }
        for (final String rawPrereq : course.getPrerequisites()) {
            if (rawPrereq == null || rawPrereq.isBlank()) {
                continue;
            }
            if (!completed.contains(
                    rawPrereq.trim().toUpperCase(Locale.ROOT))) {
                return;
            }
        }
        eligible.add(course);
    }

    private Comparator<Course> buildComparator(
            final PlanStrategy strategy,
            final PlanningContext ctx,
            final int remainingTermsAfterThis
    ) {
        return (final Course a, final Course b) -> {
            final boolean aZero = hasZeroSlack(a, remainingTermsAfterThis, ctx);
            final boolean bZero = hasZeroSlack(b, remainingTermsAfterThis, ctx);
            if (aZero != bZero) {
                return Boolean.compare(bZero, aZero);
            }
            final boolean aMand = ctx.mandatoryIds.contains(
                    normalizeId(a.getCourseId()));
            final boolean bMand = ctx.mandatoryIds.contains(
                    normalizeId(b.getCourseId()));
            if (strategy == PlanStrategy.PREFERENCE_FIRST) {
                final int prefCmp = Integer.compare(
                        departmentRank(a, ctx), departmentRank(b, ctx));
                if (prefCmp != 0) {
                    return prefCmp;
                }
                final int mandCmp = Boolean.compare(bMand, aMand);
                if (mandCmp != 0) {
                    return mandCmp;
                }
                return b.getCourseId().compareTo(a.getCourseId());
            }
            if (strategy == PlanStrategy.ELECTIVE_EARLY) {
                final int mandCmp = Boolean.compare(aMand, bMand);
                if (mandCmp != 0) {
                    return mandCmp;
                }
                return a.getCourseId().compareTo(b.getCourseId());
            }
            final int mandCmp = Boolean.compare(bMand, aMand);
            if (mandCmp != 0) {
                return mandCmp;
            }
            final int depthCmp = Integer.compare(
                    ctx.downstreamDepth.getOrDefault(
                            normalizeId(b.getCourseId()), 0),
                    ctx.downstreamDepth.getOrDefault(
                            normalizeId(a.getCourseId()), 0));
            if (depthCmp != 0) {
                return depthCmp;
            }
            final int prefCmp = Integer.compare(
                    departmentRank(a, ctx), departmentRank(b, ctx));
            if (prefCmp != 0) {
                return prefCmp;
            }
            if (strategy == PlanStrategy.FRONT_LOADED) {
                final int creditCmp = Integer.compare(
                        b.getCredits(), a.getCredits());
                if (creditCmp != 0) {
                    return creditCmp;
                }
            }
            return a.getCourseId().compareTo(b.getCourseId());
        };
    }

    private static String normalizeId(final String id) {
        return id == null ? "" : id.trim().toUpperCase(Locale.ROOT);
    }

    private int departmentRank(
            final Course course,
            final PlanningContext ctx
    ) {
        if (course.getDepartment() == null
                || ctx.preferredDepartments.isEmpty()) {
            return Integer.MAX_VALUE;
        }
        final int idx = ctx.preferredDepartments.indexOf(
                course.getDepartment().trim().toUpperCase(Locale.ROOT));
        return idx >= 0 ? idx : Integer.MAX_VALUE;
    }

    private boolean hasZeroSlack(
            final Course candidate,
            final int remainingTermsAfterThis,
            final PlanningContext ctx
    ) {
        final String normId = normalizeId(candidate.getCourseId());
        if (!ctx.mandatoryIds.contains(normId)) {
            return false;
        }
        final int depth = ctx.downstreamDepth.getOrDefault(normId, 0);
        return depth >= remainingTermsAfterThis;
    }

    private boolean hasUncompleted(
            final Set<String> ids,
            final Set<String> completed,
            final Set<String> blocked
    ) {
        for (final String id : ids) {
            if (!completed.contains(id) && !blocked.contains(id)) {
                return true;
            }
        }
        return false;
    }

    private void diagnoseOutcome(
            final PlanningContext ctx,
            final List<CandidatePlan> plans,
            final List<String> missingRequired,
            final int bestPlannedCredits,
            final List<String> unsatisfied,
            final List<String> limitations
    ) {
        for (final String missingId : missingRequired) {
            if (ctx.blockedRequiredIds.contains(missingId)) {
                continue;
            }
            final Course course = ctx.catalogCourses.get(missingId);
            if (course != null && course.getCredits() > ctx.maxCredits) {
                unsatisfied.add("Course " + missingId + " ("
                        + course.getCredits() + " credits) exceeds "
                        + "maxCreditsPerSemester (" + ctx.maxCredits + ").");
            } else {
                unsatisfied.add("Required course " + missingId
                        + " could not be scheduled within "
                        + ctx.terms.size()
                        + " semester(s) due to prerequisite chains, "
                        + "term offerings, or credit/time constraints.");
            }
        }

        final int totalCredits = ctx.earnedCredits + bestPlannedCredits;
        final int requiredCredits = ctx.program.getTotalCreditsRequired();
        if (totalCredits < requiredCredits) {
            unsatisfied.add("Best generated plan reaches " + totalCredits
                    + " of " + requiredCredits + " required credits ("
                    + (requiredCredits - totalCredits)
                    + " credit deficit beyond available catalog courses).");
        }

        if (!plans.isEmpty() && ctx.minCredits > 0) {
            final CandidatePlan primary = plans.get(0);
            for (final PlanSemester sem : primary.getSemesters()) {
                final int semCredits = sumSemesterCredits(sem, ctx);
                if (semCredits < ctx.minCredits) {
                    unsatisfied.add("Semester " + sem.getTerm() + " in "
                            + primary.getPlanId() + " scheduled "
                            + semCredits + " credits, below target minimum of "
                            + ctx.minCredits + " credits due to prerequisite, "
                            + "offering, or course availability constraints.");
                }
            }
        }

        if (plans.isEmpty()) {
            if (missingRequired.isEmpty()
                    && totalCredits >= requiredCredits) {
                limitations.add("All program courses and credit requirements "
                        + "are already satisfied; no future semesters needed.");
            } else {
                limitations.add("No valid non-empty semester schedule could "
                        + "be constructed under the provided constraints.");
            }
        } else if (plans.size() < ctx.maxPlans) {
            limitations.add("Generated " + plans.size()
                    + " distinct valid candidate plan(s) out of "
                    + ctx.maxPlans + " requested; additional strategies "
                    + "converged to identical schedules.");
        }
    }

    private int sumSemesterCredits(
            final PlanSemester sem,
            final PlanningContext ctx
    ) {
        int sum = 0;
        for (final String id : sem.getCourseIds()) {
            final Course c = ctx.catalogCourses.get(normalizeId(id));
            if (c != null) {
                sum += c.getCredits();
            }
        }
        return sum;
    }

    private boolean isBetterOutcome(
            final SimulationOutcome candidate,
            final List<String> bestMissingRequired,
            final int bestPlannedCredits
    ) {
        if (bestMissingRequired == null) {
            return true;
        }
        final int missCmp = Integer.compare(
                candidate.unscheduledRequired.size(),
                bestMissingRequired.size());
        if (missCmp != 0) {
            return missCmp < 0;
        }
        return candidate.plannedCredits > bestPlannedCredits;
    }

    private List<PlanStrategy> selectStrategies(
            final String courseLoad,
            final int maxPlans
    ) {
        final List<PlanStrategy> ordered = new ArrayList<>();
        if (LOAD_HEAVY.equals(courseLoad)) {
            ordered.add(PlanStrategy.FRONT_LOADED);
            ordered.add(PlanStrategy.BALANCED_LOAD);
            ordered.add(PlanStrategy.PREFERENCE_FIRST);
            ordered.add(PlanStrategy.ELECTIVE_EARLY);
            ordered.add(PlanStrategy.LIGHT_START);
        } else if (LOAD_LIGHT.equals(courseLoad)) {
            ordered.add(PlanStrategy.LIGHT_START);
            ordered.add(PlanStrategy.BALANCED_LOAD);
            ordered.add(PlanStrategy.PREFERENCE_FIRST);
            ordered.add(PlanStrategy.ELECTIVE_EARLY);
            ordered.add(PlanStrategy.FRONT_LOADED);
        } else {
            ordered.add(PlanStrategy.BALANCED_LOAD);
            ordered.add(PlanStrategy.FRONT_LOADED);
            ordered.add(PlanStrategy.PREFERENCE_FIRST);
            ordered.add(PlanStrategy.LIGHT_START);
            ordered.add(PlanStrategy.ELECTIVE_EARLY);
        }
        // Evaluate all strategies to discover distinct plans up to maxPlans.
        return maxPlans > 0 ? ordered : Collections.emptyList();
    }

    private String buildSignature(final CandidatePlan plan) {
        final StringBuilder sb = new StringBuilder();
        for (final PlanSemester sem : plan.getSemesters()) {
            sb.append(sem.getTerm()).append(':');
            for (final String id : sem.getCourseIds()) {
                sb.append(id).append(',');
            }
            sb.append(';');
        }
        return sb.toString();
    }

    private List<String> buildTermSequence(
            final String startTerm,
            final int count,
            final boolean includeSummer
    ) {
        final Matcher matcher = TERM_PATTERN.matcher(startTerm);
        if (!matcher.matches()) {
            throw new IllegalArgumentException(
                    "Invalid startTerm: " + startTerm);
        }
        String season = matcher.group(1).toUpperCase(Locale.ROOT);
        int year = Integer.parseInt(matcher.group(2));

        final List<String> terms = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            terms.add(season + year);
            if ("FALL".equals(season)) {
                season = "SPRING";
                year++;
            } else if ("SPRING".equals(season)) {
                season = includeSummer ? "SUMMER" : "FALL";
            } else {
                season = "FALL";
            }
        }
        return terms;
    }

    private Map<String, Integer> computeDownstreamDepths(
            final Map<String, Course> courses
    ) {
        final Map<String, Set<String>> dependents = new HashMap<>();
        for (final Course course : courses.values()) {
            final String courseId = normalizeId(course.getCourseId());
            for (final String rawPrereq : course.getPrerequisites()) {
                if (rawPrereq == null || rawPrereq.isBlank()) {
                    continue;
                }
                final String prereq = normalizeId(rawPrereq);
                dependents.computeIfAbsent(prereq, k -> new HashSet<>())
                        .add(courseId);
            }
        }
        final Map<String, Integer> memo = new HashMap<>();
        for (final String id : courses.keySet()) {
            computeDepthDfs(id, dependents, memo, new HashSet<>());
        }
        return memo;
    }

    private int computeDepthDfs(
            final String id,
            final Map<String, Set<String>> dependents,
            final Map<String, Integer> memo,
            final Set<String> visiting
    ) {
        if (memo.containsKey(id)) {
            return memo.get(id);
        }
        if (!visiting.add(id)) {
            return 0;
        }
        int best = 0;
        for (final String child : dependents.getOrDefault(
                id, Collections.emptySet())) {
            best = Math.max(best,
                    1 + computeDepthDfs(child, dependents, memo, visiting));
        }
        visiting.remove(id);
        memo.put(id, best);
        return best;
    }

    private boolean isOfferedInTerm(
            final Course course,
            final String term
    ) {
        if (course.getSemestersOffered().isEmpty()) {
            return true;
        }
        final String upperTerm = term.toUpperCase(Locale.ROOT);
        for (final String sem : course.getSemestersOffered()) {
            if (sem != null && upperTerm.contains(
                    sem.trim().toUpperCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasTimeConflictWithList(
            final Course candidate,
            final List<Course> existing
    ) {
        for (final Course other : existing) {
            if (hasTimeConflict(candidate, other)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasTimeConflict(final Course c1, final Course c2) {
        for (final String t1 : c1.getMeetingTimes()) {
            for (final String t2 : c2.getMeetingTimes()) {
                if (timesOverlap(t1, t2)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean timesOverlap(final String t1, final String t2) {
        if (t1 == null || t2 == null) {
            return false;
        }
        final Matcher m1 = MEETING_PATTERN.matcher(t1.trim());
        final Matcher m2 = MEETING_PATTERN.matcher(t2.trim());
        if (!m1.matches() || !m2.matches()) {
            return t1.trim().equalsIgnoreCase(t2.trim());
        }
        final String days1 = m1.group(1).toUpperCase(Locale.ROOT);
        final String days2 = m2.group(1).toUpperCase(Locale.ROOT);
        boolean sharedDay = false;
        for (int i = 0; i < days1.length(); i++) {
            if (days2.indexOf(days1.charAt(i)) >= 0) {
                sharedDay = true;
                break;
            }
        }
        if (!sharedDay) {
            return false;
        }
        try {
            final LocalTime start1 = LocalTime.parse(
                    m1.group(2), TIME_FORMATTER);
            final LocalTime end1 = LocalTime.parse(
                    m1.group(3), TIME_FORMATTER);
            final LocalTime start2 = LocalTime.parse(
                    m2.group(2), TIME_FORMATTER);
            final LocalTime end2 = LocalTime.parse(
                    m2.group(3), TIME_FORMATTER);
            return start1.isBefore(end2) && start2.isBefore(end1);
        } catch (final DateTimeParseException e) {
            return t1.trim().equalsIgnoreCase(t2.trim());
        }
    }

    private boolean meetsMinimumGrade(
            final String grade,
            final String programMin,
            final String courseMin
    ) {
        if (grade == null || grade.isBlank()) {
            return false;
        }
        final String norm = grade.trim().toUpperCase(Locale.ROOT);
        if (norm.startsWith("F") || "W".equals(norm) || "INC".equals(norm)) {
            return false;
        }
        return satisfiesSingleMin(norm, programMin)
                && satisfiesSingleMin(norm, courseMin);
    }

    private boolean satisfiesSingleMin(
            final String normGrade,
            final String minGrade
    ) {
        if (minGrade == null || minGrade.isBlank()) {
            return true;
        }
        final Double minPoints = letterGradeToPoints(minGrade);
        if (minPoints == null) {
            return true;
        }
        final Double actualPoints = letterGradeToPoints(normGrade);
        return actualPoints != null && actualPoints >= minPoints;
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude 5 Sonnet] Letter grade to GPA points mapping
    // -------------------------------------------------------------------------

    private static Double letterGradeToPoints(final String grade) {
        if (grade == null) {
            return null;
        }
        return switch (grade.trim().toUpperCase(Locale.ROOT)) {
            case "A+", "A" -> 4.0;
            case "A-" -> 3.7;
            case "B+" -> 3.3;
            case "B" -> 3.0;
            case "B-" -> 2.7;
            case "C+" -> 2.3;
            case "C" -> 2.0;
            case "C-" -> 1.7;
            case "D+" -> 1.3;
            case "D" -> 1.0;
            case "D-" -> 0.7;
            case "F" -> 0.0;
            default -> null;
        };
    }

    /** Scheduling heuristics producing distinct valid candidate plans. */
    private enum PlanStrategy {
        /** Spreads credits evenly across remaining semesters. */
        BALANCED_LOAD("BALANCED_PATH"),
        /** Packs eligible courses up to max credits per term. */
        FRONT_LOADED("FRONT_LOADED_PATH"),
        /** Prioritizes preferred departments and alternate slot orderings. */
        PREFERENCE_FIRST("PREFERRED_PATH"),
        /** Targets lighter early semesters before ramping up. */
        LIGHT_START("LIGHT_START_PATH"),
        /** Mixes elective options early alongside mandatory courses. */
        ELECTIVE_EARLY("ELECTIVE_EARLY_PATH");

        /** Candidate plan identifier exposed in API results. */
        private final String planId;

        PlanStrategy(final String planId) {
            this.planId = planId;
        }
    }

    /** Internal state assembled while planning a request. */
    private static final class PlanningContext {

        /** Resolved target degree program. */
        private final DegreeProgram program;

        /** Minimum target credits per semester. */
        private final int minCredits;

        /** Maximum target credits per semester. */
        private final int maxCredits;

        /** Normalized course load preference. */
        private final String courseLoad;

        /** Maximum candidate plans requested. */
        private final int maxPlans;

        /** Credits already earned from passing completed courses. */
        private int earnedCredits;

        /** Sequence of academic term identifiers to plan across. */
        private final List<String> terms;

        /** Preferred department codes in priority order. */
        private final List<String> preferredDepartments = new ArrayList<>();

        /** Course IDs already completed or currently in progress. */
        private final Set<String> alreadyKnownIds = new HashSet<>();

        /** Course IDs explicitly excluded by request preferences. */
        private final Set<String> excludedIds = new HashSet<>();

        /** Program-required course IDs not yet completed. */
        private final Set<String> requiredIds = new LinkedHashSet<>();

        /** Required and bridge-prerequisite course IDs to schedule. */
        private final Set<String> mandatoryIds = new LinkedHashSet<>();

        /** Required course IDs blocked by missing catalog/prereqs. */
        private final Set<String> blockedRequiredIds = new LinkedHashSet<>();

        /** Eligible program elective course IDs. */
        private final Set<String> electiveIds = new LinkedHashSet<>();

        /** Catalog courses resolved for candidate scheduling. */
        private final Map<String, Course> catalogCourses =
                new LinkedHashMap<>();

        /** Precomputed prerequisite chain depth for each course. */
        private Map<String, Integer> downstreamDepth = Collections.emptyMap();

        /** Initial unsatisfied constraint messages collected during setup. */
        private final List<String> unsatisfiedConstraints = new ArrayList<>();

        /** Informational planning limitations collected during setup. */
        private final List<String> limitations = new ArrayList<>();

        private PlanningContext(
                final DegreeProgram program,
                final int minCredits,
                final int maxCredits,
                final String courseLoad,
                final int maxPlans,
                final List<String> terms
        ) {
            this.program = program;
            this.minCredits = minCredits;
            this.maxCredits = maxCredits;
            this.courseLoad = courseLoad;
            this.maxPlans = maxPlans;
            this.terms = terms;
        }

        private void initEarnedCredits(final int earned) {
            this.earnedCredits = earned;
        }

        private void initDownstreamDepth(final Map<String, Integer> depths) {
            this.downstreamDepth = depths;
        }
    }

    /** Outcome of simulating one scheduling strategy. */
    private static final class SimulationOutcome {

        /** Generated candidate plan. */
        private final CandidatePlan plan;

        /** Required course IDs that could not be scheduled. */
        private final List<String> unscheduledRequired;

        /** Total credits scheduled across all semesters of the plan. */
        private final int plannedCredits;

        private SimulationOutcome(
                final CandidatePlan plan,
                final List<String> unscheduledRequired,
                final int plannedCredits
        ) {
            this.plan = plan;
            this.unscheduledRequired = unscheduledRequired;
            this.plannedCredits = plannedCredits;
        }
    }
}
