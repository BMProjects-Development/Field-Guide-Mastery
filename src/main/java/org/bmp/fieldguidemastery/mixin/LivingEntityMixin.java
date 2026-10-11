package org.bmp.fieldguidemastery.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.bmp.fieldguidemastery.server.MasteryServer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow protected boolean dead;
    @Unique private boolean mastery$countedDeath;
    @Inject(method = "die", at = @At("RETURN"))
    private void mastery$confirmedDeath(DamageSource source, CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (!entity.level().isClientSide() && dead && !mastery$countedDeath) {
            mastery$countedDeath = true;
            MasteryServer.confirmDeath(entity);
        }
    }
}
