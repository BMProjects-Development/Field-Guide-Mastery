package org.bmp.fieldguidemastery;

import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.fml.config.ModConfig;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import org.bmp.fieldguidemastery.config.MasteryConfig;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.server.*;

public final class FieldGuideMastery implements ModInitializer {
    public static final String ID = "fieldguidemastery";

    @Override public void onInitialize() {
        net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.TRIGGER_TYPES,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID, "stage"), StageTrigger.INSTANCE);
        NeoForgeConfigRegistry.INSTANCE.register(ID, ModConfig.Type.SERVER, MasteryConfig.SPEC);
        NeoForgeModConfigEvents.reloading(ID).register(config -> {
            if (config.getSpec() == MasteryConfig.SPEC) MasteryServer.reload();
        });
        ServerLifecycleEvents.SERVER_STARTED.register(MasteryServer::start);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> MasteryServer.stop());
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (success) MasteryServer.reload();
        });
        ServerTickEvents.END_SERVER_TICK.register(MasteryServer::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> MasteryServer.join(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> MasteryServer.leave(handler.player));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> MasteryCommands.register(dispatcher));
        ServerLivingEntityEvents.AFTER_DEATH.register((mob, source) -> {
            if (!(mob instanceof Mob) && !GuideCatalog.containsTarget(mob.getType())) return;
            var killer = source.getEntity();
            if (!(killer instanceof ServerPlayer) && MasteryConfig.ALLOW_INDIRECT_KILLS.get()) killer = mob.getKillCredit();
            if (killer instanceof ServerPlayer player && MasteryServer.canPractice(player)) {
                MasteryServer.mobKilled(player);
                MasteryServer.practice(player, mob.getType());
            }
        });
        PlayerBlockBreakEvents.AFTER.register((world, entity, pos, state, blockEntity) -> {
            if (!(world instanceof ServerLevel level) || !(entity instanceof ServerPlayer player)) return;
            var placements = PlacedBlocks.get(level);
            boolean placed = placements.contains(level, pos);
            placements.remove(level, pos);
            if (placed && !MasteryConfig.ALLOW_PLACED_BLOCKS.get()) return;
            if (state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state)) return;
            if (player.isCreative() || player.hasCorrectToolForDrops(state)) MasteryServer.practice(player, state.getBlock());
        });
        var client = PayloadTypeRegistry.playS2C();
        client.register(StatisticsPacket.TYPE, StatisticsPacket.CODEC);
        client.register(MasteryCatalog.TYPE, MasteryCatalog.CODEC);
        client.register(MasterySnapshot.TYPE, MasterySnapshot.CODEC);
        client.register(TrophyEarnedPacket.TYPE, TrophyEarnedPacket.CODEC);
        client.register(MedalNotes.TYPE, MedalNotes.CODEC);
        PayloadTypeRegistry.playC2S().register(MedalNotes.TYPE, MedalNotes.CODEC);
        PayloadTypeRegistry.playC2S().register(MasteryAction.TYPE, MasteryAction.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MasteryAction.TYPE, (p, ctx) -> MasteryServer.action(ctx.player(), p));
        ServerPlayNetworking.registerGlobalReceiver(MedalNotes.TYPE, (p, ctx) -> MasteryServer.medalNotes(ctx.player(), p));
    }
}
