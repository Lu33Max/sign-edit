package de.lumax.signedit.mixin;

import de.lumax.signedit.access.TextFieldHelperAccess;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EditBox.class)
public abstract class TextFieldHelperMixin implements TextFieldHelperAccess {

    @Shadow
    private int highlightPos;

    @Unique
    private int signedit$editStart;
    @Unique
    private int signedit$editEnd;
    @Unique
    private boolean signedit$hasPendingEdit;

    @Override
    public int signedit$getEditStart() {
        return signedit$editStart;
    }

    @Override
    public int signedit$getEditEnd() {
        return signedit$editEnd;
    }

    @Override
    public int signedit$getSelectionPos() {
        return highlightPos;
    }

    @Override
    public boolean signedit$hasPendingEdit() {
        return signedit$hasPendingEdit;
    }

    @Override
    public void signedit$clearPendingEdit() {
        signedit$hasPendingEdit = false;
    }

    @Inject(method = "insertText", at = @At("HEAD"))
    private void signedit$beforeInsert(String text, CallbackInfo ci) {
        EditBox self = (EditBox) (Object) this;
        int cursor = self.getCursorPosition();
        signedit$editStart = Math.min(cursor, highlightPos);
        signedit$editEnd = Math.max(cursor, highlightPos);
        signedit$hasPendingEdit = true;
    }

    @Inject(method = "deleteChars", at = @At("HEAD"))
    private void signedit$beforeDelete(int count, CallbackInfo ci) {
        EditBox self = (EditBox) (Object) this;
        int cursor = self.getCursorPosition();
        if (cursor != highlightPos) {
            signedit$editStart = Math.min(cursor, highlightPos);
            signedit$editEnd = Math.max(cursor, highlightPos);
        } else {
            int otherPos = Util.offsetByCodepoints(self.getValue(), cursor, count);
            signedit$editStart = Math.min(otherPos, cursor);
            signedit$editEnd = Math.max(otherPos, cursor);
        }
        signedit$hasPendingEdit = true;
    }
}
