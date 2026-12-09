-- Active: 1794529419243@@127.0.0.1@3306@university

CREATE DATABASE IF NOT EXISTS university;
USE university;


-- D4: store student identity independently of class enrollment.
CREATE TABLE Students (
    studentID INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    username VARCHAR(50) NOT NULL,
    lastName VARCHAR(100)
);

-- D1: the composite primary key identifies a unique course/section/term.
CREATE TABLE Classes (
    courseNumber VARCHAR(20) NOT NULL,
    sectionNumber INT NOT NULL,
    term VARCHAR(30) NOT NULL,
    description VARCHAR(255) NOT NULL,

    PRIMARY KEY (courseNumber, sectionNumber, term)
);

-- D2: category names are unique within a class; store each category weight.
CREATE TABLE Categories (
    courseNumber VARCHAR(20) NOT NULL,
    sectionNumber INT NOT NULL,
    term VARCHAR(30) NOT NULL,
    name VARCHAR(100) NOT NULL,
    weight DECIMAL(5,2) NOT NULL,

    PRIMARY KEY (courseNumber, sectionNumber, term, name),

    FOREIGN KEY (courseNumber, sectionNumber, term)
        REFERENCES Classes(courseNumber, sectionNumber, term)
        ON DELETE RESTRICT ON UPDATE RESTRICT
);

-- D3: assignment names are unique within a class; the category key keeps ownership in that class.
CREATE TABLE Assignments (
    courseNumber VARCHAR(20) NOT NULL,
    sectionNumber INT NOT NULL,
    term VARCHAR(30) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255) NOT NULL,
    pValue DECIMAL(8,2) NOT NULL,
    categoryName VARCHAR(100) NOT NULL,

    PRIMARY KEY (courseNumber, sectionNumber, term, name),

    FOREIGN KEY (courseNumber, sectionNumber, term)
        REFERENCES Classes(courseNumber, sectionNumber, term)
        ON DELETE RESTRICT ON UPDATE RESTRICT,

    FOREIGN KEY (courseNumber, sectionNumber, term, categoryName)
        REFERENCES Categories(courseNumber, sectionNumber, term, name)
        ON DELETE RESTRICT ON UPDATE RESTRICT
);

-- D5: each student/class pair occurs at most once; this key is also referenced for D7.
CREATE TABLE Enrolled (
    studentID INT NOT NULL,
    courseNumber VARCHAR(20) NOT NULL,
    sectionNumber INT NOT NULL,
    term VARCHAR(30) NOT NULL,

    PRIMARY KEY (studentID, courseNumber, sectionNumber, term),

    FOREIGN KEY (studentID)
        REFERENCES Students(studentID)
        ON DELETE RESTRICT ON UPDATE RESTRICT,

    FOREIGN KEY (courseNumber, sectionNumber, term)
        REFERENCES Classes(courseNumber, sectionNumber, term)
        ON DELETE RESTRICT ON UPDATE RESTRICT
);

-- D6: one score per student/assignment; no Grades row means ungraded, unlike a score of zero.
-- D7: both composite foreign keys below share the same class columns.
CREATE TABLE Grades (
    studentID INT NOT NULL,
    courseNumber VARCHAR(20) NOT NULL,
    sectionNumber INT NOT NULL,
    term VARCHAR(30) NOT NULL,
    assignmentName VARCHAR(100) NOT NULL,
    points DECIMAL(8,2) NOT NULL,

    PRIMARY KEY (
        studentID,
        courseNumber,
        sectionNumber,
        term,
        assignmentName
    ),

    FOREIGN KEY (studentID)
        REFERENCES Students(studentID)
        ON DELETE RESTRICT ON UPDATE RESTRICT,

    -- D7: the assignment must belong to the class recorded on this grade.
    FOREIGN KEY (
        courseNumber,
        sectionNumber,
        term,
        assignmentName
    )
        REFERENCES Assignments(
            courseNumber,
            sectionNumber,
            term,
            name
        )
        ON DELETE RESTRICT ON UPDATE RESTRICT,

    -- D7: the student must be enrolled in that exact same class.
    FOREIGN KEY (
        studentID,
        courseNumber,
        sectionNumber,
        term
    )
        REFERENCES Enrolled(
            studentID,
            courseNumber,
            sectionNumber,
            term
        )
        ON DELETE RESTRICT ON UPDATE RESTRICT
);

CREATE INDEX idx_students_name ON Students (name, studentID);

