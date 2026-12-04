import java.sql.ResultSet;
import java.sql.SQLException;

/** Defines how formatters consume live results before their repository closes JDBC resources. */
@FunctionalInterface
public interface ResultHandler {
    // Read/format rows before the repository closes their ResultSet and statement.
    void handle(ResultSet rows) throws SQLException;
}
