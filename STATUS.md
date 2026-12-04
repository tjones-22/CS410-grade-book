# Gradebook command TODOs

## New commands to implement

- [ ] `show-categories` — list the selected class's categories, configured
  weights, and rescaled percentages. Calculate percentages in SQL.
- [ ] `show-assignments` — list assignments grouped by category, including
  descriptions, maximum points, and each category's total possible points.
  Calculate subtotals in SQL.
- [ ] `show-students [<string>]` — list only enrolled students; optionally filter
  usernames or names by a case-insensitive substring.
- [ ] `grade <assignment> <username> <points>` — insert or replace a grade.
  Require an assignment and enrollment in the selected class. Reject negative
  points; allow extra credit with a warning showing the assignment maximum.
  Preserve D7. Verify replacement grades, zero scores, and rejected unenrolled
  students with JUnit 5 tests.
- [ ] `student-grades <username>` — use one SQL query to return every assignment
  grouped by category, a grade or `ungraded` marker, category subtotals and
  weights, and both total and attempted grades. Calculate possible, attempted,
  and earned points in SQL. Exclude empty categories from both figures; exclude
  nonempty but unattempted categories only from attempted grade. Rescale weights
  separately for each figure. For no grades, display `0.00` total and `n/a`
  attempted. Round only at display. Test the assignment's `45.45` total / `85.00`
  attempted example and all excluded-category cases with JUnit 5.
- [ ] `gradebook` — use one SQL query to return every enrolled student's username,
  student ID, name, total grade, and attempted grade, ordered by last name.
  Resolve last-name ordering because the current schema stores a combined name.
  Reuse the same SQL calculation rules as `student-grades`, including students
  with no grades. Java must only format the query results. Add JUnit 5 tests
  covering ordering and matching results between both reports.
