package de.lumax.signedit.gui;

import dev.chililisoup.bigsignwriter.gui.sign.FontSelectionWidget;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BigSignFontSelectionWidgetTest {
    @Test
    void consumesExpansionClickEvenWhenUpstreamReturnsFalse() {
        FontSelectionWidget.Entry entry = mock(FontSelectionWidget.Entry.class);
        MouseButtonEvent click = new MouseButtonEvent(95, 105, new MouseButtonInfo(1, 0));
        when(entry.isMouseOver(95, 105)).thenReturn(true);
        when(entry.getRectangle()).thenReturn(new ScreenRectangle(100, 100, 100, 20));
        when(entry.mouseClicked(click, false)).thenReturn(false);

        assertTrue(BigSignFontSelectionWidget.handleExpansion(List.of(entry), click, false));
        verify(entry).mouseClicked(click, false);
    }

    @Test
    void leavesOrdinarySelectionAndNonLeftClicksAlone() {
        FontSelectionWidget.Entry entry = mock(FontSelectionWidget.Entry.class);
        MouseButtonEvent rowClick = new MouseButtonEvent(105, 105, new MouseButtonInfo(1, 0));
        when(entry.isMouseOver(105, 105)).thenReturn(true);
        when(entry.getRectangle()).thenReturn(new ScreenRectangle(100, 100, 100, 20));

        assertFalse(BigSignFontSelectionWidget.handleExpansion(List.of(entry), rowClick, false));
        assertFalse(BigSignFontSelectionWidget.handleExpansion(List.of(entry),
                new MouseButtonEvent(95, 105, new MouseButtonInfo(2, 0)), false));
        verify(entry, never()).mouseClicked(any(), anyBoolean());
    }
}
