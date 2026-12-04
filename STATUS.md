# Gradebook command TODOs

Based on `CommandShell.java`, the table repositories, `GradebookService.java`,
and the assignment's command reference. Commands marked as present below still need the listed changes to
match the final specification.

## Commands already present

- [x] Basic `new-class`, `list-classes`, `select-class`, and `show-class`.
- [x] Basic `add-category`, `add-assignment`, and `add-student`.
- [x] Basic `help`, `quit`, `exit`, and end-of-input handling.
- [x] JDBC connection reads `.env` directly.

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
  Keep the D7 foreign keys as the database-level protection against grades for
  students outside the assignment's class.
- [ ] `student-grades <username>` — use one SQL query to return every assignment
  grouped by category, a grade or `ungraded` marker, category subtotals and
  weights, and both total and attempted grades.
- [ ] `gradebook` — use one SQL query to return every enrolled student's username,
  student ID, name, total grade, and attempted grade, ordered by last name.

## Existing commands to finish

- [ ] `new-class <course> <term> <section> "<description>"` — accept the documented
  arguments on one line instead of additional prompts. Decide how to create the
  first category atomically to preserve D2 without adding required arguments.
- [ ] `list-classes` — include each class's enrollment count; retain term/course
  ordering.
- [ ] `select-class <course> [<term>] [<section>]` — support omitted term/section.
  Without a term, choose the most recent academic term. If several sections
  match, print an error listing candidates instead of selecting arbitrarily.
- [ ] `show-class` — include the selected class's enrollment count and report
  an error when no class is selected.
- [ ] `add-category <name> <weight>` — accept inline arguments and reject zero
  weights as well as negative weights.
- [ ] `add-assignment <name> <category> <points> "<description>"` — accept inline
  arguments in exactly this order, with the quoted description last. Preserve
  positive-point validation and class/category ownership checks.
- [ ] `add-student <username> <student-id> <last> <first>` — accept the required
  argument order. Reuse an existing student, update changed names, and print a
  warning showing the old and new name. Keep creation/name changes/enrollment
  atomic so an enrollment failure rolls everything back.
- [ ] `add-student <username>` — enroll an existing student without creating a
  student from a bare unknown username. Reject duplicate enrollment.
- [ ] `help [<command>]` — list every required command and provide usage/details
  for one requested command.

## Shared command infrastructure

- [ ] Parse one complete command per line, including double-quoted arguments
  containing spaces, and validate required/optional argument counts.
- [ ] Return a one-line message beginning with `error:` for bad arguments,
  unknown commands, missing class selection, and database constraint errors;
  return to the prompt without a stack trace.
- [ ] Format all tabular output with aligned columns.
- [ ] Keep every user-supplied SQL value in a `PreparedStatement` parameter.
- [ ] Keep multi-statement mutations transactional and confirm successful writes.
- [x] Separate the command shell, table repositories, transaction service, and
  output formatter; keep `Main` small and `Database` connection-only.
- [ ] Resolve last-name ordering for `gradebook`; the current schema stores only
  one combined `Students.name` field. Keep student IDs and usernames globally
  unique when implementing student lookup; the username UNIQUE rule was removed.

## Reporting rules to implement in SQL

- [ ] Calculate possible, attempted, and earned points per student/category.
  An absent grade is ungraded; a recorded zero still counts as attempted work.
- [ ] Total grade: use earned / possible and count ungraded work as zero.
- [ ] Attempted grade: use earned / attempted.
- [ ] Exclude a category with no assignments from both figures and rescale the
  remaining weights separately for each figure.
- [ ] Exclude a category with assignments but nothing attempted only from the
  attempted figure; keep it in total with zero contribution.
- [ ] For a student with no grades, display `0.00` total and `n/a` or `—`
  attempted. Include such students in the gradebook.
- [ ] Round only displayed figures to two decimal places. Java must not compute
  sums, averages, weights, or rescaling.

## Command verification TODOs

- [ ] Reproduce the assignment example: `45.45` total and `85.00` attempted.
- [ ] Check empty categories, unattempted categories, no-grade students,
  recorded zero grades, extra credit, and replacement grades.
- [ ] Verify unknown commands, quoted arguments, ambiguous class selection,
  missing class selection, duplicate enrollment, and name-update rollback.
- [x] Verify the database rejects a grade when the student is enrolled only in
  another class/section (D7); covered by `tests/RefactorIntegrationTest.java`.
- [ ] Quit/restart the application and verify committed data is still present.

`GradebookService.deleteCategory()` is an existing helper, but it is not exposed
in the shell. A delete-category command is optional and is not needed for the
required command list.

Refactor verification passed against a separate MySQL 8.4 container: existing
command output matched the pre-refactor application; 12 JUnit 5 service/repository tests
cover rollback, enrollment, category deletion, result cleanup, and D7. Run
`./test.sh` to build and execute them against an automatically managed disposable
MySQL container.
Javadoc generation also passed. No new application commands were implemented.
