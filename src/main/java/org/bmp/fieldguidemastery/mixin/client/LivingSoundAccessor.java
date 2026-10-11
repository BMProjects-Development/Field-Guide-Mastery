package org.bmp.fieldguidemastery.mixin.client;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingSoundAccessor {
    @Invoker("getHurtSound") SoundEvent mastery$hurtSound(DamageSource source);
}
