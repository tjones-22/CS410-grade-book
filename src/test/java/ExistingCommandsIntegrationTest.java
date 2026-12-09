import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Scanner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.extension.ExtendWith;

/** Exercises the assignment's existing command syntax and data changes on a disposable MySQL database. */
@ResourceLock("SYSTEM_OUT")
@ExtendWith(TestDatabase.class)
public class ExistingCommandsIntegrationTest {
    private Connection connection;

    // Use the script's disposable server or the JUnit extension's editor-run server.
    @BeforeEach void connect() throws SQLException {
        connection = TestDatabase.connect();
    }

    // Remove only this suite's fixtures, in foreign-key dependency order.
    @AfterEach void cleanUp() throws SQLException {
        if (connection == null) return;
        try {
            for (String sql : new String[] {
                    "DELETE FROM Grades WHERE courseNumber LIKE 'CMDEXIST%'",
                    "DELETE FROM Enrolled WHERE courseNumber LIKE 'CMDEXIST%'",
                    "DELETE FROM Assignments WHERE courseNumber LIKE 'CMDEXIST%'",
                    "DELETE FROM Categories WHERE courseNumber LIKE 'CMDEXIST%'",
                    "DELETE FROM Classes WHERE courseNumber LIKE 'CMDEXIST%'",
                    "DELETE FROM Students WHERE studentID BETWEEN 1900000101 AND 1900000105",
                    "DELETE FROM Students WHERE username LIKE 'cmdcreated%'"}) {
                try (PreparedStatement statement = connection.prepareStatement(sql)) { statement.executeUpdate(); }
            }
        } finally { connection.close(); }
    }

