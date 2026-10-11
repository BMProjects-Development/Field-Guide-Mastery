package org.bmp.fieldguidemastery.mixin.client;

import com.evandev.fieldguide.client.progress.ProgressManager;
import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.scan.manager.FieldGuideRaytracer;
import org.bmp.fieldguidemastery.client.MasteryClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = FieldGuideRaytracer.class, remap = false)
public abstract class RaytracerMixin {
    @Redirect(method = "processScanning", at = @At(value = "INVOKE", target =
        "Lcom/evandev/fieldguide/client/progress/ProgressManager;isUnlocked(Ljava/lang/Object;)Z"))
    private boolean mastery$alreadyScanned(ProgressManager manager, Object entry) {
        return manager.isUnlocked(entry) || MasteryClient.observed(entry);
    }
    @Redirect(method = "processScanning", at = @At(value = "INVOKE", target =
        "Lcom/evandev/fieldguide/client/ClientFieldGuideManager;isVariantUnlocked(Ljava/lang/Object;Ljava/lang/String;)Z"))
    private boolean mastery$deferVariants(Object entry, String variant) {
        return MasteryClient.awaitingResearch(entry) || ClientFieldGuideManager.isVariantUnlocked(entry, variant);
    }
}
