WITH selected AS (
    SELECT r.*, s.username
    FROM student_scores r JOIN Students s USING (studentID)
    WHERE r.courseNumber = ? AND r.sectionNumber = ? AND r.term = ? AND s.username = ?
), categories AS (
    SELECT c.* FROM category_scores c
    JOIN selected s USING (studentID, courseNumber, sectionNumber, term)
    WHERE (SELECT COUNT(*) FROM selected) = 1
), report AS (
    SELECT 0 AS final_row, c.categoryName AS category, 0 AS row_order,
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
    SELECT 0, categoryName, 1, 'subtotal', NULL, NULL, NULL,
           earned, possible, attempted, weight, NULL, NULL
    FROM categories
    UNION ALL
    SELECT 1, NULL, 2, 'overall', NULL, NULL, NULL, NULL, NULL, NULL, NULL,
           total_grade, attempted_grade
    FROM selected WHERE (SELECT COUNT(*) FROM selected) = 1
)
SELECT row_type, category, assignment, max_points, grade,
       earned, possible, attempted, weight, total_grade, attempted_grade
FROM report
ORDER BY final_row, category, row_order, assignment
