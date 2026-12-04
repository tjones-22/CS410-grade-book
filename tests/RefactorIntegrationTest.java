import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests repository integrity and service transactions on the disposable database created by test.sh. */
public class RefactorIntegrationTest {
    private Connection connection;
    private ClassRepository classes;
    private CategoryRepository categories;
    private AssignmentRepository assignments;
    private StudentRepository students;
    private EnrollmentRepository enrollments;
    private GradebookService service;
    private final ClassKey first = new ClassKey("TSTREFACTOR", 1, "Fa26");
    private final ClassKey second = new ClassKey("TSTREFACTOR", 2, "Fa26");
    private final ClassKey absent = new ClassKey("TSTREFACTOR", 3, "Fa26");

    // Require an explicit disposable URL, then create an independent fixture for each JUnit test.
    @BeforeEach
    void setUp() throws SQLException {
        String testUrl = System.getenv("DB_TEST_URL");
        assertNotNull(testUrl, "Run ./test.sh to provision a disposable database.");
        assertEquals(testUrl, System.getenv("DB_URL"), "DB_URL must match the disposable DB_TEST_URL.");
        connection = Database.connect();
        classes = new ClassRepository(connection);
        categories = new CategoryRepository(connection);
        assignments = new AssignmentRepository(connection);
        students = new StudentRepository(connection);
        enrollments = new EnrollmentRepository(connection);
        service = new GradebookService(connection, classes, categories, students, enrollments);
        service.createClassWithCategory(first, "Refactor test", "homework", new BigDecimal("40"));
        service.createClassWithCategory(second, "Other section", "homework", new BigDecimal("40"));
    }

    // Remove this test's records in dependency order and always close its connection.
    @AfterEach
    void tearDown() throws SQLException {
        if (connection == null) return;
        try {
            if (!connection.getAutoCommit()) {
                connection.rollback();
                connection.setAutoCommit(true);
            }
            for (String sql : new String[] {
                    "DELETE FROM Grades WHERE courseNumber = 'TSTREFACTOR'",
                    "DELETE FROM Enrolled WHERE courseNumber = 'TSTREFACTOR'",
                    "DELETE FROM Assignments WHERE courseNumber = 'TSTREFACTOR'",
                    "DELETE FROM Categories WHERE courseNumber = 'TSTREFACTOR'",
                    "DELETE FROM Classes WHERE courseNumber = 'TSTREFACTOR'",
                    "DELETE FROM Students WHERE studentID IN (1900000001,1900000002)"}) {
                execute(sql);
            }
        } finally {
            connection.close();
        }
    }

    // A failure after both inserts must remove both records and restore connection state.
    @Test
    void classAndCategoryRollBackOnRuntimeFailure() throws SQLException {
        CategoryRepository failingCategories = new CategoryRepository(connection) {
            // Simulate an unexpected failure after an actual category write.
            @Override public void insert(ClassKey key, String name, BigDecimal weight) throws SQLException {
                super.insert(key, name, weight);
                throw new IllegalStateException("simulated failure after category insert");
            }
        };
        GradebookService failing = new GradebookService(connection, classes, failingCategories, students, enrollments);
        assertThrows(IllegalStateException.class,
                () -> failing.createClassWithCategory(absent, "Must roll back", "homework", BigDecimal.ONE));
        assertAll(
                () -> assertNull(classes.find(absent)),
                () -> assertEquals(0, count("SELECT COUNT(*) FROM Categories WHERE sectionNumber = 3")),
                () -> assertTrue(connection.getAutoCommit()));
    }

    // MySQL's case-insensitive lookup must return the stored class identity.
    @Test
    void classLookupPreservesStoredSpelling() throws SQLException {
        assertEquals(first, classes.find(new ClassKey("tstrefactor", 1, "fa26")).key());
    }

    // A foreign-key failure during enrollment must not leave the new student behind.
    @Test
    void failedEnrollmentRollsBackNewStudent() throws SQLException {
        assertThrows(SQLException.class,
                () -> service.addStudentToClass("rollbackstudent", 1900000001, "Student", "Rollback", absent));
        assertEquals(0, count("SELECT COUNT(*) FROM Students WHERE studentID = 1900000001"));
        assertTrue(connection.getAutoCommit());
    }

    // The same identity may enroll in multiple classes without duplicate student rows.
    @Test
    void existingStudentCanEnrollInAnotherClass() throws SQLException {
        service.addStudentToClass("refactorfirst", 1900000001, "Student", "First", first);
        service.addStudentToClass("refactorfirst", 1900000001, "Student", "First", second);
        assertEquals(1, count("SELECT COUNT(*) FROM Students WHERE studentID = 1900000001"));
        assertEquals(2, count("SELECT COUNT(*) FROM Enrolled WHERE studentID = 1900000001"));
    }

    // D5 rejects duplicate enrollment without changing the existing roster.
    @Test
    void duplicateEnrollmentLeavesRosterUnchanged() throws SQLException {
        service.addStudentToClass("refactorfirst", 1900000001, "Student", "First", first);
        assertThrows(SQLException.class,
                () -> service.addStudentToClass("refactorfirst", 1900000001, "Student", "First", first));
        assertEquals(1, count("SELECT COUNT(*) FROM Enrolled WHERE studentID = 1900000001"));
        assertTrue(connection.getAutoCommit());
    }

