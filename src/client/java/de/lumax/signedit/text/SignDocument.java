package de.lumax.signedit.text;

import de.lumax.signedit.config.AutoLineBreakMode;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.level.block.entity.SignText;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;

/** The four editable lines on one side of a sign. Positions are UTF-16 offsets. */
public final class SignDocument {
    public record Position(int line, int index) implements Comparable<Position> {
        @Override
        public int compareTo(Position other) {
            int comparison = Integer.compare(line, other.line);
            return comparison != 0 ? comparison : Integer.compare(index, other.index);
        }
    }

    private StyledLine[] lines = new StyledLine[SignText.LINES];
    private Position cursor = new Position(0, 0);
    private Position anchor = cursor;

    public SignDocument(SignText initial) {
        for (int i = 0; i < lines.length; i++) {
            StyledLine line = new StyledLine();
            lines[i] = line;
            initial.getMessages(false).get(i).visit((style, part) -> {
                TextStyle textStyle = new TextStyle(style.isBold(), style.isItalic(), style.isUnderlined(),
                        style.isStrikethrough(), style.isObfuscated(),
                        style.getColor() == null ? null : style.getColor().getValue());
                line.insertText(line.getText().length(), part,
                        java.util.Collections.nCopies(part.length(), textStyle));
                return Optional.empty();
            }, null, Style.EMPTY);
        }
    }

    public String text(int line) {
        return lines[line].getText();
    }

    public SignDocument copy() {
        SignDocument result = new SignDocument(SignText.EMPTY);
        result.lines = copyLines();
        result.cursor = cursor;
        result.anchor = anchor;
        return result;
    }

    public Position cursor() {
        return cursor;
    }

    public Position anchor() {
        return anchor;
    }

    public boolean hasSelection() {
        return !cursor.equals(anchor);
    }

    public void moveTo(int line, int index, boolean extend) {
        line = Math.clamp(line, 0, lines.length - 1);
        index = Math.clamp(index, 0, text(line).length());
        if (index > 0 && index < text(line).length()
                && Character.isHighSurrogate(text(line).charAt(index - 1))
                && Character.isLowSurrogate(text(line).charAt(index))) {
            index--;
        }
        cursor = new Position(line, index);
        if (!extend) {
            anchor = cursor;
        }
    }

    public void selectAll() {
        anchor = new Position(0, 0);
        cursor = new Position(lines.length - 1, text(lines.length - 1).length());
    }

    public int selectionStart(int line) {
        Position first = first();
        Position last = last();
        if (!hasSelection() || line < first.line() || line > last.line()) return 0;
        return line == first.line() ? first.index() : 0;
    }

    public int selectionEnd(int line) {
        Position first = first();
        Position last = last();
        if (!hasSelection() || line < first.line() || line > last.line()) return 0;
        return line == last.line() ? last.index() : text(line).length();
    }

    public String selectedText() {
        if (!hasSelection()) return "";
        Position first = first();
        Position last = last();
        StringBuilder result = new StringBuilder();
        for (int line = first.line(); line <= last.line(); line++) {
            if (line > first.line()) result.append('\n');
            result.append(text(line), selectionStart(line), selectionEnd(line));
        }
        return result.toString();
    }

    public void format(FormattingType type, boolean enabled) {
        for (int line = 0; line < lines.length; line++) {
            lines[line].setFormatting(selectionStart(line), selectionEnd(line), type, enabled);
        }
    }

    public void color(Integer color) {
        for (int line = 0; line < lines.length; line++) {
            lines[line].setColor(selectionStart(line), selectionEnd(line), color);
        }
    }

    public TextStyle styleAtCursor() {
        return styleBefore(cursor);
    }

    public TextStyle styleBefore(Position position) {
        return position.index() > 0
                ? lines[position.line()].getStyleAt(position.index() - 1) : TextStyle.EMPTY;
    }

