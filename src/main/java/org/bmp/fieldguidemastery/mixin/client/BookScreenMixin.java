package org.bmp.fieldguidemastery.mixin.client;

import com.evandev.fieldguide.client.gui.screens.BookScreen;
import org.bmp.fieldguidemastery.client.MasteryClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value = BookScreen.class, remap = false)
public abstract class BookScreenMixin {
    @Inject(method = "isPauseScreen", at = @At("HEAD"), cancellable = true)
    private void mastery$keepResearchRunning(CallbackInfoReturnable<Boolean> cir) {
        if (MasteryClient.researching()) cir.setReturnValue(false);
    }
}
