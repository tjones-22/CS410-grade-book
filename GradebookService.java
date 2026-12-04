import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

/** Manages business rules and atomic workflows that span multiple table repositories. */
public class GradebookService {
    private final Connection connection;
    private final ClassRepository classes;
    private final CategoryRepository categories;
    private final StudentRepository students;
    private final EnrollmentRepository enrollments;

    // Keep all participating repositories on the same connection and transaction.
    public GradebookService(Connection connection, ClassRepository classes, CategoryRepository categories,
            StudentRepository students, EnrollmentRepository enrollments) {
        this.connection = connection;
        this.classes = classes;
        this.categories = categories;
        this.students = students;
        this.enrollments = enrollments;
    }

    // D1, D2: create a class and its first category atomically, preserving minimum participation.
    public void createClassWithCategory(ClassKey key, String description, String categoryName,
            BigDecimal weight) throws SQLException {
        transaction(() -> {
            classes.insert(key, description);
            categories.insert(key, categoryName, weight);
        });
    }

    // D4, D5: create/reuse a student and enroll them; failure rolls back both operations.
    public void addStudentToClass(int studentID, String name, String username, ClassKey key)
            throws SQLException {
        transaction(() -> {
            students.createOrVerify(studentID, name, username);
            enrollments.insert(studentID, key);
        });
    }

    // D2: serialize deletion through the parent class lock and retain at least one category.
    // This helper remains unexposed in the shell, as it was before the refactor.
    public void deleteCategory(ClassKey key, String categoryName) throws SQLException {
        transaction(() -> {
            classes.lock(key);
            if (categories.lockAndCount(key) <= 1) {
                throw new SQLException("A class must keep at least one category.");
            }
            categories.delete(key, categoryName);
        });
    }

    // Commit a complete workflow or roll it back; reject nested transaction ownership.
    private void transaction(SqlAction action) throws SQLException {
        if (!connection.getAutoCommit()) throw new SQLException("A transaction is already active.");
        connection.setAutoCommit(false);
        try {
            action.run();
            connection.commit();
        } catch (SQLException | RuntimeException exception) {
            try { connection.rollback(); }
            catch (SQLException rollbackFailure) { exception.addSuppressed(rollbackFailure); }
            throw exception;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    @FunctionalInterface
    private interface SqlAction {
        // Execute repository operations inside one service-owned transaction.
        void run() throws SQLException;
    }
}
