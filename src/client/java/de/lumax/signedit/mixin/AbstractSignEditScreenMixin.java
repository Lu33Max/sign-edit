package de.lumax.signedit.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import de.lumax.signedit.SignEditClient;
import de.lumax.signedit.access.SignEditHexFieldAccess;
import de.lumax.signedit.access.SignEditScreenAccess;
import de.lumax.signedit.access.TextFieldHelperAccess;
import de.lumax.signedit.config.SignEditConfig;
import de.lumax.signedit.config.SignEditConfigScreen;
import de.lumax.signedit.gui.HexColorField;
import de.lumax.signedit.gui.SignColorPicker;
import de.lumax.signedit.gui.SignEditLayout;
import de.lumax.signedit.gui.SignEditSettingsButton;
import de.lumax.signedit.gui.SignFormattingToolbar;
import de.lumax.signedit.item.SignItemFactory;
import de.lumax.signedit.network.WorldSignNetworking;
import de.lumax.signedit.text.FormattingType;
import de.lumax.signedit.text.SignTextModel;
import de.lumax.signedit.text.TextStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(AbstractSignEditScreen.class)
public abstract class AbstractSignEditScreenMixin
        implements SignEditScreenAccess, SignEditHexFieldAccess {

    @Shadow
    @Final
    protected SignBlockEntity sign;

    @Shadow
    protected WoodType woodType;

    @Shadow
    @Final
    private SignText.Mutable text;

    @Shadow
    @Final
    private SignTextSlot slot;

    @Shadow
    @Final
    private String[] messages;

    @Unique
    private final SignTextModel signedit$model = new SignTextModel();
    @Unique
    private boolean signedit$customScreen;
    @Unique
    private boolean signedit$transitioningScreen;
    @Unique
    private WorldSignNetworking.Session signedit$worldSession;
    @Unique
    private WoodType signedit$selectedWoodType;
    @Unique
    private WoodType signedit$initialWoodType;
    @Unique
    private boolean signedit$initialHangingSign;
    @Unique
    private TextStyle signedit$activeStyle = TextStyle.EMPTY;
    @Unique
    private SignColorPicker signedit$colorPicker;
    @Unique
    private HexColorField signedit$hexField;
    @Unique
    private SignFormattingToolbar signedit$toolbar;
    @Unique
    private SignText signedit$initialFrontText;
    @Unique
    private SignText signedit$initialBackText;
    @Unique
    private SignText signedit$formInitialFrontText;
    @Unique
    private SignText signedit$formInitialBackText;
    @Unique
    private SignText signedit$wideFrontText;
    @Unique
    private SignText signedit$wideBackText;
    @Unique
    private SignText signedit$textBeforeInit;
    @Unique
    private EditBox signedit$activeField;
    @Unique
    private int signedit$selectionAnchorLine;
    @Unique
    private int signedit$selectionAnchor;
    @Unique
    private boolean signedit$hasSelectionAnchor;
    @Unique
    private int signedit$selectionEndLine;
    @Unique
    private int signedit$selectionEndIndex;
    @Unique
    private final int[] signedit$savedCursors = new int[SignText.LINES];
    @Unique
    private final int[] signedit$savedHighlights = new int[SignText.LINES];
    @Unique
    private boolean signedit$hasSavedSelection;
    @Unique
    private boolean signedit$lineDragActive;
    @Unique
    private boolean signedit$colorPickerInteraction;
    @Unique
    private boolean signedit$stylePinned;
    @Unique
    private EditBox signedit$pinnedField;
    @Unique
    private int signedit$pinnedCursor;

    @Override
    public boolean signedit$isCustomScreen() {
        return signedit$customScreen;
    }

    @Override
    public void signedit$setCustomScreen(boolean customScreen) {
        signedit$customScreen = customScreen;
    }

    @Override
    public void signedit$setWorldSession(WorldSignNetworking.Session session) {
        signedit$worldSession = session;
    }

    @Override
    public boolean signedit$isWorldSession() {
        return signedit$worldSession != null;
    }

    @Override
    public WoodType signedit$getWoodType() {
        return signedit$selectedWoodType;
    }

    @Override
    public void signedit$cycleWoodType(int direction) {
        List<WoodType> types = SignItemFactory.availableWoodTypes(signedit$isHangingSign());
        int current = Math.max(0, types.indexOf(signedit$selectedWoodType));
        signedit$selectedWoodType = types.get(Math.floorMod(current + direction, types.size()));
    }

    @Override
    public boolean signedit$isFrontText() {
        return slot == SignTextSlot.FRONT;
    }

    @Override
    public boolean signedit$isHangingSign() {
        return sign instanceof HangingSignBlockEntity;
    }

    @Override
    public void signedit$toggleTextSide() {
        signedit$saveCurrentText();
        Block targetBlock = SignItemFactory.getSignBlock(signedit$selectedWoodType, signedit$isHangingSign());
        if (targetBlock == null) {
            return;
        }

        BlockState targetState = targetBlock.defaultBlockState();
        SignBlockEntity targetSign = signedit$isHangingSign()
                ? new HangingSignBlockEntity(sign.getBlockPos(), targetState)
                : new SignBlockEntity(sign.getBlockPos(), targetState);
        targetSign.setLevel(sign.getLevel());
        targetSign.setText(sign.getText(SignTextSlot.FRONT), SignTextSlot.FRONT);
        targetSign.setText(sign.getText(SignTextSlot.BACK), SignTextSlot.BACK);
        signedit$transitioningScreen = true;
        SignEditClient.openEditor(
                ((ScreenInvoker) this).signedit$getMinecraft(),
                targetSign,
                !signedit$isFrontText(),
                signedit$initialFrontText,
                signedit$initialBackText,
                signedit$initialWoodType,
                signedit$initialHangingSign,
                signedit$wideFrontText,
                signedit$wideBackText,
                signedit$worldSession
        );
    }

    @Override
    public void signedit$toggleSignType() {
        signedit$saveCurrentText();
        boolean targetHanging = !signedit$isHangingSign();
        SignText currentFront = sign.getText(SignTextSlot.FRONT);
        SignText currentBack = sign.getText(SignTextSlot.BACK);
        Block targetBlock = SignItemFactory.getSignBlock(signedit$selectedWoodType, targetHanging);
        if (targetBlock == null) {
            return;
        }

        BlockState targetState = targetBlock.defaultBlockState();
        SignBlockEntity targetSign = targetHanging
                ? new HangingSignBlockEntity(sign.getBlockPos(), targetState)
                : new SignBlockEntity(sign.getBlockPos(), targetState);
        targetSign.setLevel(sign.getLevel());
        targetSign.setText(currentFront, SignTextSlot.FRONT);
        targetSign.setText(currentBack, SignTextSlot.BACK);
        signedit$transitioningScreen = true;
        SignEditClient.openEditor(
                ((ScreenInvoker) this).signedit$getMinecraft(),
                targetSign,
                signedit$isFrontText(),
                signedit$initialFrontText,
                signedit$initialBackText,
                signedit$initialWoodType,
                signedit$initialHangingSign,
                targetHanging ? currentFront : signedit$wideFrontText,
                targetHanging ? currentBack : signedit$wideBackText,
                signedit$worldSession
        );
    }

    @Override
    public void signedit$setSessionState(
            SignText initialFrontText,
            SignText initialBackText,
            WoodType initialWoodType,
            boolean initialHangingSign,
            SignText wideFrontText,
            SignText wideBackText
    ) {
        signedit$initialFrontText = initialFrontText;
        signedit$initialBackText = initialBackText;
        signedit$initialWoodType = initialWoodType;
        signedit$initialHangingSign = initialHangingSign;
        signedit$wideFrontText = wideFrontText;
        signedit$wideBackText = wideBackText;
    }

    @Override
    public TextStyle signedit$getActiveStyle() {
        return signedit$activeStyle;
    }

    @Override
    public Component signedit$getFormattedLine(int line) {
        return signedit$model.buildComponent(line);
    }

    @Override
    public Component signedit$getFormattedLine(int line, int start, int end) {
        return signedit$model.buildComponent(line, start, end);
    }

    @Override
    public int signedit$getDisplayCursor(int line) {
        List<EditBox> fields = signedit$getLineFields();
        if (line < 0 || line >= fields.size()) {
            return 0;
        }
        return signedit$hasSavedSelection
                ? signedit$savedCursors[line]
                : fields.get(line).getCursorPosition();
    }

    @Override
    public int signedit$getDisplaySelection(int line) {
        List<EditBox> fields = signedit$getLineFields();
        if (line < 0 || line >= fields.size()) {
            return 0;
        }
        return signedit$hasSavedSelection
                ? signedit$savedHighlights[line]
                : ((TextFieldHelperAccess) fields.get(line)).signedit$getSelectionPos();
    }

    @Override
    public boolean signedit$shouldDisplayCursor(int line) {
        List<EditBox> fields = signedit$getLineFields();
        return line >= 0 && line < fields.size()
                && (signedit$hasSavedSelection
                ? fields.get(line) == signedit$activeField
                : fields.get(line).isFocused());
    }

    @Override
    public void signedit$toggleFormatting(FormattingType type) {
        EditBox field = signedit$getCurrentField();
        if (field == null) {
            return;
        }

        int line = signedit$getCurrentLine();
        int cursor = signedit$getActionCursor(field);
        int selection = signedit$getActionSelection(field);
        int start = Math.min(cursor, selection);
        int end = Math.max(cursor, selection);
        boolean enabled = switch (type) {
            case BOLD -> signedit$activeStyle.bold();
            case ITALIC -> signedit$activeStyle.italic();
            case UNDERLINED -> signedit$activeStyle.underlined();
            case STRIKETHROUGH -> signedit$activeStyle.strikethrough();
            case OBFUSCATED -> signedit$activeStyle.obfuscated();
        };
        boolean newValue = !enabled;
        if (signedit$hasMultiLineSelection()) {
            signedit$stylePinned = false;
            int endLine = signedit$getSelectionEndLine();
            int endIndex = signedit$getSelectionEndIndex();
            signedit$model.setFormatting(
                    signedit$selectionAnchorLine,
                    signedit$selectionAnchor,
                    endLine,
                    endIndex,
                    type,
                    newValue
            );
            signedit$writeAllLines();
        } else if (start != end) {
            signedit$stylePinned = false;
            signedit$model.setFormatting(line, start, end, type, newValue);
            signedit$writeLine(line);
        }
        signedit$activeStyle = signedit$activeStyle.withFormatting(type, newValue);
        if (start == end && !signedit$hasMultiLineSelection()) {
            signedit$stylePinned = true;
            signedit$pinnedField = field;
            signedit$pinnedCursor = cursor;
        }
        signedit$updateToolbar();
    }

    @Override
    public void signedit$selectColor(int color) {
        EditBox field = signedit$getCurrentField();
        if (field == null) {
            return;
        }

        int line = signedit$getCurrentLine();
        int cursor = signedit$getActionCursor(field);
        int selection = signedit$getActionSelection(field);
        int start = Math.min(cursor, selection);
        int end = Math.max(cursor, selection);
        if (signedit$hasMultiLineSelection()) {
            signedit$stylePinned = false;
            signedit$model.setColor(
                    signedit$selectionAnchorLine,
                    signedit$selectionAnchor,
                    signedit$getSelectionEndLine(),
                    signedit$getSelectionEndIndex(),
                    color
            );
            signedit$writeAllLines();
        } else if (start != end) {
            signedit$stylePinned = false;
            signedit$model.setColor(line, start, end, color);
            signedit$writeLine(line);
        }
        signedit$activeStyle = signedit$activeStyle.withColor(color);
        if (signedit$colorPicker != null) {
            signedit$colorPicker.setColor(color);
        }
        if (signedit$hexField != null && !signedit$hexField.isFocused()) {
            signedit$hexField.setColor(color);
        }
    }

    @Unique
    private void signedit$resetColor() {
        EditBox field = signedit$getCurrentField();
        if (field == null) {
            return;
        }
        int line = signedit$getCurrentLine();
        int cursor = signedit$getActionCursor(field);
        int selection = signedit$getActionSelection(field);
        int start = Math.min(cursor, selection);
        int end = Math.max(cursor, selection);
        if (signedit$hasMultiLineSelection()) {
            signedit$stylePinned = false;
            signedit$model.setColor(
                    signedit$selectionAnchorLine,
                    signedit$selectionAnchor,
                    signedit$getSelectionEndLine(),
                    signedit$getSelectionEndIndex(),
                    null
            );
            signedit$writeAllLines();
        } else if (start != end) {
            signedit$stylePinned = false;
            signedit$model.setColor(line, start, end, null);
            signedit$writeLine(line);
        }
        signedit$activeStyle = signedit$activeStyle.withColor(null);
    }

    @Override
    public void signedit$clearToolbarFocusAfterClick() {
    }

    @Override
    public boolean signedit$mouseClicked(double mouseX, double mouseY, int button) {
        boolean insideLine = signedit$isInsideLineField(mouseX, mouseY);
        signedit$colorPickerInteraction =
                signedit$isInsideColorPicker(mouseX, mouseY);
        if (!insideLine && !signedit$hasSavedSelection) {
            signedit$saveLineSelections();
        }
        signedit$lineDragActive = button == InputConstants.MOUSE_BUTTON_LEFT && insideLine;
        if (insideLine) {
            signedit$colorPickerInteraction = false;
        }
        return false;
    }

    @Override
    public boolean signedit$mouseDragged(double mouseX, double mouseY, int button) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT
                || !signedit$lineDragActive
                || !signedit$hasSelectionAnchor
                || signedit$activeField == null) {
            return false;
        }

        List<EditBox> fields = signedit$getLineFields();
        int endLine = signedit$lineAt(mouseY, fields);
        if (endLine < 0) {
            return false;
        }
        int endIndex = signedit$indexAt(fields.get(endLine), mouseX);
        signedit$setSelection(
                signedit$selectionAnchorLine,
                signedit$selectionAnchor,
                endLine,
                endIndex,
                fields
        );
        return true;
    }

    @Override
    public void signedit$mouseReleased(int button) {
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            signedit$lineDragActive = false;
        }
    }

    @Override
    public void signedit$finishMouseRelease() {
        if (signedit$colorPickerInteraction) {
            signedit$colorPickerInteraction = false;
            signedit$restoreActiveField();
            signedit$restoreLineSelections();
        }
    }

    @Override
    public void signedit$handleScreenMouseClick(double mouseX, double mouseY, int button) {
        if (signedit$hexField != null
                && (mouseX < signedit$hexField.getX()
                || mouseX >= signedit$hexField.getX() + signedit$hexField.getWidth()
                || mouseY < signedit$hexField.getY()
                || mouseY >= signedit$hexField.getY() + signedit$hexField.getHeight())) {
            signedit$hexField.setFocused(false);
        }
    }

    @Override
    public void signedit$finishScreenMouseClick() {
        EditBox focused = signedit$getFocusedLineField();
        if (focused != null) {
            signedit$clearOtherLineSelections(focused);
            signedit$activeField = focused;
            signedit$selectionAnchorLine = signedit$getCurrentLine();
            signedit$selectionAnchor = focused.getCursorPosition();
            signedit$selectionEndLine = signedit$selectionAnchorLine;
            signedit$selectionEndIndex = signedit$selectionAnchor;
            signedit$hasSelectionAnchor = true;
            signedit$hasSavedSelection = false;
            signedit$stylePinned = false;
        } else {
            GuiEventListener focusedWidget = ((ContainerEventHandler) (Object) this).getFocused();
            if (focusedWidget == signedit$colorPicker || focusedWidget == signedit$hexField) {
                signedit$hasSavedSelection = true;
            } else {
                signedit$restoreActiveField();
                signedit$restoreLineSelections();
            }
        }
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void signedit$captureText(CallbackInfo ci) {
        if (signedit$customScreen) {
            signedit$textBeforeInit = sign.getText(slot);
        }
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void signedit$init(CallbackInfo ci) {
        AbstractSignEditScreen screen = (AbstractSignEditScreen) (Object) this;
        ((ScreenInvoker) this).signedit$addRenderableWidget(new SignEditSettingsButton(
                4,
                4,
                () -> ((ScreenInvoker) this).signedit$getMinecraft().gui.setScreen(
                        new SignEditConfigScreen(screen)
                )
        ));

        if (!signedit$customScreen) {
            return;
        }

        signedit$model.loadFromSignText(signedit$textBeforeInit, false);
        signedit$initialFrontText = signedit$normalizeText(sign.getText(SignTextSlot.FRONT));
        signedit$initialBackText = signedit$normalizeText(sign.getText(SignTextSlot.BACK));
        signedit$formInitialFrontText = signedit$initialFrontText;
        signedit$formInitialBackText = signedit$initialBackText;
        signedit$wideFrontText = signedit$initialFrontText;
        signedit$wideBackText = signedit$initialBackText;
        signedit$selectedWoodType = woodType;
        signedit$initialWoodType = woodType;
        signedit$initialHangingSign = signedit$isHangingSign();
        signedit$writeAllLines();

        SignEditLayout layout = SignEditLayout.addTo(screen, this, this::signedit$resetColor);
        signedit$colorPicker = layout.getColorPicker();
        signedit$hexField = layout.getHexField();
        signedit$toolbar = layout.getToolbar();
        if (signedit$activeField == null) {
            List<EditBox> fields = signedit$getLineFields();
            if (!fields.isEmpty()) {
                signedit$activeField = fields.get(0);
            }
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void signedit$tick(CallbackInfo ci) {
        if (!signedit$customScreen) {
            return;
        }

        List<EditBox> fields = signedit$getLineFields();
        for (int line = 0; line < fields.size() && line < SignText.LINES; line++) {
            String value = fields.get(line).getValue();
            if (!value.equals(signedit$model.getLine(line).getText())) {
                TextFieldHelperAccess access = (TextFieldHelperAccess) fields.get(line);
                if (access.signedit$hasPendingEdit()) {
                    signedit$model.setLineText(
                            line,
                            value,
                            access.signedit$getEditStart(),
                            access.signedit$getEditEnd(),
                            signedit$activeStyle
                    );
                    access.signedit$clearPendingEdit();
                } else {
                    signedit$model.setLineText(line, value);
                }
                signedit$writeLine(line);
                if (signedit$stylePinned && fields.get(line) == signedit$pinnedField) {
                    signedit$pinnedCursor = fields.get(line).getCursorPosition();
                }
            }
        }
        signedit$updateFormattingFromCursor();
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void signedit$keyPressed(
            net.minecraft.client.input.KeyEvent event,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir
    ) {
        if (signedit$hexField != null && signedit$hexField.isFocused()
                && signedit$hexField.keyPressed(event)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "removed", at = @At("HEAD"), cancellable = true)
    private void signedit$removed(CallbackInfo ci) {
        if (!signedit$customScreen) {
            return;
        }
        signedit$saveCurrentText();
        Minecraft minecraft = ((ScreenInvoker) this).signedit$getMinecraft();
        if (signedit$worldSession != null) {
            ci.cancel();
            minecraft.textInputManager().stopTextInput();
            if (signedit$transitioningScreen || minecraft.player == null
                    || minecraft.getConnection() == null) {
                return;
            }
            SignText edited = signedit$model.buildSignText(text.asImmutable());
            SignText front = signedit$isFrontText()
                    ? edited : sign.getText(SignTextSlot.FRONT);
            SignText back = signedit$isFrontText()
                    ? sign.getText(SignTextSlot.BACK) : edited;
            int sides = (signedit$textEquals(signedit$normalizeText(signedit$worldSession.front()), front)
                    ? 0 : 1)
                    | (signedit$textEquals(signedit$normalizeText(signedit$worldSession.back()), back)
                    ? 0 : 2);
            if (sides != 0) {
                WorldSignNetworking.save(signedit$worldSession, sides, front, back);
            }
            return;
        }
        if (signedit$transitioningScreen || minecraft.player == null
                || minecraft.getConnection() == null) {
            return;
        }

        SignText edited = signedit$model.buildSignText(text.asImmutable());
        SignText front = signedit$isFrontText() ? edited : sign.getText(SignTextSlot.FRONT);
        SignText back = signedit$isFrontText() ? sign.getText(SignTextSlot.BACK) : edited;
        if (signedit$isEmpty(front, back)
                || (signedit$textEquals(signedit$initialFrontText, front)
                && signedit$textEquals(signedit$initialBackText, back)
                && signedit$initialWoodType == signedit$selectedWoodType
                && signedit$initialHangingSign == signedit$isHangingSign())) {
            return;
        }

        SignText other = sign.getText(signedit$isFrontText() ? SignTextSlot.BACK : SignTextSlot.FRONT);
        SignText frontText = signedit$isFrontText() ? edited : other;
        SignText backText = signedit$isFrontText() ? other : edited;
        var item = SignItemFactory.create(
                signedit$selectedWoodType,
                signedit$isHangingSign(),
                frontText,
                backText
        );
        int inventorySlot = signedit$getInventorySlot(minecraft);
        minecraft.player.getInventory().setItem(inventorySlot, item);
        int menuSlot = inventorySlot < 9 ? inventorySlot + 36 : inventorySlot;
        minecraft.execute(() -> {
            if (minecraft.getConnection() != null) {
                minecraft.getConnection().send(
                        new ServerboundSetCreativeModeSlotPacket(menuSlot, item)
                );
            }
        });
        minecraft.textInputManager().stopTextInput();
    }

    @Unique
    private List<EditBox> signedit$getLineFields() {
        List<EditBox> fields = new ArrayList<>();
        for (var child : ((Screen) (Object) this).children()) {
            if (child instanceof EditBox editBox) {
                fields.add(editBox);
            }
        }
        return fields.size() > SignText.LINES
                ? fields.subList(0, SignText.LINES)
                : fields;
    }

    @Unique
    private EditBox signedit$getCurrentField() {
        EditBox focused = signedit$getFocusedLineField();
        return focused != null ? focused : signedit$activeField;
    }

    @Unique
    private int signedit$getCurrentLine() {
        List<EditBox> fields = signedit$getLineFields();
        for (int line = 0; line < fields.size(); line++) {
            if (fields.get(line).isFocused()) {
                return line;
            }
        }
        if (signedit$activeField != null) {
            int activeLine = fields.indexOf(signedit$activeField);
            if (activeLine >= 0) {
                return activeLine;
            }
        }
        return 0;
    }

    @Unique
    private EditBox signedit$getFocusedLineField() {
        for (EditBox field : signedit$getLineFields()) {
            if (field.isFocused()) {
                return field;
            }
        }
        return null;
    }

    @Unique
    private void signedit$restoreActiveField() {
        if (signedit$activeField != null && !signedit$activeField.isFocused()) {
            ((Screen) (Object) this).setFocused(signedit$activeField);
        }
    }

    @Unique
    private void signedit$saveLineSelections() {
            List<EditBox> fields = signedit$getLineFields();
            for (int line = 0; line < fields.size() && line < SignText.LINES; line++) {
                EditBox field = fields.get(line);
                signedit$savedCursors[line] = field.getCursorPosition();
                signedit$savedHighlights[line] =
                        ((TextFieldHelperAccess) field).signedit$getSelectionPos();
            }
            signedit$hasSavedSelection = true;
    }

    @Unique
    private void signedit$restoreLineSelections() {
            if (!signedit$hasSavedSelection) {
                return;
            }
            List<EditBox> fields = signedit$getLineFields();
            for (int line = 0; line < fields.size() && line < SignText.LINES; line++) {
                EditBox field = fields.get(line);
                field.setCursorPosition(signedit$savedCursors[line]);
                field.setHighlightPos(signedit$savedHighlights[line]);
            }
            signedit$hasSavedSelection = false;
    }

    @Unique
    private int signedit$getActionCursor(EditBox field) {
            int line = signedit$getCurrentLine();
            return signedit$hasSavedSelection
                    ? signedit$savedCursors[line]
                    : field.getCursorPosition();
    }

    @Unique
    private int signedit$getActionSelection(EditBox field) {
            int line = signedit$getCurrentLine();
            return signedit$hasSavedSelection
                    ? signedit$savedHighlights[line]
                    : ((TextFieldHelperAccess) field).signedit$getSelectionPos();
    }

    @Unique
    private boolean signedit$hasMultiLineSelection() {
        return signedit$hasSelectionAnchor
                && signedit$selectionAnchorLine != signedit$selectionEndLine;
    }

    @Unique
    private int signedit$getSelectionEndLine() {
        return signedit$selectionEndLine;
    }

    @Unique
    private int signedit$getSelectionEndIndex() {
        return signedit$selectionEndIndex;
    }

    @Unique
    private int signedit$lineAt(double mouseY, List<EditBox> fields) {
        for (int line = 0; line < fields.size(); line++) {
            EditBox field = fields.get(line);
            if (mouseY >= field.getY() - 4
                    && mouseY <= field.getY() + field.getHeight() + 4) {
                return line;
            }
        }
        if (!fields.isEmpty()) {
            return mouseY < fields.get(0).getY() ? 0 : fields.size() - 1;
        }
        return -1;
    }

    @Unique
    private int signedit$indexAt(EditBox field, double mouseX) {
        String value = field.getValue();
        int left = field.getX() + Math.max(0,
                (field.getWidth() - Minecraft.getInstance().font.width(value)) / 2);
        int best = 0;
        int bestDistance = Integer.MAX_VALUE;
        for (int index = 0; index <= value.length(); index++) {
            int x = left + Minecraft.getInstance().font.width(value.substring(0, index));
            int distance = Math.abs((int) mouseX - x);
            if (distance < bestDistance) {
                best = index;
                bestDistance = distance;
            }
        }
        return best;
    }

    @Unique
    private void signedit$setSelection(
            int startLine,
            int startIndex,
            int endLine,
            int endIndex,
            List<EditBox> fields
    ) {
        boolean forward = startLine < endLine
                || (startLine == endLine && startIndex <= endIndex);
        int firstLine = Math.min(startLine, endLine);
        int lastLine = Math.max(startLine, endLine);
        for (int line = firstLine; line <= lastLine; line++) {
            EditBox field = fields.get(line);
            int start = line == startLine ? startIndex : (forward ? 0 : field.getValue().length());
            int end = line == endLine ? endIndex : (forward ? field.getValue().length() : 0);
            field.setCursorPosition(end);
            field.setHighlightPos(start);
        }
        signedit$activeField = fields.get(endLine);
        signedit$selectionEndLine = endLine;
        signedit$selectionEndIndex = endIndex;
    }

    @Unique
    private void signedit$saveCurrentText() {
        if (!signedit$customScreen) {
            return;
        }
        List<EditBox> fields = signedit$getLineFields();
        for (int line = 0; line < fields.size() && line < SignText.LINES; line++) {
            String value = fields.get(line).getValue();
            if (!value.equals(signedit$model.getLine(line).getText())) {
                signedit$model.setLineText(line, value);
                signedit$writeLine(line);
            }
        }
    }

    @Unique
    private void signedit$writeAllLines() {
        for (int line = 0; line < SignText.LINES; line++) {
            signedit$writeLine(line);
        }
    }

    @Unique
    private void signedit$writeLine(int line) {
        text.setLine(line, signedit$model.buildComponent(line));
        sign.setText(text.asImmutable(), slot);
    }

    @Unique
    private void signedit$updateFormattingFromCursor() {
        if (signedit$colorPickerInteraction) {
            return;
        }
        EditBox field = signedit$getCurrentField();
        if (field == null) {
            return;
        }
        int cursor = signedit$getActionCursor(field);
        int selection = signedit$getActionSelection(field);
        if (cursor != selection) {
            return;
        }
        if (signedit$stylePinned && field == signedit$pinnedField) {
            if (cursor == signedit$pinnedCursor) {
                return;
            }
            signedit$stylePinned = false;
        }
        int line = signedit$getCurrentLine();
        String value = signedit$model.getLine(line).getText();
        if (cursor > 0 && cursor <= value.length()) {
            signedit$activeStyle = signedit$model.getStyleAt(line, cursor - 1);
            if (signedit$activeStyle.color() != null) {
                if (signedit$colorPicker != null) {
                    signedit$colorPicker.setColor(signedit$activeStyle.color());
                }
                if (signedit$hexField != null) {
                    signedit$hexField.setColor(signedit$activeStyle.color());
                }
            } else {
                if (signedit$colorPicker != null) {
                    signedit$colorPicker.setColor(0);
                }
                if (signedit$hexField != null) {
                    signedit$hexField.setColor(0);
                }
            }
            signedit$updateToolbar();
        } else {
            signedit$activeStyle = TextStyle.EMPTY;
            if (signedit$colorPicker != null) {
                signedit$colorPicker.setColor(0);
            }
            if (signedit$hexField != null) {
                signedit$hexField.setColor(0);
            }
            signedit$updateToolbar();
        }
    }

    @Unique
    private void signedit$clearOtherLineSelections(EditBox focused) {
        for (EditBox field : signedit$getLineFields()) {
            if (field != focused) {
                field.setHighlightPos(field.getCursorPosition());
            }
        }
    }

    @Unique
    private boolean signedit$isInsideLineField(double mouseX, double mouseY) {
        for (EditBox field : signedit$getLineFields()) {
            if (mouseX >= field.getX() && mouseX < field.getX() + field.getWidth()
                    && mouseY >= field.getY() && mouseY < field.getY() + field.getHeight()) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private boolean signedit$isInsideColorPicker(double mouseX, double mouseY) {
        return signedit$colorPicker != null
                && mouseX >= signedit$colorPicker.getX()
                && mouseX < signedit$colorPicker.getX() + signedit$colorPicker.getWidth()
                && mouseY >= signedit$colorPicker.getY()
                && mouseY < signedit$colorPicker.getY() + signedit$colorPicker.getHeight();
    }

    @Unique
    private void signedit$updateToolbar() {
        if (signedit$toolbar != null) {
            signedit$toolbar.update(signedit$activeStyle);
        }
    }

    @Unique
    private int signedit$getInventorySlot(Minecraft minecraft) {
        int selected = minecraft.player.getInventory().getSelectedSlot();
        if (minecraft.player.getInventory().getItem(selected).isEmpty()) {
            return selected;
        }
        for (int slot = 0; slot < 9; slot++) {
            if (slot != selected && minecraft.player.getInventory().getItem(slot).isEmpty()) {
                return slot;
            }
        }
        return selected;
    }

    @Unique
    private boolean signedit$isEmpty(SignText front, SignText back) {
        for (int line = 0; line < SignText.LINES; line++) {
            if (!front.getMessages(false).get(line).getString().isEmpty()
                    || !back.getMessages(false).get(line).getString().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Unique
    private boolean signedit$textEquals(SignText first, SignText second) {
        return SignText.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, first).getOrThrow()
                .equals(SignText.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, second).getOrThrow());
    }

    @Unique
    private SignText signedit$normalizeText(SignText value) {
        SignTextModel model = new SignTextModel();
        model.loadFromSignText(value, false);
        return model.buildSignText(value);
    }
}