    public void replaceLineRange(int line, String value, int start, int end, TextStyle insertedStyle) {
        String old = text(line);
        int insertedLength = value.length() - (old.length() - (end - start));
        if (start < 0 || end < start || end > old.length() || insertedLength < 0
                || start + insertedLength > value.length()
                || !old.regionMatches(0, value, 0, start)
                || !old.regionMatches(end, value, start + insertedLength, old.length() - end)) {
            throw new IllegalArgumentException("Invalid sign line replacement range");
        }
        lines[line].replaceText(value, start, end, insertedStyle);
    }

    public Component component(int line) {
        return component(line, 0, text(line).length());
    }

    public Component component(int line, int start, int end) {
        StyledLine value = lines[line];
        start = Math.clamp(start, 0, value.getText().length());
        end = Math.clamp(end, start, value.getText().length());
        var result = Component.empty();
        for (int index = start; index < end;) {
            TextStyle style = value.getStyleAt(index);
            int next = index + 1;
            while (next < end && style.equals(value.getStyleAt(next))) next++;
            result.append(Component.literal(value.getText().substring(index, next))
                    .setStyle(style.toMinecraftStyle()));
            index = next;
        }
        return result;
    }

    public SignText toSignText(SignText base) {
        SignText.Mutable result = base.asMutable();
        for (int line = 0; line < lines.length; line++) {
            Component value = component(line);
            result.setLine(line, value, value);
        }
        return result.asImmutable();
    }

    public boolean insert(String insertion, TextStyle style, AutoLineBreakMode mode, boolean loop,
                          int maxWidth, ToIntFunction<Component> width) {
        if (insertion.length() > 384 * lines.length + lines.length - 1) return false;
        StyledLine[] before = copyLines();
        Position previousCursor = cursor;
        Position previousAnchor = anchor;
        deleteSelection();
        String[] parts = insertion.split("\n", -1);
        boolean success = true;
        for (int part = 0; part < parts.length && success; part++) {
            int line = cursor.line();
            int index = cursor.index();
            String value = parts[part];
            lines[line].insertText(index, value, java.util.Collections.nCopies(value.length(), style));
            cursor = new Position(line, index + value.length());
            anchor = cursor;
            success = fitFrom(line, mode, loop, maxWidth, width);
            if (success && part + 1 < parts.length) success = splitLine();
        }
        if (!success) {
            lines = before;
            cursor = previousCursor;
            anchor = previousAnchor;
            return false;
        }
        anchor = cursor;
        return true;
    }

    public boolean delete(boolean backwards, AutoLineBreakMode mode, boolean loop, int maxWidth,
                          ToIntFunction<Component> width) {
        if (hasSelection()) {
            return insert("", TextStyle.EMPTY, mode, loop, maxWidth, width);
        }
        String value = text(cursor.line());
        int index = cursor.index();
        if ((backwards && index == 0) || (!backwards && index == value.length())) {
            int otherLine = cursor.line() + (backwards ? -1 : 1);
            if (otherLine < 0 || otherLine >= lines.length) return false;
            Position previous = cursor;
            anchor = new Position(otherLine, backwards ? text(otherLine).length() : 0);
            if (insert("", TextStyle.EMPTY, mode, loop, maxWidth, width)) return true;
            anchor = previous;
            return false;
        }
        int other = value.offsetByCodePoints(index, backwards ? -1 : 1);
        int start = Math.min(index, other);
        int end = Math.max(index, other);
        lines[cursor.line()].replaceText(value.substring(0, start) + value.substring(end), start, end);
        cursor = new Position(cursor.line(), start);
        anchor = cursor;
        return true;
    }

    private boolean splitLine() {
        int line = cursor.line();
        if (line == lines.length - 1 || !text(lines.length - 1).isEmpty()) return false;
        int index = cursor.index();
        StyledLine current = lines[line];
        String value = current.getText();
        StyledLine suffix = new StyledLine();
        List<TextStyle> suffixStyles = new ArrayList<>();
        for (int i = index; i < value.length(); i++) suffixStyles.add(current.getStyleAt(i));
        suffix.insertText(0, value.substring(index), suffixStyles);
        current.replaceText(value.substring(0, index), index, value.length());
        for (int i = lines.length - 1; i > line + 1; i--) lines[i] = lines[i - 1];
        lines[line + 1] = suffix;
        cursor = new Position(line + 1, 0);
        anchor = cursor;
        return true;
    }

