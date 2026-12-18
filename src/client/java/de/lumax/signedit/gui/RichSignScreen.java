package de.lumax.signedit.gui;

import de.lumax.signedit.config.SignEditConfig;
import de.lumax.signedit.config.SignEditConfigScreen;
import de.lumax.signedit.item.SignItemFactory;
import de.lumax.signedit.network.WorldSignNetworking;
import de.lumax.signedit.text.FormattingType;
import de.lumax.signedit.text.MinecraftColors;
import de.lumax.signedit.text.SignDocument;
import de.lumax.signedit.text.TextStyle;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class RichSignScreen extends Screen {
    private static final int HANGING_OFFSET_Y = 16;
    private final SignText[] original = new SignText[2];
    private final SignBlockEntity originalSign;
    private final SignText[] normalizedOriginal = new SignText[2];
    private final SignDocument[] documents = new SignDocument[2];
    private final WorldSignNetworking.@Nullable Session session;
    private final WoodType originalWood;
    private final boolean originalHanging;
    private final Map<FormattingType, Button> formattingButtons = new EnumMap<>(FormattingType.class);
    private WoodType wood;
    private boolean hanging;
    private int side;
    private TextStyle typingStyle = TextStyle.EMPTY;
    private boolean draggingText;
    private boolean samplingColor;
    private boolean textInput = true;
    private boolean active;
    private SignColorPicker picker;
    private HexColorField hex;
    private Button sampleButton;
    private Button sideButton;
    private Button typeButton;
    private Button woodLabel;
    private int signX;
    private int textY;
    private int layoutOffset;
    private int selectedColor = 0xff5555;
    private @Nullable Component errorMessage;
    private @Nullable BigSignSupport bigSignWriter;

    public RichSignScreen(SignBlockEntity sign, boolean front, WorldSignNetworking.@Nullable Session session) {
        super(Component.translatable("sign.edit"));
        this.originalSign = sign;
        this.session = session;
        this.side = front ? 0 : 1;
        this.wood = SignBlock.getWoodType(sign.getBlockState().getBlock());
        this.hanging = sign instanceof HangingSignBlockEntity;
        this.originalWood = wood;
        this.originalHanging = hanging;
        original[0] = sign.getText(SignTextSlot.FRONT);
        original[1] = sign.getText(SignTextSlot.BACK);
        documents[0] = new SignDocument(original[0]);
        documents[1] = new SignDocument(original[1]);
        normalizedOriginal[0] = documents[0].toSignText(original[0]);
        normalizedOriginal[1] = documents[1].toSignText(original[1]);
    }

    @Override
    protected void init() {
        active = true;
        boolean hasBigSignWriter = FabricLoader.getInstance().isModLoaded("bigsignwriter");
        layoutOffset = hasBigSignWriter ? Math.min(36, Math.max(0, height / 2 - 84)) : 0;
        signX = (width + 120) / 2;
        int pickerX = Math.max(6, signX - 185);
        int pickerY = Math.max(33, Math.min(height / 2 - 46 - layoutOffset, height - 140));
        updateTextY();

        addRenderableWidget(new SignEditSettingsButton(4, 4,
                () -> minecraft.gui.setScreen(new SignEditConfigScreen(this))));
        for (int i = 0; i < MinecraftColors.COLORS.length; i++) {
            MinecraftColors.ColorEntry entry = MinecraftColors.COLORS[i];
            SignColorButton button = new SignColorButton(pickerX + (i % 8) * 14,
                    pickerY - 33 + (i / 8) * 14, 12, 12, entry.rgb(), () -> {
                        setPickerColor(entry.rgb());
                        applyColor(entry.rgb());
                    });
            button.setTooltip(Tooltip.create(Component.literal(entry.name())));
            addRenderableWidget(button);
        }
        picker = addRenderableWidget(new SignColorPicker(pickerX, pickerY, selectedColor, () -> {
            selectedColor = picker.getColor();
            hex.setColor(selectedColor);
            applyColor(selectedColor);
        }));
        hex = addRenderableWidget(new HexColorField(pickerX, pickerY + 95, 50, 20,
                picker.getColor(), color -> {
                    selectedColor = color;
                    picker.setColor(color);
                    applyColor(color);
                }, () -> {}));
        addRenderableWidget(Button.builder(Component.translatable("signedit.color.reset"), button -> {
            document().color(null);
            typingStyle = typingStyle.withColor(null);
            setPickerColor(defaultTextColor());
        }).bounds(pickerX + 50, pickerY + 95, 30, 20).build());
        sampleButton = addRenderableWidget(Button.builder(sampleButtonLabel(), button -> {
            samplingColor = !samplingColor;
            button.setMessage(sampleButtonLabel());
            errorMessage = null;
        }).bounds(pickerX + 80, pickerY + 95, 30, 20)
                .tooltip(Tooltip.create(Component.translatable("signedit.color.sample.tooltip"))).build());

        FormattingType[] types = FormattingType.values();
        for (int i = 0; i < types.length; i++) {
            FormattingType type = types[i];
            Button button = addRenderableWidget(Button.builder(Component.empty(), ignored -> toggle(type))
                    .bounds(pickerX + i * 22, pickerY + 120, 20, 20).build());
            formattingButtons.put(type, button);
        }
        updateFormattingButtons();

        if (session == null) {
            addRenderableWidget(Button.builder(Component.literal("<"), button -> cycleWood(-1))
                    .bounds(signX - 55, 10, 20, 20).build());
            woodLabel = addRenderableWidget(Button.builder(Component.literal(wood.name()), button -> {})
                    .bounds(signX - 35, 10, 70, 20).build());
            woodLabel.active = false;
            addRenderableWidget(Button.builder(Component.literal(">"), button -> cycleWood(1))
                    .bounds(signX + 35, 10, 20, 20).build());
        }
        int buttonsY = Math.min(height / 2 + 52 - layoutOffset, height - 46);
        sideButton = addRenderableWidget(Button.builder(Component.empty(), button -> {
            side = 1 - side;
            updateLabels();
            updatePickerFromCursor();
            if (bigSignWriter != null) rebuildWidgets();
        }).bounds(signX - 55, buttonsY, 55, 20).build());
        if (session == null) {
            typeButton = addRenderableWidget(Button.builder(Component.empty(), button -> {
                hanging = !hanging;
                updateTextY();
                updateLabels();
                if (bigSignWriter != null) rebuildWidgets();
            }).bounds(signX, buttonsY, 55, 20).build());
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(signX - 55, buttonsY + 24, 55, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> minecraft.gui.setScreen(null))
                .bounds(signX, buttonsY + 24, 55, 20).build());
        updateLabels();
        if (hasBigSignWriter) {
            var signBlock = SignItemFactory.getSignBlock(wood, hanging);
            if (signBlock == null) throw new IllegalStateException("Unsupported sign type for BigSignWriter");
            SignBlockEntity preview = hanging
                    ? new HangingSignBlockEntity(originalSign.getBlockPos(), signBlock.defaultBlockState())
                    : new SignBlockEntity(originalSign.getBlockPos(), signBlock.defaultBlockState());
            int bigSignY = Math.max(pickerY + 140, buttonsY + 44) + 6;
            bigSignWriter = new BigSignWriterBridge(this, minecraft, font, preview, original[side], width, height, bigSignY);
        }
        textInput = true;
        minecraft.textInputManager().startTextInput(this);
    }

    @Override
    protected void setInitialFocus() {
    }

    @Override
    public void added() {
        active = true;
        textInput = true;
        minecraft.textInputManager().startTextInput(this);
    }

    @Override
    protected void repositionElements() {
        rebuildWidgets();
    }

    @Override
    public void removed() {
        active = false;
        if (hex != null) hex.setFocused(false);
        minecraft.textInputManager().stopTextInput(this);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (height / 2 - 75 - layoutOffset >= 32) {
            graphics.centeredText(font, title, signX, height / 2 - 75 - layoutOffset, 0xffffffff);
        }
        if (errorMessage != null) {
            graphics.centeredText(font, errorMessage, width / 2, height - 12, 0xffff5555);
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(signX, signCenterY());
        if (hanging) {
            graphics.pose().scale(4.5f, 4.5f);
            graphics.blit(GuiPipeline.TEXTURED, Identifier.withDefaultNamespace(
                    "textures/gui/hanging_signs/" + wood.name() + ".png"),
                    -8, -16, 0, 0, 16, 16, 16, 16);
        } else {
            graphics.pose().scale(3.9f, 3.9f);
            graphics.blit(GuiPipeline.TEXTURED, Identifier.withDefaultNamespace(
                    "textures/gui/signs/" + wood.name() + ".png"),
                    -12, -13, 0, 0, 24, 26, 24, 26);
        }
        graphics.pose().popMatrix();
        for (int line = 0; line < SignText.LINES; line++) {
            Component value = document().component(line);
            int x = signX - font.width(value) / 2;
            int y = textY + line * spacing();
            int start = document().selectionStart(line);
            int end = document().selectionEnd(line);
            if (start != end) {
                int left = x + font.width(document().component(line, 0, start));
                int right = x + font.width(document().component(line, 0, end));
                graphics.fill(left, y - 1, right, y + 9, 0xff5a8dff);
            }
            SignText signText = original[side];
            int color = (signText.hasGlowingText() ? AbstractSignRenderer.BRIGHT_TEXT_COLORS
                    : AbstractSignRenderer.DARK_TEXT_COLORS).pick(signText.getColor());
            graphics.text(font, value, x, y, color, false);
            if (textInput && document().cursor().line() == line) {
                int cursorX = x + font.width(document().component(line, 0, document().cursor().index()));
                int cursorLines = bigSignWriter == null ? 1 : bigSignWriter.cursorHeight();
                int cursorBottom = y + spacing() * (Math.min(cursorLines, SignText.LINES - line) - 1) + 9;
                graphics.fill(cursorX, y - 1, cursorX + 1, cursorBottom, 0xffffffff);
                minecraft.textInputManager().setTextInputArea(cursorX, y, cursorX + 1, y + 10);
            }
        }
        if (bigSignWriter != null) bigSignWriter.render(graphics);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (bigSignWriter != null && bigSignWriter.mouseClicked(event, doubleClick)) {
            if (active) {
                setFocused(null);
                textInput = !bigSignWriter.isEditingText();
                if (textInput) minecraft.textInputManager().startTextInput(this);
                else minecraft.textInputManager().stopTextInput(this);
            }
            return true;
        }
        if (event.isLeftMouse() && (samplingColor
                ? isOverSignImage(event.x(), event.y()) : isOverSign(event.x(), event.y()))) {
            setFocused(null);
            textInput = true;
            minecraft.textInputManager().startTextInput(this);
            if (samplingColor) {
                draggingText = false;
                SignDocument.Position position = positionAt(event.x(), event.y());
                if (position.index() == 0) {
                    errorMessage = Component.translatable("signedit.error.sample_empty");
                } else {
                    Integer color = document().styleBefore(position).color();
                    setPickerColor(color != null ? color : defaultTextColor());
                    applyColor(color);
                    samplingColor = false;
                    updateSampleButton();
                }
                return true;
            }
            moveCursor(event.x(), event.y(), event.hasShiftDown());
            draggingText = true;
            return true;
        }
        boolean handled = super.mouseClicked(event, doubleClick);
        if (!active) return handled;
        textInput = getFocused() != hex;
        if (getFocused() != hex && getFocused() != picker) setFocused(null);
        if (textInput) minecraft.textInputManager().startTextInput(this);
        return handled;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (bigSignWriter != null && bigSignWriter.mouseDragged(event, dx, dy)) return true;
        if (draggingText && event.isLeftMouse()) {
            moveCursor(event.x(), event.y(), true);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (bigSignWriter != null && bigSignWriter.mouseReleased(event)) return true;
        if (draggingText && event.isLeftMouse()) {
            draggingText = false;
            return true;
        }
        boolean handled = super.mouseReleased(event);
        if (getFocused() == picker) setFocused(null);
        return handled;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (bigSignWriter != null && bigSignWriter.charTyped(event, textInput)) {
            updateBigSignTextFocus();
            return true;
        }
        if (!textInput) return super.charTyped(event);
        if (event.isAllowedChatCharacter()) {
            insert(event.codepointAsString());
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (bigSignWriter != null && bigSignWriter.keyPressed(event, textInput)) {
            updateBigSignTextFocus();
            return true;
        }
        if (samplingColor && event.isEscape()) {
            samplingColor = false;
            errorMessage = null;
            updateSampleButton();
            return true;
        }
        if (event.isCycleFocus()) {
            boolean handled = super.keyPressed(event);
            if (active) {
                textInput = getFocused() == null;
                if (textInput) {
                    minecraft.textInputManager().startTextInput(this);
                } else if (getFocused() != hex) {
                    minecraft.textInputManager().stopTextInput(this);
                }
            }
            return handled;
        }
        if (!textInput) return super.keyPressed(event);
        SignDocument doc = document();
        if (event.isSelectAll()) {
            doc.selectAll();
            updatePickerFromCursor();
            return true;
        }
        if (event.isCopy() || event.isCut()) {
            if (doc.hasSelection()) {
                minecraft.keyboardHandler.setClipboard(doc.selectedText());
                if (event.isCut()) delete(false);
            }
            return true;
        }
        if (event.isPaste()) {
            String value = minecraft.keyboardHandler.getClipboard().replace("\r\n", "\n").replace('\r', '\n');
            StringBuilder filtered = new StringBuilder();
            String[] lines = value.split("\n", -1);
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) filtered.append('\n');
                filtered.append(StringUtil.filterText(lines[i]));
            }
            insert(filtered.toString());
            return true;
        }
        if (event.input() == 42 || event.input() == 76) {
            delete(event.input() == 42);
            return true;
        }
        if (event.isLeft() || event.isRight()) {
            moveHorizontal(event.isLeft() ? -1 : 1, event.hasShiftDown());
            return true;
        }
        if (event.isUp() || event.isDown() || event.isConfirmation()) {
            int direction = event.isUp() ? -1 : 1;
            int next = Math.clamp(doc.cursor().line() + direction, 0, SignText.LINES - 1);
            moveTo(next, doc.cursor().index(), event.hasShiftDown());
            return true;
        }
        if (event.input() == 74 || event.input() == 77) {
            int line = doc.cursor().line();
            moveTo(line, event.input() == 74 ? 0 : doc.text(line).length(), event.hasShiftDown());
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        if (!save()) return;
        minecraft.gui.setScreen(null);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public boolean isInputCaptured() {
        return true;
    }

    private boolean save() {
        SignText front = documents[0].toSignText(original[0]);
        SignText back = documents[1].toSignText(original[1]);
        boolean frontChanged = !sameText(front, normalizedOriginal[0]);
        boolean backChanged = !sameText(back, normalizedOriginal[1]);
        if (session != null) {
            int sides = (frontChanged ? 1 : 0) | (backChanged ? 2 : 0);
            if (sides == 0 || WorldSignNetworking.save(session, sides, front, back)) return true;
            errorMessage = Component.translatable("signedit.error.send");
            return false;
        }
        if (!frontChanged && !backChanged && wood == originalWood && hanging == originalHanging) return true;
        if (minecraft.player == null || minecraft.getConnection() == null
                || !minecraft.player.getAbilities().instabuild) {
            errorMessage = Component.translatable("signedit.error.creative");
            return false;
        }
        int slot = -1;
        for (int i = 0; i < 36; i++) {
            if (minecraft.player.getInventory().getItem(i).isEmpty()) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            errorMessage = Component.translatable("signedit.error.inventory");
            return false;
        }
        if (SignItemFactory.getSignBlock(wood, hanging) == null) {
            errorMessage = Component.translatable("signedit.error.sign_type");
            return false;
        }
        var item = SignItemFactory.create(wood, hanging, front, back);
        minecraft.player.getInventory().setItem(slot, item);
        minecraft.getConnection().send(new ServerboundSetCreativeModeSlotPacket(slot < 9 ? slot + 36 : slot, item));
        return true;
    }

    private static boolean sameText(SignText left, SignText right) {
        return SignText.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, left).getOrThrow()
                .equals(SignText.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, right).getOrThrow());
    }

    private void insert(String value) {
        if (document().insert(value, typingStyle, SignEditConfig.getAutoLineBreakMode(),
                SignEditConfig.isWrapToFirstLineEnabled(), hanging ? 60 : 90, font::width)) {
            updatePickerFromCursor();
        }
    }

    private void delete(boolean backwards) {
        if (document().delete(backwards, SignEditConfig.getAutoLineBreakMode(),
                SignEditConfig.isWrapToFirstLineEnabled(), hanging ? 60 : 90, font::width)) {
            updatePickerFromCursor();
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        return (bigSignWriter != null && bigSignWriter.mouseScrolled(x, y, dx, dy))
                || super.mouseScrolled(x, y, dx, dy);
    }

    SignDocument document() {
        return documents[side];
    }

    @Nullable Integer typingColor() {
        return typingStyle.color();
    }

    void finishBigSignEdit(SignDocument document) {
        documents[side] = document;
        updatePickerFromCursor();
    }

    void bigSignEditRejected() {
        errorMessage = Component.translatable("signedit.error.big_sign_fit");
    }

    void reloadBigSignWidgets() {
        rebuildWidgets();
    }

    private void updateBigSignTextFocus() {
        if (bigSignWriter != null && !bigSignWriter.isEditingText() && getFocused() != hex && !textInput) {
            textInput = true;
            minecraft.textInputManager().startTextInput(this);
        }
    }

    private int spacing() {
        return hanging ? 9 : 10;
    }

    private void updateTextY() {
        textY = signCenterY() - (hanging ? 40 : 46);
    }

    private int signCenterY() {
        return height / 2 - layoutOffset + (hanging ? HANGING_OFFSET_Y : 0);
    }

    private boolean isOverSign(double x, double y) {
        return x >= signX - 50 && x <= signX + 50
                && y >= textY - 4 && y < textY + spacing() * SignText.LINES + 4;
    }

    private boolean isOverSignImage(double x, double y) {
        int top = signCenterY() - (hanging ? 72 : 51);
        int bottom = signCenterY() + (hanging ? 0 : 51);
        return x >= signX - 50 && x <= signX + 50 && y >= top && y <= bottom;
    }

    private SignDocument.Position positionAt(double mouseX, double mouseY) {
        int line = Math.clamp((int) Math.floor((mouseY - textY) / spacing()), 0, SignText.LINES - 1);
        String text = document().text(line);
        int left = signX - font.width(document().component(line)) / 2;
        int best = 0;
        double distance = Math.abs(mouseX - left);
        for (int index = 0; index < text.length();) {
            index = text.offsetByCodePoints(index, 1);
            double next = Math.abs(mouseX - (left + font.width(document().component(line, 0, index))));
            if (next < distance) {
                distance = next;
                best = index;
            }
        }
        return new SignDocument.Position(line, best);
    }

    private void moveCursor(double mouseX, double mouseY, boolean extend) {
        SignDocument.Position position = positionAt(mouseX, mouseY);
        moveTo(position.line(), position.index(), extend);
    }

    private void moveTo(int line, int index, boolean extend) {
        SignDocument doc = document();
        SignDocument.Position previous = doc.cursor();
        doc.moveTo(line, index, extend);
        if (!previous.equals(doc.cursor())) updatePickerFromCursor();
    }

    private void moveHorizontal(int direction, boolean extend) {
        SignDocument doc = document();
        if (!extend && doc.hasSelection()) {
            SignDocument.Position cursor = doc.cursor();
            SignDocument.Position anchor = doc.anchor();
            boolean cursorFirst = cursor.compareTo(anchor) <= 0;
            SignDocument.Position target = (direction < 0) == cursorFirst ? cursor : anchor;
            moveTo(target.line(), target.index(), false);
            return;
        }
        int line = doc.cursor().line();
        int index = doc.cursor().index();
        if (direction < 0 && index == 0 && line > 0) {
            line--;
            index = doc.text(line).length();
        } else if (direction > 0 && index == doc.text(line).length() && line < SignText.LINES - 1) {
            line++;
            index = 0;
        } else if ((direction < 0 && index > 0) || (direction > 0 && index < doc.text(line).length())) {
            index = doc.text(line).offsetByCodePoints(index, direction);
        }
        moveTo(line, index, extend);
    }

    private void toggle(FormattingType type) {
        boolean enabled = switch (type) {
            case BOLD -> typingStyle.bold();
            case ITALIC -> typingStyle.italic();
            case UNDERLINED -> typingStyle.underlined();
            case STRIKETHROUGH -> typingStyle.strikethrough();
            case OBFUSCATED -> typingStyle.obfuscated();
        };
        typingStyle = typingStyle.withFormatting(type, !enabled);
        document().format(type, !enabled);
        updateFormattingButtons();
    }

    private void updateFormattingButtons() {
        for (var entry : formattingButtons.entrySet()) {
            FormattingType type = entry.getKey();
            boolean active = switch (type) {
                case BOLD -> typingStyle.bold();
                case ITALIC -> typingStyle.italic();
                case UNDERLINED -> typingStyle.underlined();
                case STRIKETHROUGH -> typingStyle.strikethrough();
                case OBFUSCATED -> typingStyle.obfuscated();
            };
            String label = switch (type) {
                case BOLD -> "B";
                case ITALIC -> "I";
                case UNDERLINED -> "U";
                case STRIKETHROUGH -> "S";
                case OBFUSCATED -> "O";
            };
            var message = Component.empty();
            if (active) message.append(Component.literal("["));
            message.append(Component.literal(label).withStyle(
                    TextStyle.EMPTY.withFormatting(type, true).toMinecraftStyle()));
            if (active) message.append(Component.literal("]"));
            entry.getValue().setMessage(message);
        }
    }

    private void setPickerColor(int color) {
        errorMessage = null;
        selectedColor = color;
        picker.setColor(color);
        hex.setColor(color);
    }

    private void applyColor(@Nullable Integer color) {
        errorMessage = null;
        document().color(color);
        typingStyle = typingStyle.withColor(color);
    }

    private void updatePickerFromCursor() {
        if (document().cursor().index() == 0) return;
        Integer color = document().styleAtCursor().color();
        typingStyle = typingStyle.withColor(color);
        setPickerColor(color != null ? color : defaultTextColor());
    }

    private int defaultTextColor() {
        SignText signText = original[side];
        return (signText.hasGlowingText() ? AbstractSignRenderer.BRIGHT_TEXT_COLORS
                : AbstractSignRenderer.DARK_TEXT_COLORS).pick(signText.getColor()) & 0xffffff;
    }

    private Component sampleButtonLabel() {
        return Component.translatable(samplingColor ? "signedit.color.sample.active" : "signedit.color.sample");
    }

    private void updateSampleButton() {
        sampleButton.setMessage(sampleButtonLabel());
    }

    private void cycleWood(int direction) {
        List<WoodType> types = SignItemFactory.availableWoodTypes(hanging);
        wood = types.get(Math.floorMod(types.indexOf(wood) + direction, types.size()));
        woodLabel.setMessage(Component.literal(wood.name()));
        if (bigSignWriter != null) rebuildWidgets();
    }

    private void updateLabels() {
        sideButton.setMessage(Component.translatable(side == 0 ? "signedit.side.front" : "signedit.side.back"));
        if (typeButton != null) typeButton.setMessage(Component.translatable(
                hanging ? "signedit.type.hanging" : "signedit.type.regular"));
        updateFormattingButtons();
    }
}