    // Creating a class must not invent a category or weight.
    @Test void newClassStartsWithoutCategories() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Fa26 1 "A quoted description"
                new-class CMDEXIST Fa26 1 "Duplicate class"
                show-class
                """);
        assertTrue(result.contains("Class created and selected"));
        assertTrue(result.contains("error: duplicate"));
        assertTrue(result.contains("A quoted description"));
        assertEquals(1, count("SELECT COUNT(*) FROM Classes WHERE courseNumber = 'CMDEXIST'"));
        assertEquals(0, count("SELECT COUNT(*) FROM Categories WHERE courseNumber = 'CMDEXIST'"));
    }

    // Counts must come from enrollment rows, including zero-count classes, in the specified order.
    @Test void listAndShowClassIncludeEnrollmentCounts() throws SQLException {
        String result = shell("""
                new-class CMDEXISTB Sp27 1 "Later term"
                new-class CMDEXISTA Fa26 1 "Earlier term"
                add-student cmdalice 1900000101 Smith Alice
                list-classes
                show-class
                """);
        assertTrue(result.contains("enrolled"));
        String first = result.lines().filter(line -> line.startsWith("CMDEXISTA")).findFirst().orElseThrow();
        String second = result.lines().filter(line -> line.startsWith("CMDEXISTB")).findFirst().orElseThrow();
        assertEquals("1", first.split("\\|")[4].trim());
        assertEquals("0", second.split("\\|")[4].trim());
        assertTrue(result.indexOf(first) < result.indexOf(second));
    }

    // Year precedes season, so spring 2027 is newer than fall 2026.
    @Test void courseOnlySelectsMostRecentAcademicTerm() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Fa26 1 "Fall"
                new-class CMDEXIST Sp27 1 "Spring"
                select-class CMDEXIST Fa26 1
                select-class cmdexist
                """);
        assertTrue(result.contains("Selected CMDEXIST Sp27 1."));
    }

    // Within one year, fall follows summer and spring.
    @Test void sameYearSelectionUsesSeasonOrder() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Fa26 1 "Fall"
                new-class CMDEXIST Sp26 1 "Spring"
                new-class CMDEXIST Sm26 1 "Summer"
                select-class CMDEXIST
                """);
        assertTrue(result.contains("Selected CMDEXIST Fa26 1."));
    }

    @Test void summerIsLaterThanSpringWithinTheSameYear() {
        String result = shell("""
                new-class CMDEXIST Sm26 1 "Summer"
                new-class CMDEXIST Sp26 1 "Spring"
                select-class CMDEXIST
                """);
        assertFalse(result.contains("error:"));
        assertTrue(result.contains("Selected CMDEXIST Sm26 1."));
    }

    @Test void officialTermFormatsNormalizeCaseAndAcceptTwoDigitYearBounds() throws SQLException {
        String result = shell("""
                new-class CMDEXIST fa00 1 "Fall"
                new-class CMDEXIST SP99 1 "Spring"
                new-class CMDEXIST sM26 1 "Summer"
                select-class CMDEXIST sm26 1
                """);
        assertFalse(result.contains("error:"));
        assertTrue(result.contains("Selected CMDEXIST Sm26 1."));
        assertEquals(3, count("SELECT COUNT(*) FROM Classes WHERE courseNumber='CMDEXIST' AND BINARY term IN ('Fa00','Sp99','Sm26')"));
    }

    @Test void invalidTermsAreRejectedForCreationAndSelection() throws SQLException {
        for (String term : new String[] {"Wi26", "Su26", "Fa2", "Sp2026", "Sm-1", "FaA1", "Sp1.2", "Fa 26", "Fa２６"}) {
            String result = shell("new-class CMDEXIST \"" + term + "\" 1 \"Invalid\"\n"
                    + "select-class CMDEXIST \"" + term + "\" 1\n");
            assertEquals(2, result.lines().filter(line -> line.contains("error: term must be Fa00, Sp00, or Sm00")).count(), term);
        }
        assertEquals(0, count("SELECT COUNT(*) FROM Classes WHERE courseNumber='CMDEXIST'"));
    }

    // Ambiguous selection lists only latest-term candidates and preserves an earlier active class.
    @Test void ambiguousSelectionListsCandidatesAndPreservesSelection() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Sp26 1 "Earlier selected class"
                new-class CMDEXIST Fa26 1 "First section"
                new-class CMDEXIST Fa26 2 "Second section"
                select-class CMDEXIST Sp26
                select-class CMDEXIST
                show-class
                select-class CMDEXIST Fa26
                select-class CMDEXIST Fa26 2
                """);
        assertTrue(result.contains("error: ambiguous class"));
        assertTrue(result.contains("Candidates: CMDEXIST Fa26 1; CMDEXIST Fa26 2;"));
        assertTrue(result.contains("Earlier selected class"));
        assertTrue(result.contains("Selected CMDEXIST Fa26 2."));
    }

    // Missing selection and missing class records both return errors rather than crashing.
    @Test void missingClassSelectionAndUnknownClassAreErrors() throws SQLException {
        String result = shell("""
                show-class
                add-category homework 40
                select-class CMDEXIST
                help show-class
                """);
        assertTrue(result.contains("error: no class selected"));
        assertTrue(result.contains("error: class not found"));
        assertTrue(result.contains("show-class — show the active class"));
    }

    // Only a strictly positive category weight is accepted, and names remain class-unique.
    @Test void categoriesRejectZeroNegativeAndDuplicateWeights() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Fa26 1 "Categories"
                add-category homework 40
                add-category homework 40
                add-category zero 0
                add-category negative -1
                """);
        assertTrue(result.contains("error: duplicate"));
        assertEquals(3, result.lines().filter(line -> line.contains("error:")).count());
        assertEquals(1, count("SELECT COUNT(*) FROM Categories WHERE courseNumber = 'CMDEXIST'"));
    }

    // The required name/category/points/description order must store quoted values correctly.
    @Test void assignmentsUseDocumentedArgumentOrderAndOwnership() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Fa26 1 "Assignments"
                add-category "home work" 40
                add-assignment "HW one" "home work" 100 "Description with spaces"
                add-assignment "HW one" "home work" 100 "Duplicate"
                add-assignment Missing other 100 "No category"
                add-assignment Zero "home work" 0 "Invalid points"
                """);
        assertTrue(result.contains("Assignment added."));
        assertEquals(3, result.lines().filter(line -> line.contains("error:")).count());
        assertEquals(1, count("SELECT COUNT(*) FROM Assignments WHERE courseNumber = 'CMDEXIST' AND name = 'HW one' AND categoryName = 'home work' AND pValue = 100 AND description = 'Description with spaces'"));
    }

    // Both student forms work; a successful name update warns after commit and is globally visible.
    @Test void studentCreationNameChangeAndBareEnrollmentWork() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Fa26 1 "First class"
                add-student cmdalice 1900000101 Smith Alice
                new-class CMDEXIST Fa26 2 "Second class"
                add-student cmdalice 1900000101 Jones Alicia
                new-class CMDEXIST Fa26 3 "Third class"
                add-student cmdalice
                add-student unknown
                """);
        assertTrue(result.contains("warning: name changed from 'Alice Smith' to 'Alicia Jones'"));
        assertTrue(result.contains("error: student does not exist"));
        assertEquals(3, count("SELECT COUNT(*) FROM Enrolled WHERE studentID = 1900000101"));
        assertEquals(1, count("SELECT COUNT(*) FROM Students WHERE studentID = 1900000101 AND name = 'Alicia Jones'"));
        assertEquals(0, count("SELECT COUNT(*) FROM Students WHERE username = 'unknown'"));
    }

    // A duplicate enrollment must roll back an attempted name update and print no false warning.
    @Test void duplicateEnrollmentRollsBackNameUpdate() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Fa26 1 "Rollback"
                add-student cmdalice 1900000101 Smith Alice
                add-student cmdalice 1900000101 Changed Name
                add-student cmdalice
                """);
        assertTrue(result.contains("error: duplicate"));
        assertFalse(result.contains("warning: name changed"));
        assertEquals(1, count("SELECT COUNT(*) FROM Students WHERE studentID = 1900000101 AND name = 'Alice Smith'"));
        assertEquals(1, count("SELECT COUNT(*) FROM Enrolled WHERE studentID = 1900000101"));
    }

    // Conflicting global ID/username pairs must not create a second identity.
    @Test void studentIdentityConflictsAreRejected() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Fa26 1 "Identity"
                add-student cmdalice 1900000101 Smith Alice
                new-class CMDEXIST Fa26 2 "Other class"
                add-student cmdalice 1900000102 Smith Alice
                add-student cmdother 1900000101 Smith Alice
                """);
        assertTrue(result.contains("error: username belongs to a different student ID"));
        assertTrue(result.contains("error: duplicate"));
        assertEquals(1, count("SELECT COUNT(*) FROM Students WHERE studentID BETWEEN 1900000101 AND 1900000102"));
    }

    // Malformed quoting/counts fail before any mutation, and the shell continues to the next line.
    @Test void invalidArgumentsNeverCreatePartialRecords() throws SQLException {
        String result = shell("""
                new-class CMDEXIST
                new-class CMDEXIST Fa26 1 "unclosed
                new-class CMDEXIST Fa26 1 "" 
                new-class CMDEXIST Fa26 1 "Good" extra
                new-class CMDEXIST Fa26 1 "Good"
                show-class extra
                """);
        assertEquals(5, result.lines().filter(line -> line.contains("error:")).count());
        assertEquals(1, count("SELECT COUNT(*) FROM Classes WHERE courseNumber = 'CMDEXIST'"));
        assertFalse(result.contains("Exception in thread"));
    }

    // SQL-looking text remains a bound value instead of becoming executable SQL.
    @Test void assignmentAndCategoryTextCannotExecuteSql() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Fa26 1 "O'Brien's class"
                add-category "x'); DROP TABLE Students; --" 10
                add-assignment "Quoted task" "x'); DROP TABLE Students; --" 100 "Literal SQL text"
                """);
        assertFalse(result.contains("error:"));
        assertEquals(1, count("SELECT COUNT(*) FROM Assignments WHERE courseNumber = 'CMDEXIST'"));
        assertEquals(0, count("SELECT COUNT(*) FROM Students WHERE studentID = 1900000101"));
    }

    // Help must document every implemented command and reject unknown commands.
    @Test void helpListsAllCommandsAndExplainsOne() throws SQLException {
        String result = shell("help\nhelp add-student\nhelp unknown\ngrade\n");
        assertTrue(result.contains("student-grades <username>"));
        assertTrue(result.contains("add-student <username> [<student-id> <last> <first>]"));
        assertTrue(result.contains("gradebook — not implemented yet"));
        assertTrue(result.contains("student-grades <username> — not implemented yet"));
        assertTrue(result.contains("error: unknown command"));
        assertTrue(result.contains("show-categories"));
        assertTrue(result.contains("show-assignments"));
        assertTrue(result.contains("grade <assignment> <username> <points>"));
    }

    @Test void reportingCommandsRemainRecognizedButUnimplemented() {
        String output = shell("gradebook\nstudent-grades anyone\ngradebook extra\nstudent-grades\n");
        assertTrue(output.contains("error: gradebook is not implemented yet"));
        assertTrue(output.contains("error: student-grades is not implemented yet"));
        assertTrue(output.contains("error: usage: gradebook"));
        assertTrue(output.contains("error: usage: student-grades"));
        assertFalse(output.contains("unknown command"));
    }

    // Restarted shells lose only class selection, while records remain visible through a new connection.
    @Test void committedRecordsPersistAcrossConnections() throws SQLException {
        shell("new-class CMDEXIST Fa26 1 \"Persisted class\"\nadd-student cmdalice 1900000101 Smith Alice\nquit\n");
        try (Connection restarted = TestDatabase.connect()) {
            ClassTable.ClassInfo found = new ClassTable(restarted).find(new ClassKey("CMDEXIST", 1, "Fa26"));
            assertNotNull(found);
            assertEquals(1, found.enrolled());
        }
        assertTrue(shell("show-class\n").contains("error: no class selected"));
    }

    // Quit and exit stop reading subsequent mutations; EOF exits without attempting another prompt read.
    @Test void quitExitAndEofAreClean() throws SQLException {
        assertFalse(shell("").contains("error:"));
        shell("quit\nnew-class CMDEXIST Fa26 1 \"Must not execute\"\n");
        shell("exit\nnew-class CMDEXIST Fa26 1 \"Must not execute\"\n");
        assertEquals(0, count("SELECT COUNT(*) FROM Classes WHERE courseNumber = 'CMDEXIST'"));
    }

    // The standalone command displays only the selected section's enrolled students.
    @Test void showStudentsListsOnlyTheActiveRoster() {
        shell("""
                new-class CMDEXIST Fa26 1 "First roster"
                add-student cmdalice 1900000101 Smith Alice
                new-class CMDEXIST Fa26 2 "Other roster"
                add-student cmdbob 1900000102 Jones Bob
                """);
        String result = shell("select-class CMDEXIST Fa26 1\nshow-students\n");
        assertTrue(result.contains("studentID"));
        assertTrue(result.contains("Alice Smith"));
        assertTrue(result.contains("cmdalice"));
        assertFalse(result.contains("Bob Jones"));
        assertFalse(result.contains("cmdbob"));
        assertFalse(result.contains("error:"));
    }

    // Search must accept quoted names and mixed case in either names or usernames.
    @Test void showStudentsSearchesNamesAndUsernames() {
        shell("""
                new-class CMDEXIST Fa26 1 "Search roster"
                add-student cmdalice 1900000101 Smith Alice
                add-student cmdbob 1900000102 Jones Bob
                """);
        String byName = shell("select-class CMDEXIST\nshow-students \"ALICE SM\"\n");
        assertTrue(byName.contains("Alice Smith"));
        assertFalse(byName.contains("Bob Jones"));
        String byUsername = shell("select-class CMDEXIST\nshow-students MDBO\n");
        assertTrue(byUsername.contains("Bob Jones"));
        assertFalse(byUsername.contains("Alice Smith"));
        assertTrue(shell("select-class CMDEXIST\nshow-students absent\n").contains("(none)"));
    }

    // No selection and extra arguments fail cleanly, and help describes the now-implemented command.
    @Test void showStudentsValidatesSelectionAndArguments() {
        String result = shell("show-students\nshow-students one two\nhelp show-students\n");
        assertTrue(result.contains("error: no class selected"));
        assertTrue(result.contains("error: usage: show-students"));
        assertTrue(result.contains("search names/usernames case-insensitively"));
        assertFalse(result.contains("not implemented yet"));
    }

    // Empty quoted search lists all students; punctuation and SQL-looking search text stay literal.
    @Test void showStudentsHandlesEmptyAndLiteralSearches() {
        shell("new-class CMDEXIST Fa26 1 \"Literal search\"\nadd-student cmdalice 1900000101 Smith Alice\n");
        assertTrue(shell("select-class CMDEXIST\nshow-students \"\"\n").contains("Alice Smith"));
        assertTrue(shell("select-class CMDEXIST\nshow-students %\n").contains("(none)"));
        assertTrue(shell("select-class CMDEXIST\nshow-students \"' OR 1=1 --\"\n").contains("(none)"));
    }

    @Test void createStudentAllocatesDistinctIdsWithoutClassOrEnrollment() throws SQLException {
        String output = shell("""
                create-student cmdcreatedalice Smith Alice
                create-student cmdcreatedbob Jones Bob
                create-student cmdcreatedcarol "de la Cruz" Carol
                """);
        assertFalse(output.contains("error:"));
        assertEquals(3, output.lines().filter(line -> line.contains("Student created:")).count());
        assertEquals(3, count("SELECT COUNT(DISTINCT studentID) FROM Students WHERE username LIKE 'cmdcreated%' AND studentID > 0"));
        assertEquals(1, count("SELECT COUNT(*) FROM Students WHERE username='cmdcreatedcarol' AND name='Carol de la Cruz' AND lastName='de la Cruz'"));
        assertEquals(0, count("SELECT COUNT(*) FROM Enrolled e JOIN Students s USING(studentID) WHERE s.username LIKE 'cmdcreated%'"));
    }

    @Test void createdStudentCanBeEnrolledByUsernameWithoutChangingAddStudent() throws SQLException {
        String output = shell("""
                new-class CMDEXIST Fa26 1 "Standalone student workflow"
                create-student cmdcreatedalice Smith Alice
                show-students
                """);
        assertFalse(output.contains("error:"));
        assertEquals(0, count("SELECT COUNT(*) FROM Enrolled WHERE courseNumber='CMDEXIST'"));
        String enrolled = shell("select-class CMDEXIST\nadd-student cmdcreatedalice\nshow-students\n");
        assertTrue(enrolled.contains("Enrolled cmdcreatedalice."));
        assertTrue(enrolled.contains("Alice Smith"));
        assertEquals(1, count("SELECT COUNT(*) FROM Enrolled e JOIN Students s USING(studentID) WHERE courseNumber='CMDEXIST' AND username='cmdcreatedalice'"));
        assertTrue(shell("select-class CMDEXIST\nadd-student cmdcreatedalice\n").contains("error: duplicate"));
    }

    @Test void createStudentRejectsDuplicateUsernameWithoutRenaming() throws SQLException {
        String output = shell("""
                create-student cmdcreatedalice Smith Alice
                create-student CMDCREATEDALICE Other Someone
                """);
        assertTrue(output.contains("error: student username already exists"));
        assertEquals(1, count("SELECT COUNT(*) FROM Students WHERE username='cmdcreatedalice' AND name='Alice Smith'"));
        assertEquals(0, count("SELECT COUNT(*) FROM Enrolled e JOIN Students s USING(studentID) WHERE s.username='cmdcreatedalice'"));
    }

    @Test void createStudentValidatesArgumentsWithoutPartialWrites() throws SQLException {
        String output = shell("""
                create-student cmdcreatedalice Smith
                create-student cmdcreatedalice Smith Alice extra
                create-student "" Smith Alice
                create-student cmdcreatedalice@example.com Smith Alice
                create-student cmdcreatedalice "" Alice
                """ + "create-student cmdcreatedalice Smith " + "A".repeat(100) + "\n");
        assertEquals(6, output.lines().filter(line -> line.contains("error:")).count());
        assertEquals(0, count("SELECT COUNT(*) FROM Students WHERE username LIKE 'cmdcreated%'"));
        assertTrue(shell("help create-student\n").contains("create-student <username> <last> <first>"));
    }

    @Test void categoryPercentagesUseOnlyTheSelectedClassWeights() {
        shell("""
                new-class CMDEXIST Fa26 1 "First section"
                add-category Homework 25
                add-category Exams 75
                new-class CMDEXIST Fa26 2 "Other section"
                add-category OtherOnly 900
                """);
        String output = shell("select-class CMDEXIST Fa26 1\nshow-categories\n");
        assertFalse(output.contains("error:"));
        assertFalse(output.contains("OtherOnly"));
        assertRow(output, "Homework", "25.00", "25.00");
        assertRow(output, "Exams", "75.00", "75.00");
        assertFalse(output.contains("General"));
    }

    @Test void assignmentsAreGroupedWithPointTotalsAndEmptyCategories() {
        shell("""
                new-class CMDEXIST Fa26 1 "First section"
                add-category Zeta 25
                add-category Alpha 75
                add-category Empty 10
                add-assignment Z1 Zeta 40 "Z task"
                add-assignment A2 Alpha 25 "Second task"
                add-assignment A1 Alpha 10 "First task"
                new-class CMDEXIST Fa26 2 "Other section"
                add-category Other 100
                add-assignment OtherOnly Other 999 "Other task"
                """);
        String output = shell("select-class CMDEXIST Fa26 1\nshow-assignments\n");
        assertFalse(output.contains("error:"));
        assertFalse(output.contains("OtherOnly"));
        assertRow(output, "Alpha", "A1", "First task", "10.00", "35.00");
        assertRow(output, "Alpha", "A2", "Second task", "25.00", "35.00");
        assertRow(output, "Zeta", "Z1", "Z task", "40.00", "40.00");
        assertRow(output, "Empty", "(none)", "n/a", "n/a", "0.00");
        assertTrue(output.indexOf("A1") < output.indexOf("A2"));
        assertTrue(output.indexOf("A2") < output.indexOf("Z1"));
    }

    @Test void gradeInsertsReplacesAcceptsZeroAndWarnsForExtraCredit() throws SQLException {
        shell("""
                new-class CMDEXIST Fa26 1 "Grade entry"
                add-category Homework 100
                add-assignment "HW 1" Homework 100 "First homework"
                add-student cmdalice 1900000101 Smith Alice
                """);
        String inserted = shell("select-class CMDEXIST\ngrade \"HW 1\" cmdalice 95\n");
        assertTrue(inserted.contains("Grade recorded for cmdalice."));
        assertEquals(1, count("SELECT COUNT(*) FROM Grades WHERE courseNumber='CMDEXIST' AND points=95"));
        String replaced = shell("select-class CMDEXIST\ngrade \"HW 1\" cmdalice 80\n");
        assertTrue(replaced.contains("Grade updated for cmdalice."));
        assertEquals(1, count("SELECT COUNT(*) FROM Grades WHERE courseNumber='CMDEXIST' AND points=80"));
        String zero = shell("select-class CMDEXIST\ngrade \"HW 1\" cmdalice 0\n");
        assertFalse(zero.contains("error:"));
        assertEquals(1, count("SELECT COUNT(*) FROM Grades WHERE courseNumber='CMDEXIST' AND points=0"));
        String extra = shell("select-class CMDEXIST\ngrade \"HW 1\" cmdalice 105\n");
        assertTrue(extra.contains("warning: 105 exceeds the maximum of 100.00 points"));
        assertEquals(1, count("SELECT COUNT(*) FROM Grades WHERE courseNumber='CMDEXIST' AND points=105"));
    }

    @Test void gradeRejectsNegativeInvalidCrossClassAndUnenrolledInputs() throws SQLException {
        shell("""
                new-class CMDEXIST Fa26 1 "First section"
                add-category Homework 100
                add-assignment HW Homework 100 "Homework"
                add-student cmdalice 1900000101 Smith Alice
                new-class CMDEXIST Fa26 2 "Other section"
                add-category Homework 100
                add-assignment OtherOnly Homework 100 "Other assignment"
                add-student cmdbob 1900000102 Jones Bob
                """);
        String output = shell("""
                select-class CMDEXIST Fa26 1
                grade HW cmdalice -1
                grade HW cmdalice nonsense
                grade HW cmdalice 1000000
                grade OtherOnly cmdalice 80
                grade HW cmdbob 80
                grade HW missing 80
                grade HW cmdalice 80 extra
                """);
        assertEquals(7, output.lines().filter(line -> line.contains("error:")).count());
        assertTrue(output.contains("assignment not found in this class"));
        assertTrue(output.contains("student is not enrolled in this class"));
        assertEquals(0, count("SELECT COUNT(*) FROM Grades WHERE courseNumber='CMDEXIST'"));
    }

    @Test void newerCommandsRequireSelectionAndRejectExtraArguments() {
        String missing = shell("show-categories\nshow-assignments\ngrade HW cmdalice 10\n");
        assertEquals(3, missing.lines().filter(line -> line.contains("error: no class selected")).count());
        String extra = shell("""
                new-class CMDEXIST Fa26 1 "Validation"
                show-categories extra
                show-assignments extra
                grade HW cmdalice
                """);
        assertEquals(3, extra.lines().filter(line -> line.contains("error: usage:")).count());
    }

    private static void assertRow(String output, String... expected) {
        assertTrue(output.lines().anyMatch(line -> java.util.Arrays.equals(expected,
                java.util.Arrays.stream(line.split("\\|", -1)).map(String::trim).toArray(String[]::new))),
                () -> "Missing row " + java.util.Arrays.toString(expected) + " in:\n" + output);
    }

    // Capture just terminal output while preserving the original System.out even if an assertion fails.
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

    // Inspect SQL state after commands without performing business calculations in Java.
    private int count(String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql); ResultSet rows = statement.executeQuery()) {
            rows.next();
            return rows.getInt(1);
        }
    }
}
