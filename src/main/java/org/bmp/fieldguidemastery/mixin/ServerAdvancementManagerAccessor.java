package org.bmp.fieldguidemastery.mixin;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementTree;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ServerAdvancementManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.Map;

/** The native manager has no API for catalog-dependent advancement definitions. */
@Mixin(ServerAdvancementManager.class)
public interface ServerAdvancementManagerAccessor {
    @Accessor("advancements") void mastery$advancements(Map<ResourceLocation, AdvancementHolder> advancements);
    @Accessor("tree") void mastery$tree(AdvancementTree tree);
}
