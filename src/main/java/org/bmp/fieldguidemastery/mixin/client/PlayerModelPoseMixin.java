package org.bmp.fieldguidemastery.mixin.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.bmp.fieldguidemastery.client.CharacterPreviewPose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class PlayerModelPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void mastery$previewPose(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        CharacterPreviewPose.apply((PlayerModel<?>)(Object)this, entity);
    }
}
