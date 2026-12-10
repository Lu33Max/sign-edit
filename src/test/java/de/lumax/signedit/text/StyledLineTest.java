package de.lumax.signedit.text;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StyledLineTest {
    private static final TextStyle RED = TextStyle.EMPTY.withColor(0xff0000);
    private static final TextStyle BOLD = TextStyle.EMPTY.withBold(true);

    @Test
    void preservesStylesAroundInsertionAndDeletion() {
        StyledLine line = new StyledLine("abcd");
        line.setColor(0, 2, 0xff0000);
        line.setFormatting(2, 4, FormattingType.BOLD, true);
        line.replaceText("abXYcd", 2, 2, TextStyle.EMPTY);
        assertEquals(List.of(RED, RED, TextStyle.EMPTY, TextStyle.EMPTY, BOLD, BOLD),
                styles(line));
        line.replaceText("ad", 1, 5);
        assertEquals(List.of(RED, BOLD), styles(line));
    }

    @Test
    void infersEditWhenProvidedOffsetsAreStale() {
        StyledLine line = new StyledLine("hello");
        line.setColor(4, 5, 0xff0000);
        line.replaceText("hello!", 0, 0, BOLD);
        assertEquals(RED, line.getStyleAt(4));
        assertEquals(BOLD, line.getStyleAt(5));
    }

    @Test
    void replacingTextWithoutExplicitOffsetsKeepsUnchangedStyles() {
        StyledLine line = new StyledLine("abc");
        line.setColor(2, 3, 0xff0000);
        line.setText("axbc");
        assertEquals(RED, line.getStyleAt(3));
        line.setColor(3, 4, null);
        assertEquals(TextStyle.EMPTY, line.getStyleAt(3));
    }

    @Test
    void replacingSupplementaryCharactersDoesNotRetainHalfAnOldStyle() {
        StyledLine line = new StyledLine("\ud83d\ude00");
        line.setColor(0, 2, 0xff0000);
        line.replaceText("\ud83d\ude01", -1, -1, BOLD);
        assertEquals(List.of(BOLD, BOLD), styles(line));
    }

    private static List<TextStyle> styles(StyledLine line) {
        return java.util.stream.IntStream.range(0, line.getText().length())
                .mapToObj(line::getStyleAt).toList();
    }
}
