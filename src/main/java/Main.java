import java.sql.Connection;
import java.sql.SQLException;
import java.util.Scanner;
import java.io.IOException;

/** Manages application startup, JDBC/input resource lifetime, and command-shell execution. */
public class Main {
    // Open one JDBC session and close it cleanly when the shell exits or input ends.
    public static void main(String[] args) {
        try (Connection connection = Database.connect()) {
            System.out.println("Connected to " + connection.getCatalog() + "!");
            if (System.console() != null) {
                try (TerminalConsole input = new TerminalConsole()) {
                    new CommandShell(connection, input).run();
                }
            } else {
                try (Scanner input = new Scanner(System.in)) {
                    new CommandShell(connection, input).run();
                }
            }
        } catch (IOException exception) {
            System.err.println("error: could not initialize/close terminal: " + exception.getMessage());
            System.exit(1);
        } catch (SQLException exception) {
            System.err.println("error: could not connect to MySQL: " + exception.getMessage());
            System.exit(1);
        }
    }
}