    private boolean fitFrom(int firstLine, AutoLineBreakMode mode, boolean loop, int maxWidth,
                            ToIntFunction<Component> width) {
        int line = firstLine;
        int incomingEnd = -1;
        for (int visited = 0; visited < lines.length; visited++) {
            String value = text(line);
            if (value.length() <= 384 && width.applyAsInt(component(line)) <= maxWidth) return true;
            if (mode == AutoLineBreakMode.OFF) return false;
            int next = line + 1;
            if (next == lines.length) {
                if (!loop) return false;
                next = 0;
            }
            int split = 0;
            while (split < value.length()) {
                int candidate = value.offsetByCodePoints(split, 1);
                if (candidate > 384 || width.applyAsInt(component(line, 0, candidate)) > maxWidth) break;
                split = candidate;
            }
            if (split == 0) return false;
            if (mode == AutoLineBreakMode.MOVE_WORD_TO_NEXT_LINE) {
                int wordStart = split;
                while (wordStart > 0 && !Character.isWhitespace(value.charAt(wordStart - 1))) wordStart--;
                if (incomingEnd > 0 && incomingEnd <= split && wordStart < incomingEnd) {
                    split = incomingEnd;
                } else if (wordStart > 0) {
                    split = wordStart;
                }
            }
            String suffix = value.substring(split);
            List<TextStyle> suffixStyles = new ArrayList<>(suffix.length());
            for (int i = split; i < value.length(); i++) suffixStyles.add(lines[line].getStyleAt(i));
            lines[line].replaceText(value.substring(0, split), split, value.length());
            lines[next].insertText(0, suffix, suffixStyles);
            if (cursor.line() == line && cursor.index() > split) {
                cursor = new Position(next, cursor.index() - split);
            } else if (cursor.line() == next) {
                cursor = new Position(next, cursor.index() + suffix.length());
            }
            incomingEnd = suffix.length();
            line = next;
        }
        return text(line).length() <= 384 && width.applyAsInt(component(line)) <= maxWidth;
    }

    private void deleteSelection() {
        if (!hasSelection()) return;
        Position first = first();
        Position last = last();
        StyledLine firstLine = lines[first.line()];
        StyledLine lastLine = lines[last.line()];
        String firstText = firstLine.getText();
        String lastText = lastLine.getText();
        List<TextStyle> suffixStyles = new ArrayList<>();
        for (int i = last.index(); i < lastText.length(); i++) suffixStyles.add(lastLine.getStyleAt(i));
        firstLine.replaceText(firstText.substring(0, first.index()), first.index(), firstText.length());
        firstLine.insertText(first.index(), lastText.substring(last.index()), suffixStyles);
        if (first.line() != last.line()) {
            int removed = last.line() - first.line();
            for (int i = first.line() + 1; i < lines.length; i++) {
                int source = i + removed;
                lines[i] = source < lines.length ? lines[source] : new StyledLine();
            }
        }
        cursor = first;
        anchor = cursor;
    }

    private Position first() {
        return cursor.compareTo(anchor) <= 0 ? cursor : anchor;
    }

    private Position last() {
        return cursor.compareTo(anchor) >= 0 ? cursor : anchor;
    }

    private StyledLine[] copyLines() {
        StyledLine[] result = new StyledLine[lines.length];
        for (int i = 0; i < lines.length; i++) result[i] = copy(lines[i]);
        return result;
    }

    private static StyledLine copy(StyledLine source) {
        StyledLine result = new StyledLine();
        List<TextStyle> styles = new ArrayList<>(source.getText().length());
        for (int i = 0; i < source.getText().length(); i++) styles.add(source.getStyleAt(i));
        result.insertText(0, source.getText(), styles);
        return result;
    }
}
