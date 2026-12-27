package org.bmp.fieldguidemastery.mixin.fabric;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.bmp.fieldguidemastery.server.MasteryServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(LivingEntity.class)
abstract class DamageMixin {
    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float mastery$damage(float amount, DamageSource source, float original) {
        var victim = (LivingEntity) (Object) this;
        if (amount <= 0 || victim.level().isClientSide()) return amount;
        var attacker = source.getEntity();
        if (attacker instanceof ServerPlayer player && !(victim instanceof Player))
            return (float) (amount * (1 + MasteryServer.bonus(player, victim, false)));
        if (victim instanceof ServerPlayer player && attacker != null && !(attacker instanceof Player))
            return (float) (amount * (1 - MasteryServer.bonus(player, attacker, true)));
        return amount;
    }
}