CREATE INDEX idx_classes_term ON Classes (term, courseNumber, sectionNumber);

-- D8: one SQL row per enrolled student/category, including empty categories.
CREATE OR REPLACE VIEW category_scores AS
SELECT e.studentID, e.courseNumber, e.sectionNumber, e.term,
       c.name AS categoryName, c.weight,
       COALESCE(SUM(a.pValue), 0) AS possible,
       COALESCE(SUM(CASE WHEN g.points IS NOT NULL THEN a.pValue ELSE 0 END), 0) AS attempted,
       COALESCE(SUM(g.points), 0) AS earned
FROM Enrolled e
JOIN Categories c ON c.courseNumber = e.courseNumber
 AND c.sectionNumber = e.sectionNumber AND c.term = e.term
LEFT JOIN Assignments a ON a.courseNumber = c.courseNumber
 AND a.sectionNumber = c.sectionNumber AND a.term = c.term AND a.categoryName = c.name
LEFT JOIN Grades g ON g.studentID = e.studentID AND g.courseNumber = a.courseNumber
 AND g.sectionNumber = a.sectionNumber AND g.term = a.term AND g.assignmentName = a.name
GROUP BY e.studentID, e.courseNumber, e.sectionNumber, e.term, c.name, c.weight;

-- D8: separate eligible-weight denominators implement the two exclusion rules.
-- DECIMAL casts retain fractional precision; round only in the output formatter.
CREATE OR REPLACE VIEW student_scores AS
SELECT e.studentID, e.courseNumber, e.sectionNumber, e.term,
       COALESCE(100 * SUM(CASE WHEN c.possible > 0
                    THEN c.weight * (CAST(c.earned AS DECIMAL(60,30)) / c.possible) ELSE 0 END)
         / NULLIF(SUM(CASE WHEN c.possible > 0 THEN c.weight ELSE 0 END), 0), 0) AS total_grade,
       100 * SUM(CASE WHEN c.attempted > 0
                    THEN c.weight * (CAST(c.earned AS DECIMAL(60,30)) / c.attempted) ELSE 0 END)
         / NULLIF(SUM(CASE WHEN c.attempted > 0 THEN c.weight ELSE 0 END), 0) AS attempted_grade
FROM Enrolled e
LEFT JOIN category_scores c ON c.studentID = e.studentID AND c.courseNumber = e.courseNumber
 AND c.sectionNumber = e.sectionNumber AND c.term = e.term
GROUP BY e.studentID, e.courseNumber, e.sectionNumber, e.term;

-- Assemble student report rows in SQL so the application query stays small.
CREATE OR REPLACE VIEW student_grade_report AS
WITH selected AS (
    SELECT r.*, s.username,
           COUNT(*) OVER (PARTITION BY r.courseNumber, r.sectionNumber, r.term, s.username) AS username_matches
    FROM student_scores r JOIN Students s USING (studentID)
), categories AS (
    SELECT c.*, s.username
    FROM category_scores c
    JOIN selected s USING (studentID, courseNumber, sectionNumber, term)
    WHERE s.username_matches = 1
)
SELECT c.studentID, c.courseNumber, c.sectionNumber, c.term, c.username,
       0 AS final_row, c.categoryName AS category, 0 AS row_order,
       'assignment' AS row_type, a.name AS assignment,
       a.pValue AS max_points, g.points AS grade,
       NULL AS earned, NULL AS possible, NULL AS attempted, NULL AS weight,
       NULL AS total_grade, NULL AS attempted_grade
FROM categories c
JOIN Assignments a ON a.courseNumber = c.courseNumber AND a.sectionNumber = c.sectionNumber
  AND a.term = c.term AND a.categoryName = c.categoryName
LEFT JOIN Grades g ON g.studentID = c.studentID AND g.courseNumber = a.courseNumber
  AND g.sectionNumber = a.sectionNumber AND g.term = a.term AND g.assignmentName = a.name
UNION ALL
SELECT studentID, courseNumber, sectionNumber, term, username,
       0, categoryName, 1, 'subtotal', NULL, NULL, NULL,
       earned, possible, attempted, weight, NULL, NULL
FROM categories
UNION ALL
SELECT studentID, courseNumber, sectionNumber, term, username,
       1, NULL, 2, 'overall', NULL, NULL, NULL, NULL, NULL, NULL, NULL,
       total_grade, attempted_grade
FROM selected WHERE username_matches = 1;
