CREATE TABLE university (
    university_id text PRIMARY KEY,
    name text NOT NULL CHECK (btrim(name) <> ''),
    location text
);

CREATE TABLE course (
    university_id text NOT NULL,
    course_id text NOT NULL CHECK (btrim(course_id) <> ''),
    department text NOT NULL CHECK (btrim(department) <> ''),
    course_number integer NOT NULL CHECK (course_number > 0),
    title text NOT NULL CHECK (btrim(title) <> ''),
    credits integer NOT NULL CHECK (credits > 0),
    min_passing_grade text NOT NULL
        CHECK (btrim(min_passing_grade) <> ''),
    description text,
    meeting_times text[] NOT NULL DEFAULT ARRAY[]::text[],
    PRIMARY KEY (university_id, course_id),
    FOREIGN KEY (university_id)
        REFERENCES university (university_id)
);

CREATE TABLE course_prerequisite (
    university_id text NOT NULL,
    course_id text NOT NULL,
    prerequisite_course_id text NOT NULL,
    PRIMARY KEY (university_id, course_id, prerequisite_course_id),
    CHECK (course_id <> prerequisite_course_id),
    FOREIGN KEY (university_id, course_id)
        REFERENCES course (university_id, course_id),
    FOREIGN KEY (university_id, prerequisite_course_id)
        REFERENCES course (university_id, course_id)
);

CREATE TABLE course_offering_pattern (
    university_id text NOT NULL,
    course_id text NOT NULL,
    semester text NOT NULL
        CHECK (semester IN ('FALL', 'SPRING', 'SUMMER')),
    PRIMARY KEY (university_id, course_id, semester),
    FOREIGN KEY (university_id, course_id)
        REFERENCES course (university_id, course_id)
);

CREATE TABLE degree_program (
    university_id text NOT NULL,
    program_id text NOT NULL CHECK (btrim(program_id) <> ''),
    catalog_year integer NOT NULL CHECK (catalog_year > 0),
    name text NOT NULL CHECK (btrim(name) <> ''),
    total_credits_required integer NOT NULL
        CHECK (total_credits_required > 0),
    min_passing_grade text NOT NULL
        CHECK (btrim(min_passing_grade) <> ''),
    PRIMARY KEY (university_id, program_id, catalog_year),
    FOREIGN KEY (university_id)
        REFERENCES university (university_id)
);

CREATE TABLE degree_requirement (
    university_id text NOT NULL,
    program_id text NOT NULL,
    catalog_year integer NOT NULL,
    course_id text NOT NULL,
    requirement_kind text NOT NULL
        CHECK (requirement_kind IN ('REQUIRED', 'ELECTIVE')),
    PRIMARY KEY (university_id, program_id, catalog_year, course_id),
    FOREIGN KEY (university_id, program_id, catalog_year)
        REFERENCES degree_program (university_id, program_id, catalog_year),
    FOREIGN KEY (university_id, course_id)
        REFERENCES course (university_id, course_id)
);
