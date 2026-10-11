package org.bmp.fieldguidemastery.mixin;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ServerAdvancementManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.Map;

@Mixin(ServerAdvancementManager.class)
public interface AdvancementManagerAccessor {
    @Accessor("advancements")
    void mastery$setAdvancements(Map<ResourceLocation, AdvancementHolder> advancements);
}
