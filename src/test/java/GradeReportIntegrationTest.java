import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.extension.ExtendWith;

/** Verifies SQL-first grade reports, shell output, and all specified weighting edge cases. */
@ResourceLock("SYSTEM_OUT")
@ExtendWith(TestDatabase.class)
public class GradeReportIntegrationTest {
    private Connection connection;
    private GradeReportTable reports;
    private GradebookService service;
    private CategoryTable categories;
    private AssignmentTable assignments;
    private final ClassKey key = new ClassKey("TSTRPT", 1, "Fa26");
    private final ClassKey other = new ClassKey("TSTRPT", 2, "Fa26");

    // Build the exact worked example plus ungraded, zero-score, and extra-credit students.
    @BeforeEach void setUp() throws SQLException {
        connection = TestDatabase.connect();
        categories = new CategoryTable(connection);
        assignments = new AssignmentTable(connection);
        service = new GradebookService(connection, new ClassTable(connection), categories,
                new StudentTable(connection), new EnrollmentTable(connection));
        reports = new GradeReportTable(connection);
        service.createClass(key, "Grade report fixtures");
        categories.insert(key, "homework", new BigDecimal("40"));
        categories.insert(key, "exam", new BigDecimal("40"));
        categories.insert(key, "project", new BigDecimal("30"));
        categories.insert(key, "empty", new BigDecimal("999"));
        assignments.insert(key, "HW1", "First homework", new BigDecimal("100"), "homework");
        assignments.insert(key, "HW2", "Ungraded homework", new BigDecimal("100"), "homework");
        assignments.insert(key, "Midterm", "Midterm exam", new BigDecimal("100"), "exam");
        assignments.insert(key, "Project", "Project", new BigDecimal("100"), "project");
        service.addStudentToClass("rptalice", 1900000201, "Anderson", "Alice", key);
        service.addStudentToClass("rptbob", 1900000202, "Brown", "Bob", key);
        service.addStudentToClass("rptzero", 1900000203, "Chen", "Charlie", key);
        service.addStudentToClass("rptextra", 1900000204, "Gupta", "Grace", key);
        score(key, 1900000201, "HW1", "90");
        score(key, 1900000201, "Midterm", "80");
        score(key, 1900000203, "HW1", "0");
        score(key, 1900000204, "HW1", "105");
        score(key, 1900000204, "HW2", "100");
        score(key, 1900000204, "Midterm", "100");
        score(key, 1900000204, "Project", "100");
    }

    // Delete only this suite's fixtures and always close the JDBC session.
    @AfterEach void tearDown() throws SQLException {
        if (connection == null) return;
        try {
            for (String sql : new String[] {
                    "DELETE FROM Grades WHERE courseNumber = 'TSTRPT'",
                    "DELETE FROM Enrolled WHERE courseNumber = 'TSTRPT'",
                    "DELETE FROM Assignments WHERE courseNumber = 'TSTRPT'",
                    "DELETE FROM Categories WHERE courseNumber = 'TSTRPT'",
                    "DELETE FROM Classes WHERE courseNumber = 'TSTRPT'",
                    "DELETE FROM Students WHERE studentID BETWEEN 1900000201 AND 1900000210"}) execute(sql);
        } finally { connection.close(); }
    }

    // Both figures must reproduce the handout even with additional empty high-weight categories.
    @Test void workedExampleMatchesBothReports() throws SQLException {
        assertFigures("rptalice", "45.45", "85.00");
        Map<String, String[]> book = book(key);
        assertArrayEquals(new String[] {"45.45", "85.00"}, book.get("rptalice"));
    }

