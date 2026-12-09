# CS 410 - Gradebook

## Start MySQL with Docker Compose

Requires Docker Desktop running, Docker Compose v2 or later, and Java 21 for
running the application. The database uses the official Docker Hub
[`mysql:8.4` image](https://hub.docker.com/_/mysql).

Open Docker Desktop and wait until its engine is running. Open a terminal in
this project directory (the folder containing `docker-compose.yml`, with the
schema at `resources/schema.sql`). You do not need to start your native MySQL server.

### First startup

1. Create your local environment file if one does not already exist:

   ```dotenv
   # Docker administrator account
   MYSQL_ROOT_PASSWORD='choose-a-root-password'

   # Account shared by Docker and the Java application
   DB_USER=gradebook
   DB_PASSWORD='choose-an-application-password'

   MYSQL_PORT=3307
   DB_URL="jdbc:mysql://127.0.0.1:${MYSQL_PORT}/university?allowPublicKeyRetrieval=true&useSSL=false"
   ```

   `.env` is ignored by Git; commit only `.env.example`. Keep passwords single-quoted and avoid a
   literal single quote in their value. Do not add trailing backslashes to lines.

   | Variable | Purpose |
   | --- | --- |
   | `MYSQL_ROOT_PASSWORD` | Initial administrator password for this Docker database. |
   | `DB_USER` | Application account created by MySQL; use `gradebook`, not `root`. |
   | `DB_PASSWORD` | Initial application account password; also read by Java. |
   | `MYSQL_PORT` | Published local port; defaults to `3307` to avoid native MySQL on `3306`. |
   | `DB_URL` | JDBC connection URL; derives its port from `MYSQL_PORT`. |

2. Start MySQL and wait for the schema and application account to be ready:

   ```sh
   docker compose config --quiet
   docker compose up -d --wait --wait-timeout 180 mysql

   ```

   The first command checks the configuration without printing passwords. The
   second pulls the image if needed, creates the container and persistent data
   volume, runs `resources/schema.sql` on the empty volume, and waits for MySQL to be ready..

   Compose reads `.env` automatically and passes the required values to MySQL;
   you do not need to source `.env` just to start Docker.
   The service binds only to `127.0.0.1`; the default address is
   `127.0.0.1:3307`, database `university`. These are local development settings.


### Apply changes to resources/schema.sql

The application expects the current `resources/schema.sql`. When the schema changes,
recreate this project's Docker database rather than upgrading an older schema:

```sh
./reset-db.sh
```

**This deletes every record in this project's Docker database volume.** The
script checks the Compose configuration, removes the container and data volume,
then starts MySQL and waits while it initializes all tables/views from the
current `resources/schema.sql`. It uses the credentials in `.env` for the fresh accounts.
It does not delete or recreate your separate native MySQL installation.

The equivalent commands are:

```sh
docker compose down --volumes
docker compose up -d --wait --wait-timeout 180 mysql
```

A normal `docker compose up`, restart, or application launch does not reload the
schema or erase records. Run the reset script explicitly after schema edits.
Re-enter any needed data afterward; there is no schema-upgrade procedure in this
project. Rebuild with `./build.sh` as well if the Java source or report SQL changes.

## Sample database dump

`dump.sql` is a complete MySQL 8.4 `mysqldump` of the schema, reporting views,
and fictional sample data. It includes CS410 section 1 in Fall 2026 (`Fa26`),
CS310 section 1 in Fall 2026, and CS350 section 1 in Spring 2026 (`Sp26`):
12 students, 27 enrollments, 17 assignments, and 135 recorded grades.

The file was generated directly by `mysqldump`, following the database backup
and restore method in the [MySQL manual](https://dev.mysql.com/doc/refman/9.7/en/mysqldump.html).

**Importing replaces the existing tables and data in `university`.** The dump
includes the database and views, so it can also initialize an empty MySQL 8.4
server without first loading `resources/schema.sql`. It contains no database
accounts or passwords. Normal startup and `reset-db.sh` load only the schema;
import the dump explicitly when you want sample data.

After building and starting the application, try:

```text
select-class CS410 Fa26 1
gradebook
student-grades jbrooks
student-grades hdavis
```



## Scripts

Run these scripts from the project directory on macOS/Linux, or in Git Bash/WSL.

| Command | Purpose | Requirements |
| --- | --- | --- |
| `./build.sh` | Compile all application Java files for Java 21, package the report SQL resources, and create `build/gradebook.jar`. Uses the vendored JARs in `lib/`; no database connection is required. | JDK 21 or later. |
| `./test.sh` | Build the application and run the JUnit 5 suite against a separate, temporary MySQL container. Automatically remove the test container and volume afterward; save reports in `build/test-reports/`. Your normal database is unchanged. | JDK 21+, Docker Desktop running, and a configured `.env`. |
| `./reset-db.sh` | Delete this project's Docker database volume, then recreate the database from the current `resources/schema.sql` and wait until MySQL is ready. Use after schema changes. | Docker Desktop running and a configured `.env`. |

**`reset-db.sh` permanently deletes all records in this project's Docker database.**
Normal builds and application launches do not reset the database.

To build and run the application:

```sh
./build.sh
java -jar build/gradebook.jar
```

Keep `lib/` in place beside `build/`, and start the normal database with
`docker compose up -d --wait --wait-timeout 180 mysql` before running Java.

## Build and run Java with .env

With JDK 21 or later installed, build from a clean checkout with one command:

```sh
./build.sh
```

The script compiles the Java sources for Java 21 and creates
`build/gradebook.jar`. It uses the vendored MySQL Connector/J, dotenv-java, and JLine
JARs in `lib/`; no Maven, Gradle, network download, `.env`, or running database
is needed to build. The script runs with a POSIX shell on macOS/Linux (or Git
Bash/WSL on Windows). Generated build files are ignored by Git.

Start the Docker database as above, configure `.env`, and run from the project
directory:

```sh
java -jar build/gradebook.jar
```

Keep `lib/` alongside the project's `build/` directory: the executable JAR's
manifest references those vendored dependencies. Rebuild after source changes.

The application reads `.env` directly using
[dotenv-java 3.2.0](https://github.com/cdimascio/dotenv-java). No `source` or
`export` commands are required. Both dotenv-java and the MySQL driver are
included in `lib/` and are added to the classpath by the build/manifest.

## Interactive shell

Interactive terminals use [JLine 3](https://github.com/jline/jline3) for a cyan
prompt showing the selected course, term, and section; command highlighting;
and styled table headings with column separators. Press Tab to complete a
command (also after `help`), use Up/Down to recall commands, and use the arrow
keys to edit input. Ctrl-C cancels the current line; Ctrl-D exits.
History lasts only for the current session. Set `NO_COLOR=1` to disable colors.
Piped input uses the plain-text shell, with the same commands and validation.

JLine **3.30.17**, using its Java 8–21 compatible `jdk8` artifact, is vendored
as `lib/jline-3.30.17-jdk8.jar`; its BSD license is in `lib/JLINE-LICENSE.txt`.
No Maven, Gradle, or network download is required to build or run the shell.

## Connection settings

Set nonempty `DB_URL`, `DB_USER`, and `DB_PASSWORD` values in `.env`.
`Database.connect()` expands `${MYSQL_PORT}` in the JDBC URL (default `3307`)
and supports single- or double-quoted values. Missing or malformed configuration
prints a startup error without exposing file contents. Other variable references
are not expanded by Java. Existing shell variables take precedence; unset any
old `DB_URL`, `DB_USER`, `DB_PASSWORD`, or `MYSQL_PORT` exports once if needed.

## Source layout

```text
src/main/java/       Application Java source files (including Main.java)
src/test/java/       JUnit 5 test source files
resources/schema.sql Database schema and reporting views
resources/sql/      Packaged SQL for student-grades and gradebook
lib/                Vendored application dependencies
tests/lib/          Vendored JUnit runner
build/              Generated JAR, test classes, reports, and build output
```

Keep `.env` in the project root and run scripts there. `./build.sh` discovers
application sources recursively under `src/main/java`; `./test.sh` discovers
tests under `src/test/java`. Docker mounts `resources/schema.sql` at
`/docker-entrypoint-initdb.d/01-schema.sql` for fresh database initialization.
The executable JAR remains `build/gradebook.jar`; run it with
`java -jar build/gradebook.jar` from the project root.

The build scripts configure source paths, dependencies, and SQL resources.
Java classes remain in their existing default package, so the source move does
not change imports or the `Main` entry point.

## Code organization

Each class has Javadoc describing what it manages:

| Class | Responsibility |
| --- | --- |
| `Main` | Open/close application resources and start the command shell. |
| `Database` | Read connection settings from `.env` and create JDBC connections. |
| `CommandShell` | Dispatch inline commands, validate arguments, and track the selected class. |
| `CommandParser` | Tokenize one line with quoted/escaped arguments. |
| `ShellInput` | Supply command lines to the shell from terminal or plain input. |
| `TerminalConsole` | JLine prompt styling, editing, completion, and session history. |
| `CommandHelp` | Document required commands and clearly mark pending commands. |
| `DatabaseErrors` | Translate SQL failures into concise `error:` messages. |
| `ClassTable` | SQL operations on `Classes` (D1). |
| `CategoryTable` | SQL operations on `Categories` (D2). |
| `AssignmentTable` | SQL operations on `Assignments` (D3). |
| `StudentTable` | Lock/look up student identities and create/update names in `Students` (D4). |
| `EnrollmentTable` | Enrollment inserts and roster queries (D5). |
| `GradebookService` | Transactions and business rules involving multiple tables. |
| `GradeReportTable` | Single-query SQL reports for student detail and the class gradebook. |
| `ConsoleOutput` | Format live query results for the terminal. |
| `ClassKey` | Represent and bind the course/section/term key. |
| `ResultHandler` | Let a formatter read results before JDBC resources close. |

Table table classes share one connection and do not commit or close it.
`GradebookService` creates a class with its first category atomically, creates
or reuses a student with enrollment atomically, and protects the last category
when deleting. These operations must go through the service so rollback covers
all participating tables. Read queries can still join related tables, as the
roster query does. Academic data remains in MySQL; only the current selection
and transient query results are held in Java.

Existing commands and `show-students` use the assignment's one-line syntax.
Category/assignment listing commands and grade entry remain TODOs in `STATUS.md`.
`student-grades` and `gradebook` now calculate grades entirely in SQL and display
both figures. D7 remains enforced by the schema's foreign keys.

### Run the JUnit 5 tests

With Docker Desktop running and `.env` configured, run:

```sh
./test.sh
```

This builds the application, compiles the tests, creates a separate MySQL
container with its own volume and an available local port, and runs **58 JUnit
Jupiter tests**. It removes that test container and volume automatically on
success or failure. Your normal Docker database is not used or changed. Test
reports are written to `build/test-reports/`; a test/build/startup failure returns
a nonzero exit status.

The suite uses JUnit **5.11.4** via the vendored
`tests/lib/junit-platform-console-standalone-1.11.4.jar`, following the
[JUnit Console Launcher documentation](https://docs.junit.org/5.11.4/user-guide/#running-tests-console-launcher).
No Maven, Gradle, or test dependency download is required. The runner is a
test-only dependency and is not added to the application JAR's manifest.

The JUnit suites cover parser escaping/quoting; every existing command's inline
arguments; enrollment counts; chronological/ambiguous class selection; validation
and SQL-looking text; student name updates and rollback; persistence through a
second connection; SQL/runtime transaction failures; D7; ResultSet cleanup; both
grade reports; all category-exclusion rules; precision; surname ordering; and
one-query-per-report execution.
The test script sets `DB_TEST_URL`/`DB_URL` to its temporary server; no manual
shell exports are needed. Running the test class directly requires those URLs
to explicitly identify a disposable database.

## Commands

Enter one complete command per line. Put arguments containing spaces in double
quotes. Within arguments, `\"` represents a literal quote and `\\` a literal
backslash. Blank lines are ignored; invalid input prints `error:` and returns
to the prompt. Each successful mutation confirms its result.

| Command | Behavior |
| --- | --- |
| `new-class <course> <term> <section> "<description>"` | Create and select a class, together with an empty `General` category of weight 100. Duplicate class keys fail. |
| `list-classes` | List every class and its enrollment count, ordered by stored term then course. |
| `select-class <course> [<term>] [<section>]` | Choose an exact section or the unique section in the latest matching term. Ambiguity lists candidates; failed selections preserve the previous class. |
| `show-class` | Show the active class and enrollment count, followed by its existing categories, assignments, and roster. Error if no class is selected. |
| `add-category <name> <weight>` | Add a class-unique category with strictly positive weight. |
| `add-assignment <name> <category> <points> "<description>"` | Add a class-unique assignment in an existing category of that class. Maximum points must be positive; description is last. |
| `add-student <username> <student-id> <last> <first>` | Create/reuse a global student identity and enroll atomically. A changed name is updated with an old/new warning after commit. The ID must match an existing username. |
| `add-student <username>` | Enroll an existing student without creating or renaming one. Unknown usernames and duplicate enrollment fail. |
| `show-students [<string>]` | List enrolled students in the active class, or search names/usernames by a case-insensitive literal substring. Quote search text containing spaces. |
| `student-grades <username>` | Show every assignment, category subtotals, and total/attempted grades for one enrolled student, using one query. |
| `gradebook` | Show all enrolled student identities and total/attempted grades, ordered by surname, using one query. |
| `help [<command>]` | List all required commands or explain one. Commands still pending are explicitly marked as not implemented. |
| `exit` / `quit` | Close resources and exit; end-of-input works the same way. |

`new-class` accepts academic terms `WiYY`, `SpYY`, `SuYY`, or `FaYY` (case
insensitive), such as `Fa26`. Latest-term selection compares the two-digit year
first, then winter/spring/summer/fall within that year; it assumes one century.
Explicit `select-class` term lookup also supports legacy stored term strings.
All class-scoped commands need a selected class; `new-class` selects its new
class automatically.

The initial `General` category keeps D2 satisfied without extra arguments. Leave
it empty when using your own categories. Both implemented grade reports exclude
empty categories when rescaling weights, as required by the assignment.

Student names are stored as `first + " " + last` in the existing `Students.name`
column, with a combined maximum of 100 characters. The explicit surname is also
stored in `Students.lastName` for correct sorting, including multiword surnames.
Rows inserted directly through SQL with no surname data sort by their final
name token; supply the explicit surname for multiword surnames. Both student
argument forms look up by username. A duplicate enrollment rolls back name changes and emits no name
update warning. Username uniqueness is maintained by the transactional application
workflow; the schema's removed username UNIQUE rule has not been reintroduced.
Direct SQL can still introduce duplicate usernames; the application rejects an
ambiguous username rather than choosing an arbitrary identity.

Example (each line is a complete command):

```text
new-class CS410 Fa26 1 "Databases"
add-category homework 40
add-category exam 60
add-assignment "HW 1" homework 100 "First homework"
add-student tristan 2001 Jones Tristan
list-classes
show-class
help add-student
quit
```

After restarting, select the class again before inspecting its records:

```text
select-class CS410
show-class
quit
```

## SQL grade reports

Rebuild with `./build.sh`, then use the normal shell:

```text
select-class CS410
student-grades tristan
gradebook
```

Both commands require an active class. `student-grades` rejects unknown or
unenrolled students and ambiguous enrolled usernames. `gradebook` retains all
enrolled students, including those without grades; an empty roster prints
`(none)`. Each executes exactly one reporting query (the views are part of that
query). The build packages fixed SQL resources in the executable JAR.

Each student report shows assignments grouped by category; `ungraded` identifies
missing grade rows, while a real zero displays `0.00`. Category `subtotal` rows
show earned, possible, attempted, and weight. The final `overall` row shows both
grade figures. The class report returns both figures on every student row.
Only the formatter rounds DECIMAL values, using HALF_UP to two places.
No grade totals, averages, or weight rescaling are calculated in Java.

The `grade` shell command remains pending. Existing database grades and grades
inserted through SQL are immediately reflected in these reports. The JUnit
fixtures load grades directly into a disposable server to exercise the reports.

### Shared view definitions

These are the complete view definitions from `resources/schema.sql`:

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
```

`category_scores` sums all assignment maxima as possible points, maxima only
for recorded grades as attempted points, and scores as earned points. A recorded
zero remains an attempt. `student_scores` divides each category's earned points
by possible points for total, or by attempted points for attempted grade. Each
figure has its own sum of eligible weights: assignment-free categories are
excluded from both; categories with assignments but no attempts stay in total
with zero contribution and are excluded only from attempted. Weights need not
sum to 100. A student without grades has total 0.00 and attempted NULL (`n/a`).
The views contain no intermediate `ROUND`; high-scale DECIMAL arithmetic keeps
fractional precision until display.

### student-grades query, in full

Parameters are course, section, term, and username, in that order:

```sql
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
```

The CTE chain returns assignment rows, one subtotal for each category (including
empty categories), and one overall row, all within the same query. It selects
one enrolled identity and uses the shared views for the independent exclusion
and rescaling rules above. Even a student with no assignments receives an overall
0.00/`n/a` row. Missing assignment scores are NULL; the formatter marks them
`ungraded` without treating them as recorded zero attempts.

### gradebook query, in full

Parameters are course, section, and term, in that order:

```sql
SELECT s.username, s.studentID, s.name, r.total_grade, r.attempted_grade
FROM student_scores r JOIN Students s USING (studentID)
WHERE r.courseNumber = ? AND r.sectionNumber = ? AND r.term = ?
ORDER BY COALESCE(NULLIF(s.lastName, ''), SUBSTRING_INDEX(TRIM(s.name), ' ', -1)),
         s.name, s.username, s.studentID
```

The student score view starts from enrollment, so no-grade students stay in the
class report. It uses the same eligibility rules and separate weight denominators
as `student-grades`; empty categories affect neither figure, and wholly
unattempted nonempty categories affect total only. The final query adds student
identities and surname ordering. No Java pass recalculates the returned grades.
The reference fixture yields **45.45 total / 85.00 attempted** in both reports.
