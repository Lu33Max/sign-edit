package de.lumax.signedit.text;

import de.lumax.signedit.config.AutoLineBreakMode;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SignText;
import org.junit.jupiter.api.Test;

import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

class SignDocumentTest {
    private static final ToIntFunction<Component> WIDTH = value -> value.getString().codePointCount(0, value.getString().length());
    private static final TextStyle RED = TextStyle.EMPTY.withColor(0xff0000);

    @Test
    void preservesExistingFormattingAcrossSignTextRoundTrip() {
        SignText.Mutable text = SignText.EMPTY.asMutable();
        text.setLine(0, Component.literal("red").withStyle(style -> style.withColor(0xff0000))
                .append(Component.literal(" bold").withStyle(style -> style.withBold(true))));
        SignDocument restored = new SignDocument(new SignDocument(text.asImmutable()).toSignText(SignText.EMPTY));
        assertEquals("red bold", restored.text(0));
        assertEquals(0xff0000, restored.component(0, 0, 1).getSiblings().getFirst().getStyle().getColor().getValue());
        assertTrue(restored.component(0, 4, 5).getSiblings().getFirst().getStyle().isBold());
    }

    @Test
    void replacesExactRepeatedCharacterRangeWithoutChangingOtherStyles() {
        SignDocument original = new SignDocument(SignText.EMPTY);
        assertTrue(original.insert("aa", RED, AutoLineBreakMode.OFF, false, 10, WIDTH));
        original.moveTo(0, 1, false);
        original.moveTo(0, 2, true);
        original.format(FormattingType.BOLD, true);
        SignDocument copy = original.copy();

        TextStyle yellow = TextStyle.EMPTY.withColor(0xffff55);
        copy.replaceLineRange(0, "aaa", 1, 1, yellow);
        assertEquals(RED, copy.styleBefore(new SignDocument.Position(0, 1)));
        assertEquals(yellow, copy.styleBefore(new SignDocument.Position(0, 2)));
        assertEquals(RED.withBold(true), copy.styleBefore(new SignDocument.Position(0, 3)));
        assertEquals("aa", original.text(0));
        assertEquals("a", original.selectedText());

        copy.replaceLineRange(0, "aa", 1, 2, yellow);
        assertEquals(RED.withBold(true), copy.styleBefore(new SignDocument.Position(0, 2)));
        assertThrows(IllegalArgumentException.class, () -> copy.replaceLineRange(0, "ab", 0, 0, yellow));
        assertEquals("aa", copy.text(0));
    }

    @Test
    void wrapsCharacterAndPreservesStyle() {
        SignDocument doc = new SignDocument(SignText.EMPTY);
        assertTrue(doc.insert("abcde", RED, AutoLineBreakMode.JUMP_TO_NEXT_LINE, false, 4, WIDTH));
        assertEquals("abcd", doc.text(0));
        assertEquals("e", doc.text(1));
        assertEquals(new SignDocument.Position(1, 1), doc.cursor());
        assertEquals(RED, doc.styleAtCursor());
    }

    @Test
    void wrapsWholeWordAndCascadesIntoOccupiedLines() {
        SignDocument doc = new SignDocument(SignText.EMPTY);
        doc.moveTo(1, 0, false);
        assertTrue(doc.insert("tail", TextStyle.EMPTY, AutoLineBreakMode.OFF, false, 8, WIDTH));
        doc.moveTo(0, 0, false);
        assertTrue(doc.insert("one three", RED, AutoLineBreakMode.MOVE_WORD_TO_NEXT_LINE, false, 8, WIDTH));
        assertEquals("one ", doc.text(0));
        assertEquals("three", doc.text(1));
        assertEquals("tail", doc.text(2));
        assertEquals(new SignDocument.Position(1, 5), doc.cursor());
    }

    @Test
    void fullSignRejectsOverflowWithoutChangingSelectionOrText() {
        SignDocument doc = new SignDocument(SignText.EMPTY);
        doc.moveTo(3, 0, false);
        assertTrue(doc.insert("abcd", RED, AutoLineBreakMode.OFF, false, 4, WIDTH));
        assertFalse(doc.insert("e", TextStyle.EMPTY, AutoLineBreakMode.JUMP_TO_NEXT_LINE, false, 4, WIDTH));
        assertEquals("abcd", doc.text(3));
        assertEquals(new SignDocument.Position(3, 4), doc.cursor());
        assertEquals(RED, doc.styleAtCursor());
    }

