import java.sql.SQLException;
import java.util.List;

/** Creates a global student identity independently of the selected class or enrollment. */
public final class CreateStudentCommand {
    private final GradebookService service;

    public CreateStudentCommand(GradebookService service) {
        this.service = service;
    }

    public void execute(List<String> words) throws SQLException {
        if (words.size() != 4) {
            throw new IllegalArgumentException("usage: " + CommandHelp.usage("create-student"));
        }
        int id = service.createStudent(words.get(1), words.get(2), words.get(3));
        System.out.println("Student created: " + words.get(1) + " (ID " + id + ").");
    }
}
