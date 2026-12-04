import java.sql.PreparedStatement;
import java.sql.SQLException;

/** Represents the D1 course/section/term identity and binds it to SQL parameters. */
public record ClassKey(String course, int section, String term) {
    // Bind the common class key to the first three parameters of a prepared statement.
    public void bind(PreparedStatement statement) throws SQLException {
        statement.setString(1, course);
        statement.setInt(2, section);
        statement.setString(3, term);
    }
}
