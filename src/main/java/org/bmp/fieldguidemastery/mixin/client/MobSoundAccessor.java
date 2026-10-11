package org.bmp.fieldguidemastery.mixin.client;

import net.minecraft.world.entity.Mob;
import net.minecraft.sounds.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Mob.class)
public interface MobSoundAccessor {
    @Invoker("getAmbientSound") SoundEvent mastery$ambientSound();
}
