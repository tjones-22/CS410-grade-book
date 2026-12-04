import java.sql.SQLException;

/** Translates JDBC failures into concise user-facing messages without exposing SQL or credentials. */
public final class DatabaseErrors {
    // Keep error translation stateless.
    private DatabaseErrors() {}

    // Describe common user-caused constraint errors; leave connection configuration errors to startup.
    public static String message(SQLException exception) {
        return switch (exception.getErrorCode()) {
            case 1062 -> "duplicate class, category, assignment, student ID, or enrollment";
            case 1452 -> "referenced class, category, student, or enrollment does not exist";
            case 1451 -> "record is still referenced and cannot be removed";
            case 1406, 1264, 1366, 3819 -> "value exceeds a database limit or violates a constraint";
            case 1213, 1205 -> "transaction conflict; retry the command";
            default -> "database operation failed (SQL state " + exception.getSQLState()
                    + ", code " + exception.getErrorCode() + ")";
        };
    }
}
