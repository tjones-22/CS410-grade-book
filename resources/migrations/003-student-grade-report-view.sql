USE university;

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
