package org.bmp.fieldguidemastery.mixin.fabric;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import org.bmp.fieldguidemastery.server.PlacedBlocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
abstract class BlockItemMixin {
    @Inject(method = "placeBlock", at = @At("RETURN"))
    private void mastery$placed(BlockPlaceContext context, BlockState state, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue() || !(context.getLevel() instanceof ServerLevel level) || context.getPlayer() == null) return;
        var placements = PlacedBlocks.get(level);
        var pos = context.getClickedPos();
        placements.remove(level, pos);
        if (!(state.getBlock() instanceof CropBlock) && GuideCatalog.containsTarget(state.getBlock())) placements.add(level, pos);
    }
}
