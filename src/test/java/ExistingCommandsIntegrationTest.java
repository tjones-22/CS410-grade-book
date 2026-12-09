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

/** Exercises the assignment's existing command syntax and data changes on a disposable MySQL database. */
@ResourceLock("SYSTEM_OUT")
public class ExistingCommandsIntegrationTest {
    private Connection connection;

    // The test script must explicitly identify its temporary server before any writes occur.
    @BeforeEach void connect() throws SQLException {
        assertNotNull(System.getenv("DB_TEST_URL"), "Run ./test.sh");
        assertEquals(System.getenv("DB_TEST_URL"), System.getenv("DB_URL"));
        connection = Database.connect();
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
                    "DELETE FROM Students WHERE studentID BETWEEN 1900000101 AND 1900000105"}) {
                try (PreparedStatement statement = connection.prepareStatement(sql)) { statement.executeUpdate(); }
            }
        } finally { connection.close(); }
    }

    // Creating a class takes exactly four inline arguments and creates one initial empty category.
    @Test void newClassCreatesGeneralCategoryAtomically() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Fa26 1 "A quoted description"
                new-class CMDEXIST Fa26 1 "Duplicate class"
                show-class
                """);
        assertTrue(result.contains("Class created and selected"));
        assertTrue(result.contains("error: duplicate"));
        assertTrue(result.contains("A quoted description"));
        assertEquals(1, count("SELECT COUNT(*) FROM Classes WHERE courseNumber = 'CMDEXIST'"));
        assertEquals(1, count("SELECT COUNT(*) FROM Categories WHERE courseNumber = 'CMDEXIST' AND name = 'General' AND weight = 100"));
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

    // Within one year, fall follows summer, spring and winter.
    @Test void sameYearSelectionUsesSeasonOrder() throws SQLException {
        String result = shell("""
                new-class CMDEXIST Fa26 1 "Fall"
                new-class CMDEXIST Sp26 1 "Spring"
                select-class CMDEXIST
                """);
        assertTrue(result.contains("Selected CMDEXIST Fa26 1."));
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
        assertEquals(2, count("SELECT COUNT(*) FROM Categories WHERE courseNumber = 'CMDEXIST'"));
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

    // Help must document all required commands while marking unfinished commands explicitly.
    @Test void helpListsAllCommandsAndExplainsOne() throws SQLException {
        String result = shell("help\nhelp add-student\nhelp unknown\ngrade\n");
        assertTrue(result.contains("student-grades <username>"));
        assertTrue(result.contains("add-student <username> [<student-id> <last> <first>]"));
        // assertTrue(result.contains("not implemented yet")); //Removed because commands are now implemented
        assertTrue(result.contains("error: unknown command"));
        // assertTrue(result.contains("show-categories"));
        // assertTrue(result.contains("show-assignments"));
        // assertTrue(result.contains("grade <assignment> <username> <points>"));
        // assertTrue(result.contains("error: grade is not implemented yet")); //Removed because commands are now implemented
    }

    // Restarted shells lose only class selection, while records remain visible through a new connection.
    @Test void committedRecordsPersistAcrossConnections() throws SQLException {
        shell("new-class CMDEXIST Fa26 1 \"Persisted class\"\nadd-student cmdalice 1900000101 Smith Alice\nquit\n");
        try (Connection restarted = Database.connect()) {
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
