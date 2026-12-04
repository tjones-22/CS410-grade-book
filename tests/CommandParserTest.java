import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Verifies command tokenization independently of MySQL and command execution. */
public class CommandParserTest {
    // Keep spaces inside a quoted name/description and preserve escaped literal quotes.
    @Test void quotedArgumentsAndEscapes() {
        assertEquals(List.of("add-assignment", "HW one", "home work", "100", "A \"quoted\" task"),
                CommandParser.parse("add-assignment \"HW one\" \"home work\" 100 \"A \\\"quoted\\\" task\""));
    }

    // Unclosed quotes must not become a partially executed mutation.
    @Test void unclosedQuoteFails() {
        assertThrows(IllegalArgumentException.class, () -> CommandParser.parse("new-class \"unfinished"));
    }

    // Preserve an explicitly empty argument so the command validator can reject it.
    @Test void emptyArgumentsAreNotLost() {
        assertEquals(List.of("add-category", "", "10"), CommandParser.parse("add-category \"\" 10"));
        assertEquals(List.of(), CommandParser.parse(" \t "));
    }

    // Escaping a backslash must not execute a shell command or consume unrelated characters.
    @Test void backslashesAndShellTextAreLiteral() {
        assertEquals(List.of("help", "$(echo hi)"), CommandParser.parse("help \"$(echo hi)\""));
        assertEquals(List.of("a\\b"), CommandParser.parse("a\\\\b"));
    }
}
