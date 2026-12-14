package de.lumax.signedit.mixin;

import de.lumax.signedit.compat.BigSignWriterCursor;
import de.lumax.signedit.compat.BigSignWriterCursorBinding;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.chililisoup.bigsignwriter.util.TextFieldHelper", remap = false)
public abstract class BigSignWriterTextFieldMixin implements BigSignWriterCursorBinding {
    @Unique
    private @Nullable BigSignWriterCursor signedit$cursor;

    @Override
    public void signedit$setCursorDelegate(BigSignWriterCursor cursor) {
        signedit$cursor = cursor;
    }

    @Inject(method = "getCursorPos", at = @At("HEAD"), cancellable = true)
    private void signedit$getCursor(CallbackInfoReturnable<Integer> callback) {
        if (signedit$cursor != null) callback.setReturnValue(signedit$cursor.getCursor());
    }

    @Inject(method = "setCursorPos", at = @At("HEAD"), cancellable = true)
    private void signedit$setCursor(int index, boolean extend, CallbackInfo callback) {
        if (signedit$cursor != null) {
            signedit$cursor.setCursor(index, extend);
            callback.cancel();
        }
    }

    @Inject(method = "setCursorToStart", at = @At("HEAD"), cancellable = true)
    private void signedit$cursorToStart(CallbackInfo callback) {
        if (signedit$cursor != null) {
            signedit$cursor.setCursor(0, false);
            callback.cancel();
        }
    }

    @Inject(method = "setCursorToEnd", at = @At("HEAD"), cancellable = true)
    private void signedit$cursorToEnd(CallbackInfo callback) {
        if (signedit$cursor != null) {
            signedit$cursor.setCursor(signedit$cursor.lineLength(), false);
            callback.cancel();
        }
    }

    @Inject(method = "setSelectionPos", at = @At("HEAD"), cancellable = true)
    private void signedit$setSelection(int index, CallbackInfo callback) {
        if (signedit$cursor != null) {
            signedit$cursor.setSelection(index);
            callback.cancel();
        }
    }
}
