package de.lumax.signedit.mixin;

import de.lumax.signedit.access.SignEditScreenAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(EditBox.class)
public abstract class SignLineEditBoxMixin {

    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void signedit$renderFormattedLine(
            GuiGraphicsExtractor graphics,
            CallbackInfo ci
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.gui.screen() instanceof SignEditScreenAccess access)
                || !access.signedit$isCustomScreen()) {
            return;
        }

        List<EditBox> fields = signedit$getLineFields(minecraft.gui.screen());
        int line = fields.indexOf(this);
        if (line < 0 || line >= 4) {
            return;
        }

        EditBox field = fields.get(line);
        Component component = access.signedit$getFormattedLine(line);
        String value = field.getValue();
        int width = minecraft.font.width(component);
        int x = field.getX() + Math.max(0, (field.getWidth() - width) / 2);
        int y = field.getY() + Math.max(0, (field.getHeight() - 9) / 2);
        int cursor = access.signedit$getDisplayCursor(line);
        int selection = access.signedit$getDisplaySelection(line);
        int selectionStart = Math.min(cursor, selection);
        int selectionEnd = Math.max(cursor, selection);
        if (selectionStart != selectionEnd) {
            Component prefix = access.signedit$getFormattedLine(line, 0, selectionStart);
            Component selected = access.signedit$getFormattedLine(line, selectionStart, selectionEnd);
            int selectionX = field.getX()
                    + Math.max(0, (field.getWidth() - width) / 2)
                    + minecraft.font.width(prefix);
            int selectionWidth = minecraft.font.width(selected);
            graphics.fill(selectionX, y - 1, selectionX + selectionWidth, y + 10, 0xFF5A8DFF);
        }
        graphics.text(minecraft.font, component, x, y, 0xFF000000, false);

        if (access.signedit$shouldDisplayCursor(line)) {
            cursor = Math.clamp(cursor, 0, value.length());
            int cursorX = field.getX()
                    + Math.max(0, (field.getWidth() - width) / 2)
                    + minecraft.font.width(access.signedit$getFormattedLine(line, 0, cursor));
            graphics.fill(cursorX, y - 1, cursorX + 1, y + 10, 0xFFFFFFFF);
        }
        ci.cancel();
    }

    @Unique
    private static List<EditBox> signedit$getLineFields(Screen screen) {
        List<EditBox> fields = new ArrayList<>();
        for (var child : screen.children()) {
            if (child instanceof EditBox editBox) {
                fields.add(editBox);
            }
        }
        return fields.size() > 4 ? fields.subList(0, 4) : fields;
    }
}
