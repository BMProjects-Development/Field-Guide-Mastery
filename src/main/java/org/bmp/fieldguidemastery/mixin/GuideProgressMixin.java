package org.bmp.fieldguidemastery.mixin;

import com.evandev.fieldguide.server.progress.PlayerFieldGuideProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.bmp.fieldguidemastery.server.MasteryServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerFieldGuideProgress.class, remap = false)
public abstract class GuideProgressMixin {
    @Inject(method = "unlock", at = @At("HEAD"), cancellable = true)
    private void mastery$gate(ServerPlayer player, ResourceLocation id, String variant, boolean grantXp, CallbackInfo ci) {
        if (MasteryServer.blockUnlock(player, id)) ci.cancel();
    }
    @Inject(method = "unlock", at = @At("RETURN"))
    private void mastery$classic(ServerPlayer player, ResourceLocation id, String variant, boolean grantXp, CallbackInfo ci) {
        MasteryServer.classicUnlock(player, id);
    }
}
