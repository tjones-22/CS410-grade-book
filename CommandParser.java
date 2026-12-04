import java.util.ArrayList;
import java.util.List;

/** Splits one shell command into arguments while preserving double-quoted text. */
public final class CommandParser {
    // Keep the parser stateless.
    private CommandParser() {}

    // Recognize whitespace, quoted arguments, and escaped quotes/backslashes without executing input.
    public static List<String> parse(String line) {
        List<String> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        boolean quoted = false;
        boolean started = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '\\' && i + 1 < line.length()
                    && (line.charAt(i + 1) == '"' || line.charAt(i + 1) == '\\')) {
                word.append(line.charAt(++i));
                started = true;
            } else if (ch == '"') {
                quoted = !quoted;
                started = true;
            } else if (Character.isWhitespace(ch) && !quoted) {
                if (started) {
                    words.add(word.toString());
                    word.setLength(0);
                    started = false;
                }
            } else {
                word.append(ch);
                started = true;
            }
        }
        if (quoted) throw new IllegalArgumentException("unclosed double quote");
        if (started) words.add(word.toString());
        return words;
    }
}
