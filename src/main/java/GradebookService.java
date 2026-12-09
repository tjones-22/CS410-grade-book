import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

/** Manages business rules and atomic workflows that span multiple table classes. */
public class GradebookService {
    private final Connection connection;
    private final ClassTable classes;
    private final CategoryTable categories;
    private final StudentTable students;
    private final EnrollmentTable enrollments;
    private final GradeTable grades;

    // Keep all participating table classes on the same connection and transaction.
    public GradebookService(Connection connection, ClassTable classes, CategoryTable categories,
            StudentTable students, EnrollmentTable enrollments) {
        this.connection = connection;
        this.classes = classes;
        this.categories = categories;
        this.students = students;
        this.enrollments = enrollments;
        this.grades = new GradeTable(connection);
    }

    // D1, D2: create a class and its first category atomically, preserving minimum participation.
    public void createClassWithCategory(ClassKey key, String description, String categoryName,
            BigDecimal weight) throws SQLException {
        transaction(() -> {
            classes.insert(key, description);
            categories.insert(key, categoryName, weight);
        });
    }

    // Create only the class; categories are explicitly supplied through add-category.
    public void createClass(ClassKey key, String description) throws SQLException {
        classes.insert(key, description);
    }

    /** Create a standalone student with a database-generated ID; do not enroll or rename anyone. */
    public int createStudent(String username, String last, String first) throws SQLException {
        if (username == null || username.isBlank() || username.length() > 50 || username.contains("@")
                || username.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("username must contain 1-50 characters, no control characters, and no @ domain");
        }
        if (last == null || first == null || last.isBlank() || first.isBlank()
                || first.length() + last.length() + 1 > 100
                || last.chars().anyMatch(Character::isISOControl)
                || first.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("combined first/last name must contain 1-100 characters and no control characters");
        }
        int[] id = {0};
        transaction(() -> {
            if (students.findByUsernameForUpdate(username) != null) {
                throw new IllegalArgumentException("student username already exists; use add-student to enroll them");
            }
            id[0] = students.insertGenerated(first + " " + last, username, last);
        });
        return id[0];
    }

    // D4, D5: enroll by username; commit any requested name change only with the enrollment.
    // A null ID means the bare-username form, which may never create or rename a student.
    public String addStudentToClass(String username, Integer studentID, String last, String first,
            ClassKey key) throws SQLException {
        String name = studentID == null ? null : first + " " + last;
        if (name != null && (first == null || last == null || first.isBlank() || last.isBlank()
                || name.length() > 100)) {
            throw new IllegalArgumentException("combined first/last name must contain 1-100 characters");
        }
        String[] warning = {null};
        transaction(() -> {
            StudentTable.StudentInfo existing = students.findByUsernameForUpdate(username);
            int id;
            if (existing == null) {
                if (studentID == null) throw new IllegalArgumentException("student does not exist; supply ID, last name, and first name");
                students.insert(studentID, name, username, last);
                id = studentID;
            } else {
                id = existing.studentID();
                if (studentID != null && id != studentID.intValue()) {
                    throw new IllegalArgumentException("username belongs to a different student ID");
                }
                if (name != null) {
                    if (!name.equals(existing.name())) {
                        warning[0] = "warning: name changed from '" + existing.name() + "' to '" + name + "'";
                    }
                    if (!name.equals(existing.name()) || !last.equals(existing.lastName())) {
                        students.updateName(id, name, last);
                    }
                }
            }
            enrollments.insert(id, key);
        });
        return warning[0];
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

    /**
     * D6: Represents a grade result on an assignment for a student
     * 
     * @param replaced - boolean determining if a grade result is being updated on true, or new on false
     * @param maximum - the maximum grade for an assignment
     * @param extraCredit - extra credit on an assignment
     */
    public record GradeResult(boolean replaced, BigDecimal maximum, boolean extraCredit) {}

    /**
     * D3, D4, and D6: Records a grade for a student on an assignment with a 
     * given point value
     * 
     * @param key - the designated class
     * @param assignment - the assignment name
     * @param username - the student's username
     * @param points - the amount of points given on the assignment
     * @return
     * @throws SQLException
     */
    public GradeResult recordGrade(ClassKey key, String assignment, String username, BigDecimal points) throws SQLException {
        GradeResult[] result = new GradeResult[1];
        transaction(() -> {
            BigDecimal maximum = grades.assignmentPoints(key, assignment);
            if (maximum == null)
                throw new IllegalArgumentException("assignment not found in this class");

            Integer studentID = grades.enrolledStudentID(key, username);
            if (studentID == null)
                throw new IllegalArgumentException("student is not enrolled in this class");

            boolean replaced = grades.upsert(key, studentID, assignment, points);
            result[0] = new GradeResult(replaced, maximum, points.compareTo(maximum) > 0);
            // return gradeResult;
        });
        return result[0];
    }
    @FunctionalInterface
    private interface SqlAction {
        // Execute table class operations inside one service-owned transaction.
        void run() throws SQLException;
    }
}
