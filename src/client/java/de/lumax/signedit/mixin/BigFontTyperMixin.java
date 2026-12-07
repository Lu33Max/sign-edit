package de.lumax.signedit.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import de.lumax.signedit.compat.BigSignWriterEdit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.util.Map;

@Pseudo
@Mixin(targets = "dev.chililisoup.bigsignwriter.input.BigFontTyper", remap = false)
public abstract class BigFontTyperMixin {
    @WrapOperation(
            method = "typeLines([Ljava/lang/String;Ljava/lang/String;)V",
            at = @At(value = "INVOKE",
                    target = "Ldev/chililisoup/bigsignwriter/input/SignEditContext;setCurrentLineMessage(Ljava/lang/String;)V")
    )
    private void signedit$insert(
            @Coerce Object context, String message, Operation<Void> original,
            @Local(index = 20) String prefix
    ) {
        BigSignWriterEdit.run(prefix.length(), prefix.length(), () -> original.call(context, message));
    }

    @WrapOperation(
            method = "deleteBigChar",
            at = @At(value = "INVOKE",
                    target = "Ldev/chililisoup/bigsignwriter/input/SignEditContext;setCurrentLineMessage(Ljava/lang/String;)V")
    )
    private void signedit$delete(
            @Coerce Object context, String message, Operation<Void> original,
            @Local(index = 4) int startLine,
            @Local(index = 8) Map.Entry<Integer, Integer[]> endSplit,
            @Local(index = 9) Map.Entry<Integer, Integer[]> startSplit,
            @Local(index = 11) int line
    ) {
        int index = line - startLine;
        BigSignWriterEdit.run(startSplit.getValue()[index], endSplit.getValue()[index],
                () -> original.call(context, message));
    }

    @WrapOperation(
            method = "clearSign",
            at = @At(value = "INVOKE",
                    target = "Ldev/chililisoup/bigsignwriter/input/SignEditContext;setCurrentLineMessage(Ljava/lang/String;)V")
    )
    private void signedit$clear(@Coerce Object context, String message, Operation<Void> original) {
        BigSignWriterEdit.run(0, Integer.MAX_VALUE, () -> original.call(context, message));
    }
}
