package org.bmp.fieldguidemastery.server;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

public final class MasteryEvents {
    private record Harvest(ServerPlayer player, net.minecraft.server.level.ServerLevel level,
                           net.minecraft.core.BlockPos position, net.minecraft.world.level.block.state.BlockState state) {}
    private static final List<Harvest> HARVESTS = new ArrayList<>();
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent e) { MasteryServer.start(e.getServer()); HARVESTS.clear(); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent e) { MasteryServer.stop(); HARVESTS.clear(); }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e) {
        for (Harvest harvest : List.copyOf(HARVESTS)) {
            if (!harvest.player().hasDisconnected() && harvest.level().hasChunkAt(harvest.position())
                    && !harvest.level().getBlockState(harvest.position()).equals(harvest.state())) {
                MasteryServer.practice(harvest.player(), harvest.state().getBlock());
            }
        }
        HARVESTS.clear(); MasteryServer.tick(e.getServer());
    }
    @SubscribeEvent public static void join(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) MasteryServer.join(player);
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) MasteryServer.leave(player);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        if (e.getEntity() instanceof ServerPlayer player) MasteryServer.join(player);
    }
    @SubscribeEvent public static void reload(OnDatapackSyncEvent e) { if (e.getPlayer() == null) MasteryServer.reload(); }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e) { MasteryCommands.register(e.getDispatcher()); }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent e) {
        if (!e.getEntity().level().isClientSide()) MasteryServer.pendingDeath(e.getEntity());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingIncomingDamageEvent e) {
        Entity source = e.getSource().getEntity();
        double multiplier = 1;
        if (source instanceof ServerPlayer player && !(e.getEntity() instanceof ServerPlayer))
            multiplier += MasteryServer.bonus(player, e.getEntity(), false);
        if (e.getEntity() instanceof ServerPlayer player && source != null && !(source instanceof ServerPlayer))
            multiplier *= 1 - MasteryServer.bonus(player, source, true);
        if (multiplier != 1) e.setAmount((float) (e.getAmount() * multiplier));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void harvest(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) return;
        if (e.getState().getBlock() instanceof CropBlock crop && !crop.isMaxAge(e.getState())) return;
        if (PlacedPlants.get(player.serverLevel()).contains(player.serverLevel(), e.getPos())) return;
        HARVESTS.add(new Harvest(player, player.serverLevel(), e.getPos().immutable(), e.getState()));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) {
            // Growth-state crops can be farmed normally; reusable placed flowers cannot.
            if (!(e.getPlacedBlock().getBlock() instanceof CropBlock))
                PlacedPlants.get(player.serverLevel()).add(player.serverLevel(), e.getPos());
        }
    }
}
