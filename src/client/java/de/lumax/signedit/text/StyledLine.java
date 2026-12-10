package de.lumax.signedit.text;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A sign line and the style of each UTF-16 code unit. Minecraft's text field
 * cursor and component visitor both use UTF-16 offsets.
 */
public class StyledLine {
    private String text;
    private final List<TextStyle> styles = new ArrayList<>();

    public StyledLine() {
        this("");
    }

    public StyledLine(String text) {
        this.text = text;
        for (int i = 0; i < text.length(); i++) {
            styles.add(TextStyle.EMPTY);
        }
    }

    public String getText() {
        return text;
    }

    public void setText(String newText) {
        int start = commonPrefix(text, newText);
        int end = commonSuffixStart(text, newText, start);
        replaceText(newText, start, end);
    }

    public void setFormatting(int start, int end, FormattingType type, boolean value) {
        if (start < 0 || end > text.length() || start >= end) {
            return;
        }
        for (int i = start; i < end; i++) {
            styles.set(i, styles.get(i).withFormatting(type, value));
        }
    }

    public void setColor(int start, int end, @Nullable Integer color) {
        if (start < 0 || end > text.length() || start >= end) {
            return;
        }
        for (int i = start; i < end; i++) {
            styles.set(i, styles.get(i).withColor(color));
        }
    }

    public void replaceText(String newText, int editStart, int editEnd) {
        replaceText(newText, editStart, editEnd, null);
    }

    public void replaceText(String newText, int editStart, int editEnd,
                            @Nullable TextStyle requestedInsertedStyle) {
        int insertedLength = newText.length() - (text.length() - (editEnd - editStart));
        if (editStart < 0 || editEnd < editStart || editEnd > text.length()
                || insertedLength < 0 || editStart + insertedLength > newText.length()
                || !text.regionMatches(0, newText, 0, editStart)
                || !text.regionMatches(editEnd, newText, editStart + insertedLength, text.length() - editEnd)) {
            editStart = commonPrefix(text, newText);
            editEnd = commonSuffixStart(text, newText, editStart);
            insertedLength = newText.length() - (text.length() - (editEnd - editStart));
        }

        TextStyle insertedStyle = requestedInsertedStyle;
        if (insertedStyle == null) {
            insertedStyle = editStart > 0 ? styles.get(editStart - 1)
                    : editEnd < styles.size() ? styles.get(editEnd) : TextStyle.EMPTY;
        }
        styles.subList(editStart, editEnd).clear();
        for (int i = 0; i < insertedLength; i++) {
            styles.add(editStart + i, insertedStyle);
        }
        text = newText;
    }

    public void insertText(int index, String insertedText, List<TextStyle> insertedStyles) {
        if (insertedText.length() != insertedStyles.size()) {
            throw new IllegalArgumentException("Inserted text and styles must have the same length");
        }
        index = Math.clamp(index, 0, text.length());
        styles.addAll(index, insertedStyles);
        text = text.substring(0, index) + insertedText + text.substring(index);
    }

    public TextStyle getStyleAt(int index) {
        return index >= 0 && index < styles.size() ? styles.get(index) : TextStyle.EMPTY;
    }

    private static int commonPrefix(String oldText, String newText) {
        int i = 0;
        int limit = Math.min(oldText.length(), newText.length());
        while (i < limit && oldText.charAt(i) == newText.charAt(i)) {
            i++;
        }
        if (i > 0 && i < oldText.length() && Character.isHighSurrogate(oldText.charAt(i - 1))
                && Character.isLowSurrogate(oldText.charAt(i))) {
            i--;
        }
        return i;
    }

    private static int commonSuffixStart(String oldText, String newText, int prefix) {
        int oldEnd = oldText.length();
        int newEnd = newText.length();
        while (oldEnd > prefix && newEnd > prefix
                && oldText.charAt(oldEnd - 1) == newText.charAt(newEnd - 1)) {
            oldEnd--;
            newEnd--;
        }
        if (oldEnd > prefix && oldEnd < oldText.length()
                && Character.isLowSurrogate(oldText.charAt(oldEnd))
                && Character.isHighSurrogate(oldText.charAt(oldEnd - 1))) {
            oldEnd++;
        }
        return oldEnd;
    }
}
