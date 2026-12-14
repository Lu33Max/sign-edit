package de.lumax.signedit.gui;

import de.lumax.signedit.compat.BigSignWriterCursor;
import de.lumax.signedit.compat.BigSignWriterCursorBinding;
import de.lumax.signedit.compat.BigSignWriterEditTarget;
import de.lumax.signedit.config.AutoLineBreakMode;
import de.lumax.signedit.text.SignDocument;
import de.lumax.signedit.text.TextStyle;
import dev.chililisoup.bigsignwriter.BigSignWriter;
import dev.chililisoup.bigsignwriter.config.BigSignWriterConfig;
import dev.chililisoup.bigsignwriter.gui.config.BigSignWriterConfigScreen;
import dev.chililisoup.bigsignwriter.gui.sign.FontSelectionWidget;
import dev.chililisoup.bigsignwriter.gui.sign.SymbolPickerWidget;
import dev.chililisoup.bigsignwriter.inject.BigSignEditScreen;
import dev.chililisoup.bigsignwriter.input.SignEditContext;
import dev.chililisoup.bigsignwriter.util.TextFieldHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

final class BigSignWriterBridge implements BigSignSupport, BigSignEditScreen, BigSignWriterCursor,
        BigSignWriterEditTarget {
    private final RichSignScreen screen;
    private final Minecraft minecraft;
    private final Font font;
    private final int maxWidth;
    private final String[] messages = new String[SignText.LINES];
    private final SignEditContext context;
    private final FontSelectionWidget fonts;
    private final @Nullable SymbolPickerWidget symbols;
    private final @Nullable Button configButton;
    private final @Nullable Button symbolsButton;
    private @Nullable AbstractWidget captured;
    private @Nullable SignDocument working;
    private int line;
    private int cursor;
    private int anchor;
    private int replacementStart = -1;
    private int replacementEnd;
    private boolean changed;
    private boolean removedSelection;
    private boolean insertedGlyph;
    private boolean symbolMode;
    private @Nullable Integer color;

    BigSignWriterBridge(RichSignScreen screen, Minecraft minecraft, Font font, SignBlockEntity sign,
                        SignText text, int signX, int width, int height) {
        this.screen = screen;
        this.minecraft = minecraft;
        this.font = font;
        this.maxWidth = sign.getMaxTextLineWidth();
        syncMessages(screen.document());
        // The cursor-delegate mixin replaces the helper's vanilla sign fields.
        TextFieldHelper helper = new TextFieldHelper(null);
        ((BigSignWriterCursorBinding) (Object) helper).signedit$setCursorDelegate(this);
        context = new SignEditContext(sign, text, font, () -> symbolMode, messages, helper, this);

        int pickerX = Math.max(6, signX - 185);
        int x = Math.max(20, pickerX + 135);
        int menuWidth = Math.max(60, Math.min(170, width - x - 20));
        x = Math.max(20, Math.min(x, width - menuWidth - 20));
        int y = 35;
        int menuHeight = Math.max(50, Math.min(200, height - y - 25));
        fonts = new FontSelectionWidget(minecraft, menuWidth, menuHeight, x, y, 20,
                SignText.LINES, context.fontTyper::fixCursor, context);

        configButton = BigSignWriterConfig.MAIN_CONFIG.showConfigButton
                ? Button.builder(Component.literal("..."), button ->
                        minecraft.gui.setScreen(new BigSignWriterConfigScreen(screen)))
                .bounds(x - 19, y, 18, 20)
                .tooltip(Tooltip.create(Component.translatable("bigsignwriter.config"))).build() : null;
        if (BigSignWriterConfig.MAIN_CONFIG.showSymbolsButton) {
            symbols = new SymbolPickerWidget(minecraft, context, x, y, menuWidth, menuHeight,
                    screen::reloadBigSignWidgets, visible -> {
                        symbolMode = visible;
                        if (!visible) context.fontTyper.fixCursor();
                        fonts.setOpen(false);
                        fonts.setVisible(!visible);
                    });
            symbolsButton = Button.builder(Component.literal("S"), button -> symbols.toggleVisibility())
                    .bounds(x + menuWidth + 1, y, 18, 20)
                    .tooltip(Tooltip.create(Component.translatable("bigsignwriter.symbols"))).build();
            symbols.initForSignEditScreen();
        } else {
            symbols = null;
            symbolsButton = null;
        }
    }

    @Override
    public void render(GuiGraphicsExtractor graphics) {
        fonts.extractRenderState(graphics);
        if (symbols != null) symbols.extractRenderState(graphics);
        if (configButton != null) configButton.extractRenderState(graphics);
        if (symbolsButton != null) symbolsButton.extractRenderState(graphics);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return transact(() -> {
            if (click(configButton, event, doubleClick) || click(symbolsButton, event, doubleClick)
                    || click(symbols, event, doubleClick) || click(fonts, event, doubleClick)) return true;
            if (fonts.isOpen()) fonts.setOpen(false);
            return false;
        });
    }

    private boolean click(@Nullable AbstractWidget widget, MouseButtonEvent event, boolean doubleClick) {
        if (widget == null || !widget.isActive() || !widget.isMouseOver(event.x(), event.y())) return false;
        if (!widget.mouseClicked(event, doubleClick)) return false;
        if (event.isLeftMouse() && widget.shouldTakeFocusAfterInteraction()) captured = widget;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (captured == null) return false;
        AbstractWidget widget = captured;
        captured = null;
        return transact(() -> widget.mouseReleased(event));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return captured != null && transact(() -> captured.mouseDragged(event, dx, dy));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        return transact(() -> {
            if (symbols != null && symbols.isActive() && symbols.isMouseOver(x, y)
                    && symbols.mouseScrolled(x, y, dx, dy)) return true;
            return fonts.isActive() && fonts.isMouseOver(x, y) && fonts.mouseScrolled(x, y, dx, dy);
        });
    }

    @Override
    public boolean charTyped(CharacterEvent event, boolean signFocused) {
        return transact(() -> {
            if (symbols != null && symbols.isControllingKeyboard()) return symbols.charTyped(event);
            if (!signFocused || BigSignWriter.isVanillaTyping() || !event.isAllowedChatCharacter()) return false;
            context.fontTyper.charTyped(Character.toChars(event.codepoint())[0]);
            return true;
        });
    }

    @Override
    public boolean keyPressed(KeyEvent event, boolean signFocused) {
        return transact(() -> {
            if (symbols != null && symbols.isActive() && symbols.keyPressed(event)) return true;
            if (fonts.isOpen()) {
                if (event.isEscape()) {
                    fonts.setOpen(false);
                    return true;
                }
                if (fonts.keyPressed(event)) return true;
            }
            return signFocused && !BigSignWriter.isVanillaTyping() && context.fontTyper.keyPressed(event);
        });
    }

    @Override
    public boolean isEditingText() {
        return symbols != null && symbols.isControllingKeyboard();
    }

    @Override
    public int cursorHeight() {
        return symbolMode || BigSignWriter.isVanillaTyping() ? 1 : BigSignWriter.height();
    }

    private boolean transact(Supplier<Boolean> action) {
        SignDocument original = screen.document();
        working = original.copy();
        syncMessages(working);
        line = working.cursor().line();
        cursor = working.cursor().index();
        anchor = working.anchor().line() == line ? working.anchor().index() : cursor;
        color = screen.typingColor();
        changed = false;
        removedSelection = false;
        insertedGlyph = false;
        try {
            boolean result = action.get();
            boolean moved = line != original.cursor().line() || cursor != original.cursor().index()
                    || (original.anchor().line() == line && anchor != original.anchor().index());
            if (changed || moved) {
                if (changed && ((removedSelection && !insertedGlyph) || !fits(working, original))) {
                    screen.bigSignEditRejected();
                } else {
                    working.moveTo(line, anchor, false);
                    working.moveTo(line, cursor, true);
                    screen.finishBigSignEdit(working);
                }
            }
            return result;
        } finally {
            working = null;
            replacementStart = -1;
        }
    }

    private boolean fits(SignDocument document, SignDocument original) {
        for (int i = 0; i < SignText.LINES; i++) {
            if (!document.text(i).equals(original.text(i))
                    && (document.text(i).length() > 384 || font.width(document.component(i)) > maxWidth)) return false;
        }
        return true;
    }

    private void syncMessages(SignDocument document) {
        for (int i = 0; i < messages.length; i++) messages[i] = document.text(i);
    }

    @Override
    public boolean signedit$prepareBigInsert() {
        SignDocument document = requireWorking();
        if (!document.hasSelection()) return true;
        if (!document.insert("", TextStyle.EMPTY, AutoLineBreakMode.OFF, false, maxWidth, font::width)) {
            screen.bigSignEditRejected();
            return false;
        }
        line = document.cursor().line();
        cursor = document.cursor().index();
        anchor = cursor;
        syncMessages(document);
        changed = true;
        removedSelection = true;
        return true;
    }

    @Override
    public void signedit$replaceRange(int start, int end, Runnable action) {
        if (replacementStart != -1) throw new IllegalStateException("Nested BigSignWriter line replacement");
        replacementStart = start;
        replacementEnd = end;
        try {
            action.run();
        } finally {
            replacementStart = -1;
        }
    }

    @Override
    public void bigSignWriter$setMessage(String message) {
        if (replacementStart < 0) throw new IllegalStateException("Missing BigSignWriter replacement range");
        if (replacementStart == replacementEnd && message.length() > messages[line].length()) insertedGlyph = true;
        requireWorking().replaceLineRange(line, message, replacementStart, replacementEnd,
                TextStyle.EMPTY.withColor(color));
        messages[line] = message;
        changed = true;
    }

    private SignDocument requireWorking() {
        if (working == null) throw new IllegalStateException("BigSignWriter edit outside an input event");
        return working;
    }

    @Override public int getCursor() { return cursor; }
    @Override public int lineLength() { return messages[line].length(); }

    @Override
    public void setCursor(int index, boolean extend) {
        cursor = Math.clamp(index, 0, lineLength());
        if (!extend) anchor = cursor;
    }

    @Override public void setSelection(int index) { anchor = Math.clamp(index, 0, lineLength()); }
    @Override public int bigSignWriter$getLine() { return line; }

    @Override
    public void bigSignWriter$setLine(int value) {
        int next = Math.clamp(value, 0, messages.length - 1);
        if (next != line) {
            line = next;
            setCursor(lineLength(), false);
        }
    }

    @Override public void bigSignWriter$refocusLine() {}
    @Override public boolean bigSignWriter$charTyped(CharacterEvent event) { return charTyped(event, true); }
    @Override public boolean bigSignWriter$isCursorFrozen() { return isEditingText(); }
    @Override public void bigSignWriter$clampActiveLine() { bigSignWriter$setLine(context.getClampedLine()); }
}
