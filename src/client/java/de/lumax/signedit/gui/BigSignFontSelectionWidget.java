package de.lumax.signedit.gui;

import dev.chililisoup.bigsignwriter.gui.sign.FontSelectionWidget;
import dev.chililisoup.bigsignwriter.input.SignEditContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.List;

final class BigSignFontSelectionWidget extends FontSelectionWidget {
    BigSignFontSelectionWidget(Minecraft minecraft, int width, int height, int x, int y, int entryHeight,
                               int lineCount, Runnable onSelect, SignEditContext context) {
        super(minecraft, width, height, x, y, entryHeight, lineCount, onSelect, context);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (isOpen() && isMouseOver(event.x(), event.y())
                && handleExpansion(children(), event, doubleClick)) return true;
        return super.mouseClicked(event, doubleClick);
    }

    static boolean handleExpansion(List<Entry> entries, MouseButtonEvent event, boolean doubleClick) {
        if (!event.isLeftMouse()) return false;
        for (Entry entry : entries) {
            if (entry.isMouseOver(event.x(), event.y())
                    && !entry.getRectangle().containsPoint((int) event.x(), (int) event.y())) {
                entry.mouseClicked(event, doubleClick);
                return true;
            }
        }
        return false;
    }
}
