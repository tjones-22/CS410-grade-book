import io.github.cdimascio.dotenv.Dotenv;
import io.github.cdimascio.dotenv.DotenvException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Manages .env connection settings and JDBC connection creation; contains no table operations. */
public class Database {
    // Read .env from the working directory and open JDBC; no shell export/source is needed.
    public static Connection connect() throws SQLException {
        Dotenv config;
        try {
            config = Dotenv.load();
        } catch (DotenvException exception) {
            // Parser messages can contain file contents; keep credentials out of terminal output.
            throw new SQLException("Cannot read .env; run from the project directory and check its format.", exception);
        }

        String username = requiredSetting(config, "DB_USER");
        String password = requiredSetting(config, "DB_PASSWORD");
        String url = requiredSetting(config, "DB_URL");
        // dotenv-java does not expand references; support the port placeholder shared with Compose.
        String port = setting(config, "MYSQL_PORT");
        url = url.replace("${MYSQL_PORT}", port == null ? "3307" : port);

        return DriverManager.getConnection(url, username, password);
    }

    // Require connection settings without printing their values or silently using root.
    private static String requiredSetting(Dotenv config, String name) throws SQLException {
        String value = setting(config, name);
        if (value == null || value.isBlank()) {
            throw new SQLException("Set a nonempty " + name + " in .env.");
        }
        return value;
    }

    // Match Compose's single-quoted values; dotenv-java 3.2.0 strips only double quotes.
    // Actual environment overrides are already literal values and must not be unquoted.
    private static String setting(Dotenv config, String name) {
        String value = config.get(name);
        if (System.getenv(name) == null && value != null && value.length() >= 2
                && value.startsWith("'") && value.endsWith("'")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }
}