    // Detail includes every assignment, empty-category subtotals, and a final overall row.
    @Test void detailIncludesAssignmentsSubtotalsAndUngradedMarkers() throws SQLException {
        int[] counts = new int[3];
        reports.studentGrades("rptalice", key, rows -> {
            boolean overallSeen = false;
            while (rows.next()) {
                assertFalse(overallSeen, "The overall row must be last");
                switch (rows.getString("row_type")) {
                    case "assignment" -> {
                        counts[0]++;
                        if (rows.getBigDecimal("grade") == null) counts[1]++;
                    }
                    case "subtotal" -> {
                        counts[2]++;
                        if (rows.getString("category").equals("homework")) {
                            assertEquals("200.00", display(rows.getBigDecimal("possible")));
                            assertEquals("100.00", display(rows.getBigDecimal("attempted")));
                            assertEquals("90.00", display(rows.getBigDecimal("earned")));
                            assertEquals("40.00", display(rows.getBigDecimal("weight")));
                        }
                    }
                    case "overall" -> overallSeen = true;
                    default -> fail("Unknown detail row");
                }
            }
            assertTrue(overallSeen);
        });
        assertArrayEquals(new int[] {4, 2, 4}, counts);
    }

    // Two assignment-free categories must affect neither denominator.
    @Test void emptyCategoriesAreExcludedFromBothGrades() throws SQLException {
        categories.insert(key, "another-empty", new BigDecimal("999"));
        assertFigures("rptalice", "45.45", "85.00");
    }

    // Once a high-weight category has an assignment, it counts only against total until attempted.
    @Test void whollyUnattemptedCategoryStaysInTotalOnly() throws SQLException {
        assignments.insert(key, "EmptyWork", "Now nonempty", new BigDecimal("100"), "empty");
        assertFigures("rptalice", "4.51", "85.00");
    }

    // A wholly ungraded student still appears with zero total and undefined attempted grade.
    @Test void noGradesMeansZeroTotalAndUndefinedAttempted() throws SQLException {
        assertFigures("rptbob", "0.00", null);
        assertArrayEquals(new String[] {"0.00", null}, book(key).get("rptbob"));
    }

    // A zero row is a graded attempt and therefore yields a defined attempted result.
    @Test void recordedZeroIsAnAttempt() throws SQLException {
        assertFigures("rptzero", "0.00", "0.00");
    }

    // Maximum points, rather than assignment counts, determine attempted denominators.
    @Test void differentAssignmentMaximaUsePointsNotCounts() throws SQLException {
        execute("UPDATE Assignments SET pValue = 50 WHERE courseNumber = 'TSTRPT' AND name = 'HW1'");
        execute("UPDATE Assignments SET pValue = 150 WHERE courseNumber = 'TSTRPT' AND name = 'HW2'");
        assertFigures("rptalice", "45.45", "130.00");
    }

    // Extra credit remains above 100; all work attempted makes both figures equal.
    @Test void extraCreditIsNotCapped() throws SQLException {
        assertFigures("rptextra", "100.91", "100.91");
    }

    // Repeating fractions must remain unrounded inside SQL until formatting the final result.
    @Test void intermediateFractionsAreNotRounded() throws SQLException {
        execute("DELETE FROM Grades WHERE studentID = 1900000201 AND courseNumber = 'TSTRPT'");
        execute("UPDATE Assignments SET pValue = 3 WHERE courseNumber = 'TSTRPT'");
        score(key, 1900000201, "HW1", "1");
        score(key, 1900000201, "Midterm", "2");
        assertFigures("rptalice", "30.30", "50.00");
        reports.studentGrades("rptalice", key, rows -> {
            while (rows.next()) {
                if (rows.getString("row_type").equals("overall")) {
                    assertNotEquals(0, rows.getBigDecimal("total_grade").compareTo(new BigDecimal("30.30")));
                }
            }
        });
    }

    // No assignments still produces category subtotals and one overall row per enrolled student.
    @Test void noAssignmentsStillReportsEnrolledStudents() throws SQLException {
        execute("DELETE FROM Grades WHERE courseNumber = 'TSTRPT'");
        execute("DELETE FROM Assignments WHERE courseNumber = 'TSTRPT'");
        assertFigures("rptalice", "0.00", null);
        assertEquals(4, book(key).size());
    }

    // Defensive handling of administrator-created zero-category classes must not drop enrollment.
    @Test void noCategoriesStillReportsOverallGrades() throws SQLException {
        execute("DELETE FROM Grades WHERE courseNumber = 'TSTRPT'");
        execute("DELETE FROM Assignments WHERE courseNumber = 'TSTRPT'");
        execute("DELETE FROM Categories WHERE courseNumber = 'TSTRPT'");
        assertFigures("rptalice", "0.00", null);
        assertEquals(4, book(key).size());
    }

