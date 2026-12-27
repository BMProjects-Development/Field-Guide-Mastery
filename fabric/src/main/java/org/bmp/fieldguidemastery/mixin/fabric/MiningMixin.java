package org.bmp.fieldguidemastery.mixin.fabric;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.bmp.fieldguidemastery.server.MasteryServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class MiningMixin {
    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
    private float mastery$speed(float speed, BlockState state) {
        var player = (Player) (Object) this;
        var bonus = player instanceof ServerPlayer server ? MasteryServer.harvestBonus(server, state.getBlock())
                : org.bmp.fieldguidemastery.Platform.clientBonus.applyAsDouble(state.getBlock());
        return (float) (speed * (1 + bonus));
    }
}
