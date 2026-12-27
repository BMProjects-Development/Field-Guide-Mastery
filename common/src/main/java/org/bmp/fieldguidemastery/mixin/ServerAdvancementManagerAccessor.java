package org.bmp.fieldguidemastery.mixin;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementTree;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ServerAdvancementManager;
import org.bmp.fieldguidemastery.server.MasteryAdvancements;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Map;

/** Keep generated definitions visible to vanilla while player progress is being read on reload. */
@Mixin(ServerAdvancementManager.class)
abstract class ServerAdvancementManagerAccessor implements MasteryAdvancements.Manager {
    @Shadow private Map<ResourceLocation, AdvancementHolder> advancements;
    @Shadow private AdvancementTree tree;

    @Override public void mastery$install(Map<ResourceLocation, AdvancementHolder> definitions, AdvancementTree updated) {
        advancements = definitions;
        tree = updated;
    }

    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("RETURN"))
    private void mastery$beforePlayersReload(CallbackInfo ci) {
        MasteryAdvancements.carryForward(this, advancements);
    }
}
