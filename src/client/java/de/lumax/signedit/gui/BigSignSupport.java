package de.lumax.signedit.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

interface BigSignSupport {
    void render(GuiGraphicsExtractor graphics);
    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick);
    boolean mouseReleased(MouseButtonEvent event);
    boolean mouseDragged(MouseButtonEvent event, double dx, double dy);
    boolean mouseScrolled(double x, double y, double dx, double dy);
    boolean charTyped(CharacterEvent event, boolean signFocused);
    boolean keyPressed(KeyEvent event, boolean signFocused);
    boolean isEditingText();
    int cursorHeight();
}
