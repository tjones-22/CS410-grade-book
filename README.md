# CS410 Gradebook

A Java 21 command-line gradebook backed by MySQL. Classes are identified by
course, section, and term; students can enroll in multiple classes. Grade totals
and weight rescaling are calculated in SQL.

## Team members and contributions

Contributions below are summarized from the repository's commit history.

| Team member | Contributions |
| --- | --- |
| Tristan Jones | Initial database connection and schema work; command loop and class/student workflows; table/service organization; SQL grade reports; build, test, and database-reset scripts; sample database dump; JLine shell integration. |
| Westley Foster | Category and assignment listing commands; grade-entry table/service/shell implementation; Javadoc documentation. |

## Setup, build, and run

### 1. Requirements

- JDK **21 or later**, with `java`, `javac`, and `jar` on `PATH`. The build targets Java 21.
- Docker Desktop running, with Docker Compose v2 (`docker compose`).
- MySQL **8.4**, supplied by the `mysql:8.4` image in `docker-compose.yml`. The sample dump was generated with MySQL **8.4.13**.
- A POSIX shell on macOS/Linux, or Git Bash/WSL on Windows. The commands below use POSIX shell syntax.

Run all commands from the repository root, containing `build.sh` and
`docker-compose.yml`. Application dependencies are already vendored in `lib/`:
MySQL Connector/J 26.10.0, dotenv-java 3.2.0, and JLine 3.30.17 (`jdk8` artifact,
compatible with Java 21). No Maven or Gradle installation is required. Docker
may need Internet access to download its MySQL image on first use.

### 2. Configure credentials

For a fresh checkout, copy the example configuration:

```sh
cp .env.example .env
```

Set `.env` to the following complete local development configuration. These
example passwords can be replaced with your own nonempty values before startup:

```dotenv
MYSQL_ROOT_PASSWORD='local-root-change-me'
DB_USER=gradebook
DB_PASSWORD='local-gradebook-change-me'
MYSQL_PORT=3307
DB_URL="jdbc:mysql://127.0.0.1:${MYSQL_PORT}/university?allowPublicKeyRetrieval=true&useSSL=false"
```

Compose creates `university` and the `gradebook` application account. The Java
application reads `.env` directly; no `source` or `export` command is necessary.
Keep passwords single-quoted without embedded single quotes or trailing
backslashes. `.env` is ignored by Git. Existing environment variables override
file values; unset old `DB_URL`, `DB_USER`, `DB_PASSWORD`, or `MYSQL_PORT` exports
if they point elsewhere. Java expands only `${MYSQL_PORT}` in `DB_URL`.

The database binds to `127.0.0.1:3307`, avoiding a native MySQL server on port
3306. If 3307 is occupied, change `MYSQL_PORT`; the example JDBC URL follows it.
Changing passwords in `.env` does not update accounts already stored in an
existing MySQL volume. Use the reset procedure below for a fresh database.

### 3. Start MySQL and load the schema

```sh
docker compose config --quiet
docker compose up -d --wait --wait-timeout 180 mysql
```