    // Empty class rosters return an empty table; a student enrolled elsewhere is not silently included.
    @Test void emptyRosterAndUnenrolledStudentAreHandled() throws SQLException {
        service.createClass(other, "Empty section");
        assertTrue(book(other).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> reports.studentGrades("rptalice", other, ConsoleOutput::gradeReport));
        assertThrows(IllegalArgumentException.class, () -> reports.studentGrades("missing", key, ConsoleOutput::gradeReport));
    }

    @Test void studentReportRejectsOnlyAmbiguousUsernamesWithinTheSelectedClass() throws SQLException {
        execute("INSERT INTO Students (studentID,name,username,lastName) VALUES (1900000206,'Other Alice','rptalice','Alice')");
        service.createClass(other, "Other section");
        execute("INSERT INTO Enrolled VALUES (1900000206,'TSTRPT',2,'Fa26')");
        // The same username in another class must not invalidate this student's report.
        assertFigures("rptalice", "45.45", "85.00");
        execute("INSERT INTO Enrolled VALUES (1900000206,'TSTRPT',1,'Fa26')");
        assertThrows(IllegalArgumentException.class,
                () -> reports.studentGrades("rptalice", key, ConsoleOutput::gradeReport));
    }

    // Class-scoped keys prevent similarly named assignments from contaminating another section.
    @Test void reportsNeverMixSections() throws SQLException {
        service.createClass(other, "Other section");
        service.addStudentToClass("rptalice", null, null, null, other);
        categories.insert(other, "homework", new BigDecimal("100"));
        assignments.insert(other, "HW1", "Other homework", new BigDecimal("10"), "homework");
        score(other, 1900000201, "HW1", "10");
        assertArrayEquals(new String[] {"100.00", "100.00"}, book(other).get("rptalice"));
        assertFigures("rptalice", "45.45", "85.00");
    }

    // Store explicit surname parts so a multiword surname sorts as a whole rather than by its final word.
    @Test void gradebookSortsByExplicitLastName() throws SQLException {
        service.addStudentToClass("rptmulti", 1900000205, "de la Cruz", "Amy", key);
        service.addStudentToClass("rptdalton", 1900000206, "Dalton", "Zoe", key);
        assertEquals(List.of("rptalice", "rptbob", "rptzero", "rptdalton", "rptmulti", "rptextra"),
                new ArrayList<>(book(key).keySet()));
    }

    // Direct SQL records without surname data retain a defensive final-token sorting fallback.
    @Test void namesWithoutSurnameDataRemainReadable() throws SQLException {
        execute("UPDATE Students SET name = 'Legacy Zulu', lastName = NULL WHERE studentID = 1900000201");
        assertEquals("rptalice", new ArrayList<>(book(key).keySet()).getLast());
        assertFigures("rptalice", "45.45", "85.00");
    }

    // A report method must execute only its one packaged query, including enrollment validation.
    @Test void eachReportExecutesExactlyOneQueryAndClosesResults() throws SQLException {
        AtomicInteger executions = new AtomicInteger();
        Connection observed = countingConnection(executions);
        GradeReportTable counted = new GradeReportTable(observed);
        ResultSet[] returned = new ResultSet[1];
        counted.studentGrades("rptalice", key, rows -> returned[0] = rows);
        assertEquals(1, executions.get());
        assertTrue(returned[0].isClosed());
        executions.set(0);
        counted.gradebook(key, rows -> returned[0] = rows);
        assertEquals(1, executions.get());
        assertTrue(returned[0].isClosed());
    }

    // Both shell handlers must format numbers to two places and show explicit ungraded/n/a markers.
    @Test void shellReportsShowBothFiguresAndMarkers() {
        String result = shell("select-class TSTRPT Fa26 1\nstudent-grades rptalice\nstudent-grades rptbob\ngradebook\n");
        assertTrue(result.contains("45.45"));
        assertTrue(result.contains("85.00"));
        assertTrue(result.contains("ungraded"));
        assertTrue(result.contains("n/a"));
        assertTrue(result.contains("0.00"));
        assertFalse(result.contains("45.4545"));
        assertFalse(result.contains("error:"));
    }

