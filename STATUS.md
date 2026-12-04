# Gradebook command TODOs

## New commands to implement

The checked command is implemented. The unchecked commands appear in help but
still return "not implemented yet". Completing a pending command requires its
query/business logic, argument validation, output, and shell handler.
Update its help text and add JUnit 5 tests when it is implemented.

- [ ] `show-categories` — list the selected class's categories, configured
  weights, and rescaled percentages.
  **Already available:** `CategoryRepository.list()` returns names and weights
  for the category display inside `show-class`.
  **Still needed:** extend/add a query that rescales weights to percentages in
  SQL; add a standalone shell handler that accepts no arguments, requires an
  active class, and formats the result. Test percentages and class scoping.

- [ ] `show-assignments` — list assignments grouped by category, including
  descriptions, maximum points, and each category's total possible points.
  **Already available:** `AssignmentRepository.list()` returns assignment
  details for `show-class`, currently ordered by assignment name.
  **Still needed:** group/order by category, calculate category possible-point
  subtotals in SQL, and define the display for empty categories. Add the
  no-argument, class-scoped shell handler and formatted output. Test grouping,
  subtotals, empty categories, and isolation between classes.

- [x] `show-students [<string>]` — implemented end to end. The shell accepts zero
  or one search argument, requires `activeClass()`, and calls
  `StudentRepository.listStudents(search, key, ConsoleOutput::rows)`.
  Empty search lists all students enrolled in the active class; a search matches
  names/usernames case-insensitively. Help and JUnit tests cover class scoping,
  quoted names, empty/no-match/literal searches, missing selection, and extra
  arguments. `show-class` retains its existing enrollment roster query.

- [ ] `grade <assignment> <username> <points>` — insert or replace a grade.
  **Already available:** the `Grades` table and its D7 foreign keys; no Java
  grade-writing repository/service method exists yet.
  **Still needed:** implement grade lookup/upsert and a three-argument,
  class-scoped handler. Require an assignment and student enrollment in that
  exact class. Reject negative points; allow extra credit with a warning showing
  the assignment maximum. Preserve D7 and make multi-statement work atomic.
  Confirm successful writes. Test new/replacement grades, zero scores, extra
  credit, negative input, unknown assignments, and unenrolled students in JUnit 5.

- [ ] `student-grades <username>` — show every assignment grouped by category,
  a grade or `ungraded` marker, category subtotals/weights, and both overall grades.
  **Already available:** the underlying class, category, assignment, enrollment,
  student, and grade tables. The complete reporting query does not exist yet.
  **Still needed:** implement one SQL query for the entire report and a
  one-argument, class-scoped shell handler that verifies the requested student.
  Calculate possible, attempted, and earned points in SQL. Exclude empty
  categories from both figures; exclude nonempty but unattempted categories only
  from attempted grade. Rescale weights separately for each figure. For no
  grades, display `0.00` total and `n/a` attempted. Round only at display; Java
  only formats results. Test the assignment's `45.45` total / `85.00` attempted
  example, recorded zeros, no grades, and all excluded-category cases in JUnit 5.

- [ ] `gradebook` — show every enrolled student's username, student ID, name,
  total grade, and attempted grade, ordered by last name.
  **Already available:** enrollment/identity queries and the underlying grade
  tables. Neither the class-wide grade query nor its calculations exists yet.
  **Still needed:** implement one SQL query using the same calculation rules as
  `student-grades`, retaining students without grades. Resolve last-name ordering
  because the schema currently stores a combined name. Add the no-argument,
  class-scoped shell handler and aligned output; Java only formats the result.
  Test ordering, empty rosters, no-grade students, class scoping, and agreement
  between both reports in JUnit 5.