On an empty data volume, Compose automatically loads **`resources/schema.sql`**
(the project's `schema.sql`) through `/docker-entrypoint-initdb.d/01-schema.sql`.
It creates all six tables, indexes, and the reporting views. The health check
waits for the application account and `Grades` table to be available. Do not
import the schema a second time into the populated database: its table creation
statements do not drop existing tables.

To recreate this project's database from the current schema:

```sh
./reset-db.sh
```

**Reset deletes every record in this project's Docker database volume.** It
loads the schema only; import the sample dump afterward if desired. Normal
startup/restart preserves existing data and does not rerun the schema.

For a manual schema import into an otherwise empty MySQL 8.4 server, the SQL
file is self-contained and selects `university`:

```sh
mysql --user=root --password < resources/schema.sql
```

The remaining instructions use the Compose-created server and accounts.

### 4. Load the sample database dump

With the Compose database running:

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot' < dump.sql
```

**Import replaces the existing gradebook tables, views, and data in
`university`.** The dump includes schema and data, so it can also initialize an
empty server without first importing `resources/schema.sql`. It contains no
accounts or passwords. For a separate MySQL server, load it with
`mysql --user=root --password < dump.sql`.

The fictional sample data contains **12 students, 27 enrollments, 17 assignments,
and 135 grades**, covering three classes in two terms:

| Course | Section | Term | Description |
| --- | --- | --- | --- |
| CS410 | 1 | Fa26 | Databases, including relational design, SQL, transactions, and the gradebook project. |
| CS310 | 1 | Fa26 | Data Structures and Algorithms. |
| CS350 | 1 | Sp26 | Software Engineering. |

CS410 includes partially graded work for `jbrooks`, no recorded grades for
`hdavis`, and a recorded zero for `nwilliams`. Its Final category contains a
100-point exam with no attempts by anyone; Participation has no assignments (an explicitly configured sample category). Jordan
Brooks's grades display **49.18 total / 82.72 attempted**; Harper Davis displays
**0.00 total / n/a attempted**.

The submitted `dump.sql` was produced directly by `mysqldump` and verified by
restoring it into an empty disposable MySQL database. To regenerate it from the
running database, following the [MySQL mysqldump documentation](https://dev.mysql.com/doc/refman/9.7/en/mysqldump.html):

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysqldump -uroot --single-transaction --no-tablespaces --set-gtid-purged=OFF --databases university' > dump.sql
```

`--single-transaction` takes a consistent InnoDB snapshot, `--databases` includes
database selection/creation, and the other options omit tablespace and GTID
replication state. Regeneration exports the database's current contents.

### 5. Build and run

```sh
./build.sh
java -jar build/gradebook.jar
```

Keep `lib/` beside `build/`: the executable JAR references these vendored
libraries. Build output and compiled classes are ignored by Git. SQL report
resources are packaged into the JAR. Rebuild after changing Java or report SQL.

For a quick grading walkthrough with the sample database, enter:

```text
list-classes
select-class CS410 Fa26 1
show-class
show-categories
show-assignments
gradebook
student-grades jbrooks
student-grades hdavis
help grade
quit
```

Interactive terminals use JLine for the class-aware prompt, highlighting,
completion, and in-session history. Tab completes commands and command names
after `help`; Up/Down recalls input. `NO_COLOR=1` disables colors. Piped input
uses the plain-text command loop. Quit with `quit`, `exit`, or end-of-input.

### 6. Run the tests

```sh
./test.sh
```

With Docker Desktop running and `.env` configured, this builds the application,
compiles the JUnit 5.11.4 suites, and runs **71 tests** against a separate,
temporary MySQL container. It removes that container and volume on success or
failure. Reports go to `build/test-reports/`; failures return a nonzero exit
status. The normal development database is unchanged.

Integration tests also run directly from the editor with Docker Desktop running
and the project root as working directory. `TestDatabase` creates a separate
Compose project with generated credentials and an available port, shares it for
the JUnit run, and cleans it up afterward. This direct mode needs no `.env` or
manual environment variables. Startup logs go to `build/cs410-editor-*.log`.
When the script supplies `DB_TEST_URL`, it must match `DB_URL`; the extension
reuses that explicitly selected disposable database.

`.project`, `.classpath`, and `.settings/` describe the Java 21 project to
Eclipse/JDT language servers. Application classes compile to `build/eclipse/main`
and tests to `build/eclipse/test`. Import/open the project root; clean/reload the
Java language server workspace if old unresolved-class diagnostics remain.

## Create students before enrolling them

`create-student <username> <last> <first>` creates a student without requiring a
selected class or enrolling them. MySQL assigns the student ID and the shell
prints it. Duplicate usernames are rejected without renaming the existing
student. Names containing spaces can be quoted.

```text
create-student jdoe Doe Jane
create-student asmith Smith Alex
select-class CS410 Fa26 1
add-student jdoe
add-student asmith
```

Both original `add-student` forms keep their existing behavior, including the
explicit-ID form. A student created without enrollment cannot receive grades
until enrolled; D7 is unchanged.

`Students.studentID` now uses `AUTO_INCREMENT`. Existing installations can apply
the following one-time migration instead of resetting/importing the database;
it preserves all existing IDs, students, enrollments, and grades:

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot' < resources/migrations/001-auto-student-id.sql
```

Fresh schema initialization and the updated sample dump already include this
change. Rebuild with `./build.sh` before running the new command.

## Commands

Enter one complete command per line. Double-quote arguments containing spaces;
inside arguments, `\"` represents a literal quote and `\\` a literal backslash.
Class-scoped commands require a selected class. `new-class` also selects it.
The official term formats are `Fa00` (fall), `Sp00` (spring), and `Sm00`
(summer), where `00` is exactly two digits, such as `Fa26`, `Sp27`, or `Sm26`.
Both class creation and explicit term selection validate this format. Prefixes
are case-insensitive on input and stored/displayed as `Fa`, `Sp`, or `Sm`.
Within a year, terms run Spring → Summer → Fall. `Wi` and `Su` are not accepted.
New classes start with no categories; the requirements do not specify a default
category name. Add the categories and weights you want before adding assignments:

```text
new-class CS420 Sp27 1 "Example course"
add-category Homework 40
add-category Exams 60
add-assignment "HW 1" Homework 100 "First homework"
```

To remove old empty automatic General categories from an existing database,
apply the following migration. General categories containing assignments, or
configured with a weight other than the former default 100, are preserved:

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot' < resources/migrations/002-remove-empty-general.sql
```

| Command | Behavior |
| --- | --- |
| `new-class <course> <term> <section> "<description>"` | Create/select a class with no categories; add them explicitly with add-category. |
| `list-classes` | List class identities and enrollment counts. |
| `select-class <course> [<term>] [<section>]` | Select an exact class or the unique section in the latest matching academic term. |
| `show-class` | Show class details, categories, assignments, and roster. |
| `add-category <name> <weight>` | Add a class-unique category with positive weight. |
| `show-categories` | Show configured category weights and percentages of the sum of all configured weights. |
| `add-assignment <name> <category> <points> "<description>"` | Add an assignment with positive maximum points in an existing category. |
| `show-assignments` | List assignments grouped by category, including maximum points and category totals. |
| `create-student <username> <last> <first>` | Create an unenrolled student with a database-generated ID; no class selection required. |
| `add-student <username> <student-id> <last> <first>` | Create/reuse a student identity and enroll atomically; warn after a committed name change. |
| `add-student <username>` | Enroll an existing student in the selected class. |
| `show-students [<string>]` | List/search the selected class roster by name or username. |
| `grade <assignment> <username> <points>` | Insert/replace a grade; allow zero and extra credit, with an extra-credit warning. |
| `student-grades <username>` | Show assignment grades, category subtotals, and both overall grade figures. |
| `gradebook` | Show all enrolled students and both grade figures, ordered by surname. |
| `help [<command>]` | List commands or explain one command. |
| `quit` / `exit` | Close resources and exit. |

## Reporting queries and §4

Both reports execute one prepared SQL query and use the following three views
from `resources/schema.sql`. The complete view definitions are included here
because the weighting and category-exclusion rules live in these shared views.

```sql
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
```

`category_scores` begins with enrollment, so students without grades remain in
the report. For each category, `possible` sums all assignment maxima,
`attempted` sums maxima only where a grade row exists, and `earned` sums recorded
scores. A zero grade counts as an attempt; a missing grade row does not.
`student_scores` calculates a weighted average for each figure using its own
eligible-weight denominator. A category with **no assignments** (`possible = 0`)
is excluded from **both** grades. A category with assignments but **nothing
attempted by that student** (`attempted = 0`) remains in **total** at zero earned
points but is excluded from **attempted**. Each figure rescales the remaining
weights independently; weights need not sum to 100. Total is 0 when no possible
points exist; attempted is SQL NULL when nothing has been attempted, displayed
as `n/a`. DECIMAL arithmetic preserves fractional precision; Java rounds only
at display time to two decimal places with HALF_UP.

### student-grades

Source: [`resources/sql/student-grades.sql`](resources/sql/student-grades.sql).
The `?` parameters are course, section, term, and username, in that order.

```sql
SELECT row_type, category, assignment, max_points, grade,
       earned, possible, attempted, weight, total_grade, attempted_grade
FROM student_grade_report
WHERE courseNumber = ? AND sectionNumber = ? AND term = ? AND username = ?
ORDER BY final_row, category, row_order, assignment
```

For §4, this query filters the `student_grade_report` view to the active class
and username and orders its report rows. The view uses CTEs to join the shared
score views with student identities and categories. A window count excludes
usernames that identify multiple enrolled students within the same class.
A left join preserves ungraded assignments, and `UNION ALL` combines assignment
details, category subtotals, and the overall row. Empty categories retain their
subtotals but are excluded from both overall denominators. Nonempty categories
with no attempts count in total and are excluded only from attempted, through
the shared `student_scores` view. This remains one SQL statement with no grade
calculations in Java, including for students with no categories or grades.

Existing databases need the new view before running this query. Apply its
non-destructive definition (or initialize from the current schema/dump):

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot' < resources/migrations/003-student-grade-report-view.sql
```

### gradebook

Source: [`resources/sql/gradebook.sql`](resources/sql/gradebook.sql).
The `?` parameters are course, section, and term, in that order.

```sql
SELECT s.username, s.studentID, s.name, r.total_grade, r.attempted_grade
FROM student_scores r JOIN Students s USING (studentID)
WHERE r.courseNumber = ? AND r.sectionNumber = ? AND r.term = ?
ORDER BY COALESCE(NULLIF(s.lastName, ''), SUBSTRING_INDEX(TRIM(s.name), ' ', -1)),
         s.name, s.username, s.studentID
```

For §4, the query returns the same total and attempted figures as the student
report because it reads `student_scores`. It retains every enrolled student,
including those without grades, and orders identities by explicit surname,
falling back to the final name token when a surname is absent. The view excludes
assignment-free categories from both denominators; for each student it excludes
nonempty but wholly unattempted categories only from attempted. Both figures
therefore rescale the correct remaining weights independently. No averaging,
grade totals, or weight rescaling is performed in Java.

## Indexes

These are the indexes present in the schema and sample dump. Composite keys are
listed in column order; the three foreign-key support indexes are created by
InnoDB when the corresponding constraints are created.

| Table / index | Columns | Purpose |
| --- | --- | --- |
| `Students.PRIMARY` | `studentID` | Unique global student identity, with AUTO_INCREMENT for standalone creation; target for enrollment/grade references. |
| `Students.idx_students_name` | `name, studentID` | Supports name-leading ordered access; it does not accelerate the current `LOCATE` substring filters or computed surname sort. |
| `Classes.PRIMARY` | `courseNumber, sectionNumber, term` | Unique class identity and exact class lookup/reference. |
| `Classes.idx_classes_term` | `term, courseNumber, sectionNumber` | Supports the term/course/section listing order. Latest-term selection computes an academic rank and still requires its own ordering. |
| `Categories.PRIMARY` | `courseNumber, sectionNumber, term, name` | Enforces category-name uniqueness within a class and supports class/category joins. |
| `Assignments.PRIMARY` | `courseNumber, sectionNumber, term, name` | Enforces assignment-name uniqueness within a class and supports grade-to-assignment lookup. |
| `Assignments.courseNumber` | `courseNumber, sectionNumber, term, categoryName` | Supports the foreign key to Categories and class/category assignment lookups. |
| `Enrolled.PRIMARY` | `studentID, courseNumber, sectionNumber, term` | Prevents duplicate enrollment and supports student/class lookup and D7. |
| `Enrolled.courseNumber` | `courseNumber, sectionNumber, term` | Supports the class foreign key and class roster/count queries. |
| `Grades.PRIMARY` | `studentID, courseNumber, sectionNumber, term, assignmentName` | Allows one score per enrolled student/assignment and supports per-student report joins and grade upserts. |
| `Grades.courseNumber` | `courseNumber, sectionNumber, term, assignmentName` | Supports the assignment foreign key and class/assignment grade lookup. |

There is no username index or SQL UNIQUE constraint on usernames. Application
identity operations check for ambiguity; direct SQL can introduce duplicates.

## D7 enforcement

D7 is enforced by **two composite foreign keys on `Grades`**, not solely by
Java validation:

```sql
FOREIGN KEY (courseNumber, sectionNumber, term, assignmentName)
    REFERENCES Assignments(courseNumber, sectionNumber, term, name)
    ON DELETE RESTRICT ON UPDATE RESTRICT,
FOREIGN KEY (studentID, courseNumber, sectionNumber, term)
    REFERENCES Enrolled(studentID, courseNumber, sectionNumber, term)
    ON DELETE RESTRICT ON UPDATE RESTRICT
```

Both keys share the exact same course, section, and term columns. Consequently,
a grade must reference an assignment in that class and a student enrolled in
that same class. MySQL rejects cross-class assignments and unenrolled students
even for direct SQL inserts/updates with foreign-key checking enabled. RESTRICT
also prevents deleting/updating referenced parents into an invalid state. The
Grades primary key prevents duplicate scores for the same student/assignment.

The grade-entry service also checks the assignment and enrollment in the selected
class and performs the write in a transaction. The database constraints remain
the final enforcement layer. As with a normal mysqldump, `dump.sql` temporarily
disables foreign-key checks during restoration and restores the previous setting
afterward; normal application connections leave checking enabled. The test suite
includes a cross-class/unenrolled grade rejection test.

## Known limitations and implementation status

- All commands in the command table above have shell handlers. `grade`, `show-categories`, and `show-assignments` are implemented; older TODO entries in `STATUS.md` and some source comments have not yet been updated.
- The 71-test suite verifies parsing, class/student commands, transactions, D7, and both grade reports. Dedicated command tests also verify category percentages, assignment grouping/totals, class isolation, grade insertion/replacement, zero scores, extra-credit warnings, and invalid grade inputs. Interactive terminal behavior is checked separately from the JUnit suite.
- `show-categories` reports percentages across all configured categories, including empty ones. These are configured percentages; the reports apply §4's separate exclusion/rescaling rules for actual total and attempted grades.
- There is no general schema-upgrade framework. The standalone-student feature includes `resources/migrations/001-auto-student-id.sql`, empty-default removal includes `002-remove-empty-general.sql`, and the simplified report uses `003-student-grade-report-view.sql`; other schema changes may require a reset, which deletes existing data.
- Academic terms created through the shell must be `Fa00`, `Sp00`, or `Sm00`, with exactly two digits for the year. Automatic latest-term selection assumes all two-digit years are in one century. `list-classes` orders stored term strings; this is not a chronological academic-term sort.
- Usernames are not protected by a database UNIQUE constraint. Enrollment and student reports reject ambiguous identities, but the grade-entry lookup currently takes the first matching enrolled username if direct SQL has introduced duplicates.
- Positive maxima/weights and nonnegative grade inputs are validated by the shell, not SQL CHECK constraints. Direct SQL can bypass those validations. Extra-credit scores may exceed assignment maxima.
- Explicit surnames are stored for shell-created students. Imported rows without surname data use their final name token for gradebook ordering, which cannot identify every multiword surname correctly.
- No authentication, GUI, or general-purpose import/migration tooling is implemented. There are no shell commands to delete classes/categories/students/assignments, unenroll students, or remove a grade. Class selection and terminal history last only for the current process.
- JLine Ctrl-C cancellation failed a macOS pseudo-terminal smoke check: it can end the session instead of only clearing the line. `quit` and `exit` provide an explicit shutdown path.
- JDBC settings disable TLS and allow public-key retrieval for the local Docker server. The supplied configuration is for local grading/development.
