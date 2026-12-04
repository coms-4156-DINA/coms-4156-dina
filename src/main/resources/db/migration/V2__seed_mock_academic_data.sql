INSERT INTO university (university_id, name, location)
VALUES ('columbia', 'Columbia University', NULL);

INSERT INTO course (
    university_id,
    course_id,
    department,
    course_number,
    title,
    credits,
    min_passing_grade,
    description,
    meeting_times
)
VALUES
    ('columbia', 'COMSW1004', 'COMS', 1004,
     'Introduction to Computer Science in Java', 3, 'C-',
     'Basic programming concepts and algorithms.',
     ARRAY['MW 10:10-11:25']::text[]),
    ('columbia', 'COMSW3134', 'COMS', 3134,
     'Data Structures in Java', 3, 'C-',
     'Data structures, hash tables, trees, graphs.',
     ARRAY['TR 13:10-14:25']::text[]),
    ('columbia', 'COMSW3157', 'COMS', 3157,
     'Advanced Programming in C and Systems', 4, 'C-',
     'C programming, systems, and memory management.',
     ARRAY['MW 16:10-17:25']::text[]),
    ('columbia', 'COMSW3203', 'COMS', 3203,
     'Discrete Mathematics', 4, 'C-',
     'Logic, sets, proofs, and combinatorics.',
     ARRAY['TR 10:10-11:25']::text[]),
    ('columbia', 'COMSW3261', 'COMS', 3261,
     'Computer Science Theory', 3, 'C-',
     'Regular expressions, grammars, Turing machines.',
     ARRAY['MW 14:40-15:55']::text[]),
    ('columbia', 'COMSW3827', 'COMS', 3827,
     'Fundamentals of Computer Systems', 3, 'C-',
     'Logic design, processors, pipelines, and buses.',
     ARRAY['TR 14:40-15:55']::text[]),
    ('columbia', 'COMSW4118', 'COMS', 4118,
     'Operating Systems', 3, 'C-',
     'Concurrency, scheduling, virtualization.',
     ARRAY['TR 16:10-17:25']::text[]),
    ('columbia', 'COMSW4156', 'COMS', 4156,
     'Advanced Software Engineering', 3, 'C-',
     'Service architecture, testing, CI/CD, teamwork.',
     ARRAY['MW 10:10-11:25']::text[]),
    ('columbia', 'COMSW4701', 'COMS', 4701,
     'Artificial Intelligence', 3, 'C-',
     'Search, knowledge, and machine learning.',
     ARRAY['TR 11:40-12:55']::text[]),
    ('columbia', 'MATH1201', 'MATH', 1201,
     'Calculus III', 3, 'C-',
     'Multivariable calculus and vector functions.',
     ARRAY['MW 08:40-09:55']::text[]);

INSERT INTO course_prerequisite (
    university_id,
    course_id,
    prerequisite_course_id
)
VALUES
    ('columbia', 'COMSW3134', 'COMSW1004'),
    ('columbia', 'COMSW3157', 'COMSW3134'),
    ('columbia', 'COMSW3203', 'COMSW1004'),
    ('columbia', 'COMSW3261', 'COMSW3134'),
    ('columbia', 'COMSW3261', 'COMSW3203'),
    ('columbia', 'COMSW3827', 'COMSW1004'),
    ('columbia', 'COMSW4118', 'COMSW3157'),
    ('columbia', 'COMSW4118', 'COMSW3827'),
    ('columbia', 'COMSW4156', 'COMSW3157'),
    ('columbia', 'COMSW4701', 'COMSW3134');

INSERT INTO course_offering_pattern (
    university_id,
    course_id,
    semester
)
VALUES
    ('columbia', 'COMSW1004', 'FALL'),
    ('columbia', 'COMSW1004', 'SPRING'),
    ('columbia', 'COMSW3134', 'FALL'),
    ('columbia', 'COMSW3134', 'SPRING'),
    ('columbia', 'COMSW3157', 'FALL'),
    ('columbia', 'COMSW3157', 'SPRING'),
    ('columbia', 'COMSW3203', 'FALL'),
    ('columbia', 'COMSW3203', 'SPRING'),
    ('columbia', 'COMSW3261', 'FALL'),
    ('columbia', 'COMSW3261', 'SPRING'),
    ('columbia', 'COMSW3827', 'FALL'),
    ('columbia', 'COMSW3827', 'SPRING'),
    ('columbia', 'COMSW4118', 'FALL'),
    ('columbia', 'COMSW4118', 'SPRING'),
    ('columbia', 'COMSW4156', 'FALL'),
    ('columbia', 'COMSW4156', 'SPRING'),
    ('columbia', 'COMSW4701', 'FALL'),
    ('columbia', 'COMSW4701', 'SPRING'),
    ('columbia', 'MATH1201', 'FALL'),
    ('columbia', 'MATH1201', 'SPRING');

INSERT INTO degree_program (
    university_id,
    program_id,
    catalog_year,
    name,
    total_credits_required,
    min_passing_grade
)
VALUES
    ('columbia', 'CS_BS', 2026,
     'Bachelor of Science in Computer Science', 120, 'C-'),
    ('columbia', 'CS_BS', 2025,
     'Bachelor of Science in Computer Science', 124, 'C-'),
    ('columbia', 'CS_MS', 2026,
     'Master of Science in Computer Science', 30, 'B-');

INSERT INTO degree_requirement (
    university_id,
    program_id,
    catalog_year,
    course_id,
    requirement_kind
)
VALUES
    ('columbia', 'CS_BS', 2026, 'COMSW1004', 'REQUIRED'),
    ('columbia', 'CS_BS', 2026, 'COMSW3134', 'REQUIRED'),
    ('columbia', 'CS_BS', 2026, 'COMSW3157', 'REQUIRED'),
    ('columbia', 'CS_BS', 2026, 'COMSW3203', 'REQUIRED'),
    ('columbia', 'CS_BS', 2026, 'COMSW3261', 'REQUIRED'),
    ('columbia', 'CS_BS', 2026, 'COMSW3827', 'REQUIRED'),
    ('columbia', 'CS_BS', 2026, 'COMSW4156', 'REQUIRED'),
    ('columbia', 'CS_BS', 2026, 'COMSW4118', 'ELECTIVE'),
    ('columbia', 'CS_BS', 2026, 'COMSW4701', 'ELECTIVE'),
    ('columbia', 'CS_BS', 2026, 'MATH1201', 'ELECTIVE'),
    ('columbia', 'CS_BS', 2025, 'COMSW1004', 'REQUIRED'),
    ('columbia', 'CS_BS', 2025, 'COMSW3134', 'REQUIRED'),
    ('columbia', 'CS_BS', 2025, 'COMSW3157', 'REQUIRED'),
    ('columbia', 'CS_BS', 2025, 'COMSW3203', 'REQUIRED'),
    ('columbia', 'CS_BS', 2025, 'COMSW3261', 'REQUIRED'),
    ('columbia', 'CS_BS', 2025, 'COMSW3827', 'REQUIRED'),
    ('columbia', 'CS_BS', 2025, 'COMSW4118', 'ELECTIVE'),
    ('columbia', 'CS_BS', 2025, 'COMSW4156', 'ELECTIVE'),
    ('columbia', 'CS_MS', 2026, 'COMSW4156', 'REQUIRED'),
    ('columbia', 'CS_MS', 2026, 'COMSW4118', 'REQUIRED'),
    ('columbia', 'CS_MS', 2026, 'COMSW4701', 'ELECTIVE');
