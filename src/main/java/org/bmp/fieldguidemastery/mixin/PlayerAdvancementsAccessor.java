package org.bmp.fieldguidemastery.mixin;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.server.PlayerAdvancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.Set;

@Mixin(PlayerAdvancements.class)
public interface PlayerAdvancementsAccessor {
    @Accessor("visible") Set<AdvancementHolder> mastery$visible();
    @Accessor("rootsToUpdate") Set<AdvancementNode> mastery$rootsToUpdate();
}
