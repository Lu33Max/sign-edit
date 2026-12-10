package de.lumax.signedit.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import de.lumax.signedit.access.SignEditHexFieldAccess;
import de.lumax.signedit.access.SignEditScreenAccess;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ContainerEventHandler.class)
public interface ContainerEventHandlerMixin {

    @Inject(
            method = "mouseClicked",
            at = @At("HEAD"),
            cancellable = true
    )
    private void signedit$mouseClicked(
            MouseButtonEvent event,
            boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir
    ) {
        ContainerEventHandler handler =
                (ContainerEventHandler) this;

        if (handler instanceof SignEditHexFieldAccess access) {
            access.signedit$handleScreenMouseClick(
                    event.x(),
                    event.y(),
                    event.button()
            );
        }
        if (handler instanceof SignEditScreenAccess access
                && access.signedit$mouseClicked(event.x(), event.y(), event.button())) {
            handler.setDragging(event.button() == InputConstants.MOUSE_BUTTON_LEFT);
            cir.setReturnValue(true);
        }
    }

    @Inject(
            method = "mouseClicked",
            at = @At("TAIL")
    )
    private void signedit$afterMouseClicked(
            MouseButtonEvent event,
            boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir
    ) {
        ContainerEventHandler handler = (ContainerEventHandler) this;

        if (handler instanceof SignEditHexFieldAccess access) {
            access.signedit$finishScreenMouseClick();
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void signedit$mouseDragged(MouseButtonEvent event, double dx, double dy,
                                       CallbackInfoReturnable<Boolean> cir) {
        ContainerEventHandler handler = (ContainerEventHandler) this;
        if (handler instanceof SignEditScreenAccess access
                && access.signedit$mouseDragged(event.x(), event.y(), event.button())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"))
    private void signedit$mouseReleased(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof SignEditScreenAccess access) {
            access.signedit$mouseReleased(event.button());
        }
    }

    @Inject(method = "mouseReleased", at = @At("TAIL"))
    private void signedit$afterMouseReleased(
            MouseButtonEvent event,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if ((Object) this instanceof SignEditScreenAccess access) {
            access.signedit$finishMouseRelease();
        }
    }
}
