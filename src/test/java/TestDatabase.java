import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/** Shares one disposable MySQL server per JUnit run, including editor test launches. */
public final class TestDatabase implements BeforeAllCallback {
    private static volatile Fixture database;

    @Override public void beforeAll(ExtensionContext context) {
        database = context.getRoot().getStore(ExtensionContext.Namespace.create(TestDatabase.class))
                .getOrComputeIfAbsent("mysql", key -> new Fixture(), Fixture.class);
    }

    /** Open another connection to this run's database, never to the normal development URL. */
    public static Connection connect() throws SQLException {
        Fixture fixture = database;
        if (fixture == null) throw new SQLException("Integration tests require @ExtendWith(TestDatabase.class).");
        return fixture.external ? Database.connect()
                : DriverManager.getConnection(fixture.url, "gradebook", fixture.password);
    }

    // CloseableResource keeps cleanup compatible with the project's JUnit 5.11 runner.
    @SuppressWarnings("deprecation")
    private static final class Fixture implements ExtensionContext.Store.CloseableResource {
        private final boolean external;
        private final String project = "cs410-editor-" + UUID.randomUUID().toString().substring(0, 8);
        private final String password = UUID.randomUUID().toString();
        private Path root;
        private Path log;
        private String url;
        private Thread shutdown;
        private boolean closed;

        Fixture() {
            String testUrl = System.getenv("DB_TEST_URL");
            external = testUrl != null && !testUrl.isBlank();
            if (external) {
                if (!testUrl.equals(System.getenv("DB_URL"))) {
                    throw new IllegalStateException("DB_URL must match the disposable DB_TEST_URL supplied by test.sh.");
                }
                return;
            }
            // Override all Compose credentials and ports; .env's normal database is never selected.
            root = projectRoot();
            log = root.resolve("build/" + project + ".log");
            try {
                Files.createDirectories(log.getParent());
                shutdown = new Thread(this::shutdownCleanup, project + "-cleanup");
                Runtime.getRuntime().addShutdownHook(shutdown);
                run("up", "-d", "--wait", "--wait-timeout", "180", "mysql");
                Path portFile = root.resolve("build/" + project + ".port");
                try {
                    Process process = command("port", "mysql", "3306")
                            .redirectOutput(portFile.toFile()).start();
                    finish(process);
                    String binding = Files.readString(portFile).trim();
                    int port = Integer.parseInt(binding.substring(binding.lastIndexOf(':') + 1));
                    if (port < 1 || port > 65535) throw new IOException("Invalid temporary MySQL port.");
                    url = "jdbc:mysql://127.0.0.1:" + port
                            + "/university?allowPublicKeyRetrieval=true&useSSL=false";
                } finally {
                    Files.deleteIfExists(portFile);
                }
            } catch (Exception exception) {
                try { close(); } catch (Exception cleanup) { exception.addSuppressed(cleanup); }
                throw new IllegalStateException("Could not start disposable MySQL. Start Docker Desktop and run "
                        + "tests from the project folder. Details: " + log, exception);
            }
        }

        private static Path projectRoot() {
            Path candidate = Path.of("").toAbsolutePath();
            while (candidate != null) {
                if (Files.isRegularFile(candidate.resolve("docker-compose.yml"))
                        && Files.isRegularFile(candidate.resolve("resources/schema.sql"))) return candidate;
                candidate = candidate.getParent();
            }
            throw new IllegalStateException("Run integration tests from the gradebook project folder.");
        }

        private ProcessBuilder command(String... arguments) {
            List<String> command = new ArrayList<>(List.of("docker", "compose", "-p", project));
            command.addAll(List.of(arguments));
            ProcessBuilder builder = new ProcessBuilder(command).directory(root.toFile());
            builder.environment().put("MYSQL_PORT", "0");
            builder.environment().put("MYSQL_ROOT_PASSWORD", password);
            builder.environment().put("DB_USER", "gradebook");
            builder.environment().put("DB_PASSWORD", password);
            builder.redirectError(ProcessBuilder.Redirect.appendTo(log.toFile()));
            return builder;
        }

        private void run(String... arguments) throws IOException, InterruptedException {
            finish(command(arguments).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile())).start());
        }

        private void finish(Process process) throws IOException, InterruptedException {
            if (!process.waitFor(210, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IOException("Docker Compose timed out; see " + log);
            }
            if (process.exitValue() != 0) throw new IOException("Docker Compose failed; see " + log);
        }

        @Override public synchronized void close() throws IOException, InterruptedException {
            if (external || closed) return;
            closed = true;
            try {
                run("down", "--volumes");
            } finally {
                if (Thread.currentThread() != shutdown) {
                    try { Runtime.getRuntime().removeShutdownHook(shutdown); }
                    catch (IllegalStateException ignored) { /* JVM shutdown already started. */ }
                }
            }
        }

        private void shutdownCleanup() {
            try { close(); }
            catch (Exception exception) { System.err.println("Could not remove test database " + project + "; see " + log); }
        }
    }
}
