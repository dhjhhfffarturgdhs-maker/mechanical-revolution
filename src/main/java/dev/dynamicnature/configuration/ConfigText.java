package dev.dynamicnature.configuration;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the text of a settings file.
 *
 * <p>The files use a small part of the TOML format: {@code [section]}, {@code name = value} and comments after
 * {@code #}. A value is {@code true}, {@code false}, a number, a text in quotes, or a list of these in brackets.</p>
 */
final class ConfigText {
    private final String text;
    private int position;

    private ConfigText(String text) {
        this.text = text;
    }

    /**
     * @return the values by {@code section.name}
     * @throws ParseException with the number of the line, if the text is not written correctly
     */
    static Map<String, Object> read(String text) throws ParseException {
        return new ConfigText(text).readAll();
    }

    /** Writes a text so that {@link #read} gets it back unchanged. */
    static String quote(String value) {
        return '"' + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\t", "\\t") + '"';
    }

    private Map<String, Object> readAll() throws ParseException {
        Map<String, Object> values = new LinkedHashMap<>();
        String section = "";
        while (true) {
            skipBlank();
            if (isAtEnd()) return values;
            if (peek() == '[') {
                position++;
                section = readName() + ".";
                expect(']');
            } else {
                String name = readName();
                expect('=');
                values.put(section + name, readValue());
            }
            expectEndOfLine();
        }
    }

    private Object readValue() throws ParseException {
        skipSpaces();
        if (isAtEnd()) throw mistake("a value is missing");
        char first = peek();
        if (first == '"' || first == '\'') return readQuoted(first);
        if (first == '[') return readList();
        int start = position;
        while (!isAtEnd() && "\n\r\t #,]".indexOf(peek()) < 0) position++;
        return plainValue(text.substring(start, position));
    }

    private Object plainValue(String word) throws ParseException {
        if (word.equals("true")) return Boolean.TRUE;
        if (word.equals("false")) return Boolean.FALSE;
        String digits = word.replace("_", "");
        try {
            return Long.valueOf(digits);
        } catch (NumberFormatException notWhole) {
            try {
                return Double.valueOf(digits);
            } catch (NumberFormatException noNumber) {
                throw mistake(word.isEmpty() ? "a value is missing" : "\"" + word + "\" is neither a number nor true or false");
            }
        }
    }

    private List<Object> readList() throws ParseException {
        expect('[');
        List<Object> values = new ArrayList<>();
        while (true) {
            skipBlank();
            if (isAtEnd()) throw mistake("the list has no end");
            if (peek() == ']') {
                position++;
                return values;
            }
            values.add(readValue());
            skipBlank();
            if (!isAtEnd() && peek() == ',') position++;
        }
    }

    private String readQuoted(char quote) throws ParseException {
        position++;
        StringBuilder result = new StringBuilder();
        while (!isAtEnd() && peek() != '\n') {
            char next = text.charAt(position++);
            if (next == quote) return result.toString();
            if (next == '\\' && quote == '"' && !isAtEnd()) {
                char escaped = text.charAt(position++);
                next = switch (escaped) {
                    case 'n' -> '\n';
                    case 't' -> '\t';
                    default -> escaped;
                };
            }
            result.append(next);
        }
        throw mistake("the closing quote is missing");
    }

    private String readName() throws ParseException {
        skipSpaces();
        int start = position;
        while (!isAtEnd() && (Character.isLetterOrDigit(peek()) || peek() == '_' || peek() == '-' || peek() == '.')) position++;
        if (start == position) throw mistake("a name is missing");
        return text.substring(start, position);
    }

    private void expect(char wanted) throws ParseException {
        skipSpaces();
        if (isAtEnd() || peek() != wanted) throw mistake("'" + wanted + "' is missing");
        position++;
    }

    private void expectEndOfLine() throws ParseException {
        skipSpaces();
        if (isAtEnd() || peek() == '#' || peek() == '\n' || peek() == '\r') return;
        throw mistake("something is written after the end of the value");
    }

    private void skipSpaces() {
        while (!isAtEnd() && (peek() == ' ' || peek() == '\t')) position++;
    }

    /** Skips spaces, empty lines and comments. */
    private void skipBlank() {
        while (!isAtEnd()) {
            if (peek() == '#') {
                while (!isAtEnd() && peek() != '\n') position++;
            } else if (Character.isWhitespace(peek()) || peek() == '\uFEFF') {
                position++;
            } else {
                return;
            }
        }
    }

    private boolean isAtEnd() {
        return position >= text.length();
    }

    private char peek() {
        return text.charAt(position);
    }

    private ParseException mistake(String what) {
        int line = 1 + (int) text.substring(0, Math.min(position, text.length())).chars().filter(c -> c == '\n').count();
        return new ParseException("line " + line + ": " + what, line);
    }
}
