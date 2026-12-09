SELECT row_type, category, assignment, max_points, grade,
       earned, possible, attempted, weight, total_grade, attempted_grade
FROM student_grade_report
WHERE courseNumber = ? AND sectionNumber = ? AND term = ? AND username = ?
ORDER BY final_row, category, row_order, assignment
