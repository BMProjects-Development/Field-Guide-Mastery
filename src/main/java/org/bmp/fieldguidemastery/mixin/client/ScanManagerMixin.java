package org.bmp.fieldguidemastery.mixin.client;

import com.evandev.fieldguide.client.scan.manager.FieldGuideScanManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.bmp.fieldguidemastery.client.MasteryClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FieldGuideScanManager.class, remap = false)
public abstract class ScanManagerMixin {
    @Inject(method = "needsVariantScan(Ljava/lang/Object;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z",
        at = @At("HEAD"), cancellable = true)
    private static void mastery$stopRepeatedScan(Object entry, ResourceLocation id, Level level, BlockPos pos,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (MasteryClient.awaitingResearch(entry)) cir.setReturnValue(false);
    }
}
