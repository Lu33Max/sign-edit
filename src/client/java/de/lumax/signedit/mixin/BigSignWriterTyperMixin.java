package de.lumax.signedit.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import de.lumax.signedit.compat.BigSignWriterEditTarget;
import dev.chililisoup.bigsignwriter.input.SignEditContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Pseudo
@Mixin(targets = "dev.chililisoup.bigsignwriter.input.BigFontTyper", remap = false)
public abstract class BigSignWriterTyperMixin {
    @org.spongepowered.asm.mixin.Shadow public abstract SignEditContext context();

    @Inject(method = "typeLines([Ljava/lang/String;Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
    private void signedit$prepareInsert(String[] lines, String separator, CallbackInfo callback) {
        if (lines.length > 0 && context().screen instanceof BigSignWriterEditTarget target
                && !target.signedit$prepareBigInsert()) callback.cancel();
    }

    // BigSignWriter sends whole lines; its 3.1.2 locals identify the exact edited range.
    @WrapOperation(method = "typeLines([Ljava/lang/String;Ljava/lang/String;)V",
            at = @At(value = "INVOKE",
                    target = "Ldev/chililisoup/bigsignwriter/input/SignEditContext;setCurrentLineMessage(Ljava/lang/String;)V"))
    private void signedit$insert(SignEditContext context, String message, Operation<Void> original,
                                 @Local(index = 20) String prefix) {
        signedit$replace(context, message, original, prefix.length(), prefix.length());
    }

    @WrapOperation(method = "deleteBigChar",
            at = @At(value = "INVOKE",
                    target = "Ldev/chililisoup/bigsignwriter/input/SignEditContext;setCurrentLineMessage(Ljava/lang/String;)V"))
    private void signedit$delete(SignEditContext context, String message, Operation<Void> original,
                                 @Local(index = 4) int startLine,
                                 @Local(index = 8) Map.Entry<Integer, Integer[]> endSplit,
                                 @Local(index = 9) Map.Entry<Integer, Integer[]> startSplit,
                                 @Local(index = 11) int line) {
        int index = line - startLine;
        signedit$replace(context, message, original, startSplit.getValue()[index], endSplit.getValue()[index]);
    }

    @WrapOperation(method = "clearSign",
            at = @At(value = "INVOKE",
                    target = "Ldev/chililisoup/bigsignwriter/input/SignEditContext;setCurrentLineMessage(Ljava/lang/String;)V"))
    private void signedit$clear(SignEditContext context, String message, Operation<Void> original) {
        signedit$replace(context, message, original, 0, context.messages[context.getLine()].length());
    }

    @org.spongepowered.asm.mixin.Unique
    private void signedit$replace(SignEditContext context, String message, Operation<Void> original, int start, int end) {
        if (context.screen instanceof BigSignWriterEditTarget target) {
            target.signedit$replaceRange(start, end, () -> original.call(context, message));
        } else {
            original.call(context, message);
        }
    }
}
