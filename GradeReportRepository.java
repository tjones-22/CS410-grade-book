import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Manages the two SQL-only grade reports, including assignment detail and weighted overall figures. */
public class GradeReportRepository {
    private final Connection connection;

    // Share the application connection; reports never commit, mutate grades, or cache domain data.
    public GradeReportRepository(Connection connection) {
        this.connection = connection;
    }

    // Produce assignment detail, category subtotals, and both grades with exactly one query.
    public void studentGrades(String username, ClassKey key, ResultHandler handler) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql("/sql/student-grades.sql"),
                ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_READ_ONLY)) {
            key.bind(statement);
            statement.setString(4, username);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new IllegalArgumentException("student is not enrolled in this class or the username is ambiguous");
                }
                // Inspect the same result without a separate existence query, then let the formatter read it.
                rows.beforeFirst();
                handler.handle(rows);
            }
        }
    }

    // Include every enrolled student, including students without grades, in one class-wide query.
    public void gradebook(ClassKey key, ResultHandler handler) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql("/sql/gradebook.sql"))) {
            key.bind(statement);
            try (ResultSet rows = statement.executeQuery()) { handler.handle(rows); }
        }
    }

    // Load only fixed, packaged SQL resources; never interpolate user input into query text.
    private static String sql(String resource) throws SQLException {
        try (InputStream file = GradeReportRepository.class.getResourceAsStream(resource)) {
            if (file == null) throw new IOException("missing packaged report resource");
            return new String(file.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new SQLException("Cannot load packaged report SQL; rebuild with ./build.sh.", exception);
        }
    }
}