    // A requested name change commits together with successful enrollment in another class.
    @Test
    void changedNameCommitsWithEnrollment() throws SQLException {
        service.addStudentToClass("refactorfirst", 1900000001, "Student", "First", first);
        String warning = service.addStudentToClass("refactorfirst", 1900000001, "Name", "Changed", second);
        assertTrue(warning.contains("First Student"));
        assertTrue(warning.contains("Changed Name"));
        assertEquals(2, count("SELECT COUNT(*) FROM Enrolled WHERE studentID = 1900000001"));
        assertEquals(1, count("SELECT COUNT(*) FROM Students WHERE studentID = 1900000001 AND name = 'Changed Name'"));
    }

    // D2 requires every class managed through the service to retain its last category.
    @Test
    void lastCategoryCannotBeDeleted() throws SQLException {
        assertThrows(SQLException.class, () -> service.deleteCategory(first, "homework"));
        assertEquals(1, count("SELECT COUNT(*) FROM Categories WHERE sectionNumber = 1"));
    }

    // An assignment's category reference prevents deleting that category even when another exists.
    @Test
    void assignedCategoryCannotBeDeleted() throws SQLException {
        categories.insert(first, "exam", new BigDecimal("60"));
        assignments.insert(first, "HW1", "First assignment", new BigDecimal("100"), "homework");
        assertThrows(SQLException.class, () -> service.deleteCategory(first, "homework"));
        assertEquals(2, count("SELECT COUNT(*) FROM Categories WHERE sectionNumber = 1"));
        assertTrue(connection.getAutoCommit());
    }

    // An unused category may be removed while retaining another category.
    @Test
    void unusedCategoryCanBeDeleted() throws SQLException {
        categories.insert(first, "exam", new BigDecimal("60"));
        service.deleteCategory(first, "exam");
        assertEquals(1, count("SELECT COUNT(*) FROM Categories WHERE sectionNumber = 1"));
    }

    // D7 must reject a grade across sections and accept an enrolled student's valid grade.
    @Test
    void gradeRequiresEnrollmentInAssignmentsClass() throws SQLException {
        assignments.insert(first, "HW1", "First assignment", new BigDecimal("100"), "homework");
        service.addStudentToClass("refactorfirst", 1900000001, "Student", "First", first);
        service.addStudentToClass("refactorother", 1900000002, "Student", "Other", second);
        SQLException failure = assertThrows(SQLException.class,
                () -> execute("INSERT INTO Grades VALUES (1900000002, 'TSTREFACTOR', 1, 'Fa26', 'HW1', 90)"));
        assertEquals(1452, failure.getErrorCode(), "Expected the enrollment foreign key to reject this grade");
        execute("INSERT INTO Grades VALUES (1900000001, 'TSTREFACTOR', 1, 'Fa26', 'HW1', 90)");
        assertEquals(1, count("SELECT COUNT(*) FROM Grades WHERE courseNumber = 'TSTREFACTOR'"));
    }

    // Results stay live inside the formatter callback and close when the repository returns.
    @Test
    void repositoryClosesResultSetAfterCallback() throws SQLException {
        assignments.insert(first, "HW1", "First assignment", new BigDecimal("100"), "homework");
        ResultSet[] returned = new ResultSet[1];
        assignments.list(first, rows -> { assertTrue(rows.next()); returned[0] = rows; });
        assertTrue(returned[0].isClosed());
    }

    // A service must not commit, roll back, or take ownership of an already active transaction.
    @Test
    void nestedTransactionIsRejectedWithoutChangingConnectionState() throws SQLException {
        connection.setAutoCommit(false);
        assertThrows(SQLException.class, () -> service.deleteCategory(first, "homework"));
        assertFalse(connection.getAutoCommit());
    }

    // An empty filter returns the active class's roster without leaking another section's students.
    @Test
    void studentListingScopesEmptySearchToSelectedClass() throws SQLException {
        service.addStudentToClass("refactorfirst", 1900000001, "Student", "First", first);
        service.addStudentToClass("refactorother", 1900000002, "Student", "Other", second);
        assertEquals(List.of(1900000001), listedStudents("", first));
        assertEquals(List.of(1900000002), listedStudents("", second));
        assertEquals(List.of(1900000001), listedStudents(null, first));
    }

    // Either the username or combined name may match, regardless of the search's capitalization.
    @Test
    void studentListingSearchesNameAndUsernameCaseInsensitively() throws SQLException {
        service.addStudentToClass("refactorfirst", 1900000001, "Student", "First", first);
        assertEquals(List.of(1900000001), listedStudents("CTORF", first));
        assertEquals(List.of(1900000001), listedStudents("t STu", first));
        assertEquals(List.of(), listedStudents("absent", first));
    }

    // Search punctuation is literal, and JDBC closes the results when the callback returns.
    @Test
    void studentListingBindsLiteralSearchAndClosesResults() throws SQLException {
        service.addStudentToClass("refactorfirst", 1900000001, "Student", "First", first);
        assertEquals(List.of(), listedStudents("%", first));
        assertEquals(List.of(), listedStudents("_", first));
        assertEquals(List.of(), listedStudents("' OR 1=1 --", first));
        ResultSet[] returned = new ResultSet[1];
        students.listStudents("", first, rows -> { assertTrue(rows.next()); returned[0] = rows; });
        assertTrue(returned[0].isClosed());
    }

    // Collect fixture IDs from the real repository query for concise search assertions.
    private List<Integer> listedStudents(String search, ClassKey key) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        students.listStudents(search, key, rows -> {
            while (rows.next()) ids.add(rows.getInt("studentID"));
        });
        return ids;
    }

    // Execute fixed test SQL without interpolating configuration or user input.
    private void execute(String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) { statement.executeUpdate(); }
    }

    // Read a database count to verify persisted state after a successful or failed transaction.
    private int count(String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql); ResultSet rows = statement.executeQuery()) {
            rows.next();
            return rows.getInt(1);
        }
    }
}
