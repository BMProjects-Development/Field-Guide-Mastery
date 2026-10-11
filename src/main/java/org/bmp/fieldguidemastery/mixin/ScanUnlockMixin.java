package org.bmp.fieldguidemastery.mixin;

import com.evandev.fieldguide.api.EntryUnlockData;
import com.evandev.fieldguide.network.ScanUnlockPacket;
import com.evandev.fieldguide.server.progress.PlayerFieldGuideProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.bmp.fieldguidemastery.server.MasteryServer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = ScanUnlockPacket.class, remap = false)
public abstract class ScanUnlockMixin {
    @Shadow @Final private BlockPos targetBlockPos;
    @Shadow @Final private int targetEntityId;
    @Redirect(method = "handleServer", at = @At(value = "INVOKE", target =
        "Lcom/evandev/fieldguide/server/progress/PlayerFieldGuideProgress;tryUnlock(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/resources/ResourceLocation;Ljava/lang/String;Lcom/evandev/fieldguide/api/EntryUnlockData$UnlockTrigger;)V"))
    private void mastery$scan(PlayerFieldGuideProgress progress, ServerPlayer player, ResourceLocation id,
                              String variant, EntryUnlockData.UnlockTrigger trigger) {
        if (!MasteryServer.scan(player, id, variant, targetBlockPos, targetEntityId))
            progress.tryUnlock(player, id, variant, trigger);
    }
}
