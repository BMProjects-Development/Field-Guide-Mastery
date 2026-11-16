package org.bmp.fieldguidemastery.mixin;

import com.evandev.fieldguide.server.progress.PlayerFieldGuideProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.bmp.fieldguidemastery.server.MasteryServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

/** Field Guide's unlock callbacks require optional KubeJS; no public NeoForge unlock event exists. */
@Mixin(value = PlayerFieldGuideProgress.class, remap = false)
public abstract class GuideProgressMixin {
    /** Native grantXp=false still executes configured reward commands. Suppress them only during import. */
    @WrapWithCondition(method = "unlock", at = @At(value = "INVOKE", target =
            "Lcom/evandev/fieldguide/server/progress/UnlockRewards;grant(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/resources/ResourceLocation;Z)V"))
    private boolean mastery$restoreWithoutRewards(ServerPlayer player, ResourceLocation id, boolean grantXp) {
        return !MasteryServer.restoringDiscovery(player);
    }
    @Inject(method = "unlock", at = @At("RETURN"))
    private void mastery$discovered(ServerPlayer player, ResourceLocation id, String variant, boolean grantXp, CallbackInfo ci) {
        MasteryServer.discovered(player, id);
    }
}
