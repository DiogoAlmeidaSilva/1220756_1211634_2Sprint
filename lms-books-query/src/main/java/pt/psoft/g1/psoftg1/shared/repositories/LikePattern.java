package pt.psoft.g1.psoftg1.shared.repositories;

import java.util.regex.Pattern;

public final class LikePattern {

    private LikePattern() {
    }

    public static Pattern contains(String text) {
        return toRegex("%" + text + "%");
    }

    public static Pattern startsWith(String text) {
        return toRegex(text + "%");
    }

    private static Pattern toRegex(String like) {
        final StringBuilder regex = new StringBuilder("^");
        boolean escaped = false;
        for (char c : like.toCharArray()) {
            if (escaped) {
                appendLiteral(regex, c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '%') {
                regex.append(".*");
            } else if (c == '_') {
                regex.append('.');
            } else {
                appendLiteral(regex, c);
            }
        }
        return Pattern.compile(regex.append('$').toString(), Pattern.DOTALL);
    }

    private static void appendLiteral(StringBuilder regex, char c) {
        if (c < 128 && !Character.isLetterOrDigit(c) && !Character.isWhitespace(c))
            regex.append('\\');
        regex.append(c);
    }
}