    // Arguments, class selection, and unknown usernames must fail through the normal shell error path.
    @Test void shellReportsValidateArgumentsAndSelection() {
        String result = shell("gradebook\nstudent-grades rptalice\nselect-class TSTRPT\ngradebook extra\nstudent-grades\nstudent-grades missing\nhelp gradebook\nhelp student-grades\n");
        assertTrue(result.contains("error: no class selected"));
        assertTrue(result.contains("error: usage: gradebook"));
        assertTrue(result.contains("error: usage: student-grades"));
        assertTrue(result.contains("error: student is not enrolled"));
        assertFalse(result.contains("not implemented yet"));
        assertFalse(result.contains("Exception in thread"));
    }

    // Compare all students' overall detail rows with their class-wide results.
    @Test void gradebookAndStudentReportsAgreeForEveryStudent() throws SQLException {
        for (Map.Entry<String, String[]> student : book(key).entrySet()) {
            assertFigures(student.getKey(), student.getValue()[0], student.getValue()[1]);
        }
    }

    // Write fixture grades with prepared parameters; grade-entry shell work is outside this feature.
    private void score(ClassKey owner, int id, String assignment, String points) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO Grades (courseNumber, sectionNumber, term, studentID, assignmentName, points)
                VALUES (?, ?, ?, ?, ?, ?)
                """)) {
            owner.bind(statement);
            statement.setInt(4, id);
            statement.setString(5, assignment);
            statement.setBigDecimal(6, new BigDecimal(points));
            statement.executeUpdate();
        }
    }

    // Assert the SQL-produced overall figures after rounding only for display/comparison.
    private void assertFigures(String username, String total, String attempted) throws SQLException {
        boolean[] found = {false};
        reports.studentGrades(username, key, rows -> {
            while (rows.next()) {
                if (rows.getString("row_type").equals("overall")) {
                    assertEquals(total, display(rows.getBigDecimal("total_grade")));
                    assertEquals(attempted, display(rows.getBigDecimal("attempted_grade")));
                    found[0] = true;
                }
            }
        });
        assertTrue(found[0]);
    }

    // Read ordered report values without recomputing any grade aggregates in Java.
    private Map<String, String[]> book(ClassKey owner) throws SQLException {
        Map<String, String[]> result = new LinkedHashMap<>();
        reports.gradebook(owner, rows -> {
            while (rows.next()) result.put(rows.getString("username"), new String[] {
                    display(rows.getBigDecimal("total_grade")), display(rows.getBigDecimal("attempted_grade"))});
        });
        return result;
    }

    // Format one already calculated value just as the console formatter does.
    private static String display(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    // Execute fixed fixture changes without interpolating user values.
    private void execute(String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) { statement.executeUpdate(); }
    }

    // Capture only console output and restore System.out even when the shell fails.
    private String shell(String commands) {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
             Scanner input = new Scanner(commands)) {
            System.setOut(output);
            new CommandShell(connection, input).run();
        } finally { System.setOut(original); }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    // Observe real JDBC calls instead of replacing the SQL engine with a mock implementation.
    private Connection countingConnection(AtomicInteger executions) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] {Connection.class},
                (proxy, method, args) -> {
                    try {
                        Object result = method.invoke(connection, args);
                        if (!method.getName().equals("prepareStatement")) return result;
                        PreparedStatement statement = (PreparedStatement) result;
                        return Proxy.newProxyInstance(PreparedStatement.class.getClassLoader(),
                                new Class<?>[] {PreparedStatement.class}, (statementProxy, operation, parameters) -> {
                                    if (operation.getName().equals("executeQuery")) executions.incrementAndGet();
                                    try { return operation.invoke(statement, parameters); }
                                    catch (InvocationTargetException failure) { throw failure.getCause(); }
                                });
                    } catch (InvocationTargetException failure) { throw failure.getCause(); }
                });
    }
}
