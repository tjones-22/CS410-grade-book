import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Manages command usage and help, explicitly identifying commands still awaiting implementation. */
public final class CommandHelp {
    private static final Map<String, String> COMMANDS = new LinkedHashMap<>();
    static {
        COMMANDS.put("new-class", "new-class <course> <term> <section> \"<description>\" — create/select a class; term is Fa00, Sp00, or Sm00 with two year digits; add categories explicitly");
        COMMANDS.put("list-classes", "list-classes — list classes and enrollment counts, ordered by term and course");
        COMMANDS.put("select-class", "select-class <course> [<term>] [<section>] — select an exact class or unique section in the latest term; term is Fa00, Sp00, or Sm00 with two year digits");
        COMMANDS.put("show-class", "show-class — show the active class, enrollment count, and its existing records");
        COMMANDS.put("show-categories", "show-categories — list weights and rescaled percentages");
        COMMANDS.put("add-category", "add-category <name> <weight> — add a category with a positive weight");
        COMMANDS.put("show-assignments", "show-assignments — list assignments and category subtotals");
        COMMANDS.put("add-assignment", "add-assignment <name> <category> <points> \"<description>\" — add a positive-point assignment; description is last");
        COMMANDS.put("add-student", "add-student <username> [<student-id> <last> <first>] — create/update and enroll, or enroll an existing username");
        COMMANDS.put("create-student", "create-student <username> <last> <first> — create a student with an automatic ID, without enrollment or a selected class");
        COMMANDS.put("show-students", "show-students [<string>] — list the active class roster or search names/usernames case-insensitively");
        COMMANDS.put("grade", "grade <assignment> <username> <points> — record/replace a grade");
        COMMANDS.put("student-grades", "student-grades <username> — show assignments, category subtotals, total grade, and attempted grade");
        COMMANDS.put("gradebook", "gradebook — list enrolled students and both grade figures, ordered by last name");
        COMMANDS.put("help", "help [<command>] — show all commands or explain one; quote arguments containing spaces");
        COMMANDS.put("quit", "quit — close the connection and exit; Ctrl-D behaves the same way");
        COMMANDS.put("exit", "exit — same as quit");
    }

    // Prevent construction of this usage registry.
    private CommandHelp() {}

    /** Shared command names for terminal completion and highlighting. */
    public static Set<String> names() {
        return java.util.Collections.unmodifiableSet(COMMANDS.keySet());
    }

    // Show all required commands, including clearly marked pending commands, or one usage string.
    public static void print(String command) {
        if (command == null) COMMANDS.values().forEach(System.out::println);
        else System.out.println(usage(command));
    }

    // Find a command's usage or report an unknown command without changing any data.
    public static String usage(String command) {
        String usage = COMMANDS.get(command);
        if (usage == null) throw new IllegalArgumentException("unknown command: " + command + "; type help");
        return usage;
    }
}