    @Test
    void reverseSelectionFormatsAndReplacesAcrossLines() {
        SignDocument doc = new SignDocument(SignText.EMPTY);
        assertTrue(doc.insert("abc", RED, AutoLineBreakMode.OFF, false, 20, WIDTH));
        doc.moveTo(1, 0, false);
        assertTrue(doc.insert("def", TextStyle.EMPTY, AutoLineBreakMode.OFF, false, 20, WIDTH));
        doc.moveTo(1, 2, false);
        doc.moveTo(0, 1, true);
        assertEquals("bc\nde", doc.selectedText());
        doc.format(FormattingType.BOLD, true);
        doc.color(0x123456);
        assertEquals(0x123456, doc.component(0, 1, 2).getSiblings().getFirst().getStyle().getColor().getValue());
        assertEquals(0x123456, doc.component(1, 1, 2).getSiblings().getFirst().getStyle().getColor().getValue());
        assertNull(doc.component(1, 2, 3).getSiblings().getFirst().getStyle().getColor());
        assertTrue(doc.insert("X", TextStyle.EMPTY, AutoLineBreakMode.OFF, false, 20, WIDTH));
        assertEquals("aXf", doc.text(0));
        assertEquals("", doc.text(1));
        doc.moveTo(0, 1, false);
        assertEquals(RED, doc.styleAtCursor());
    }

    @Test
    void wrappingCanCycleToFirstLine() {
        SignDocument doc = new SignDocument(SignText.EMPTY);
        doc.moveTo(3, 0, false);
        assertTrue(doc.insert("abcde", RED, AutoLineBreakMode.JUMP_TO_NEXT_LINE, true, 4, WIDTH));
        assertEquals("abcd", doc.text(3));
        assertEquals("e", doc.text(0));
        assertEquals(new SignDocument.Position(0, 1), doc.cursor());
    }

    @Test
    void pastesMultipleLinesAndPreservesSuffixFormatting() {
        SignDocument doc = new SignDocument(SignText.EMPTY);
        assertTrue(doc.insert("abcd", RED, AutoLineBreakMode.OFF, false, 10, WIDTH));
        doc.moveTo(0, 2, false);
        assertTrue(doc.insert("X\nY", TextStyle.EMPTY, AutoLineBreakMode.OFF, false, 10, WIDTH));
        assertEquals("abX", doc.text(0));
        assertEquals("Ycd", doc.text(1));
        doc.moveTo(1, 3, false);
        assertEquals(RED, doc.styleAtCursor());
    }

    @Test
    void multilinePasteRollsBackWhenThereAreNotEnoughLines() {
        SignDocument doc = new SignDocument(SignText.EMPTY);
        assertTrue(doc.insert("keep", RED, AutoLineBreakMode.OFF, false, 10, WIDTH));
        doc.moveTo(3, 0, false);
        assertTrue(doc.insert("last", RED, AutoLineBreakMode.OFF, false, 10, WIDTH));
        doc.moveTo(0, 2, false);
        assertFalse(doc.insert("x\ny", TextStyle.EMPTY, AutoLineBreakMode.OFF, false, 10, WIDTH));
        assertEquals("keep", doc.text(0));
        assertEquals("last", doc.text(3));
        assertEquals(new SignDocument.Position(0, 2), doc.cursor());
    }

    @Test
    void deletingAcrossLineBoundaryDoesNotLoseTextWhenItCannotFit() {
        SignDocument doc = new SignDocument(SignText.EMPTY);
        assertTrue(doc.insert("abcd", RED, AutoLineBreakMode.OFF, false, 4, WIDTH));
        doc.moveTo(1, 0, false);
        assertTrue(doc.insert("e", RED, AutoLineBreakMode.OFF, false, 4, WIDTH));
        doc.moveTo(1, 0, false);
        assertFalse(doc.delete(true, AutoLineBreakMode.OFF, false, 4, WIDTH));
        assertEquals("abcd", doc.text(0));
        assertEquals("e", doc.text(1));
        assertEquals(new SignDocument.Position(1, 0), doc.cursor());
        assertFalse(doc.hasSelection());
    }

    @Test
    void cursorCannotSplitSupplementaryCharacters() {
        SignDocument doc = new SignDocument(SignText.EMPTY);
        assertTrue(doc.insert("\ud83d\ude00x", RED, AutoLineBreakMode.OFF, false, 10, WIDTH));
        doc.moveTo(0, 1, false);
        assertEquals(new SignDocument.Position(0, 0), doc.cursor());
        assertTrue(doc.delete(false, AutoLineBreakMode.OFF, false, 10, WIDTH));
        assertEquals("x", doc.text(0));
    }
}
