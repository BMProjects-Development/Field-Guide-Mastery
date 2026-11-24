package org.bmp.fieldguidemastery.server;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import org.bmp.fieldguidemastery.config.MasteryConfig;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class MasteryEvents {
    private record BlockLocation(ServerLevel level, BlockPos pos) {}

    private static final class Break {
        final ServerPlayer player;
        final BlockState state;
        boolean harvest;

        Break(ServerPlayer player, BlockState state) {
            this.player = player;
            this.state = state;
        }
    }

    private static final class Death {
        final ServerPlayer player;
        int age;

        Death(ServerPlayer player) {
            this.player = player;
        }
    }

    private static final Map<BlockLocation, Break> BREAKS = new HashMap<>();
    private static final Map<LivingEntity, Boolean> DEATHS = new WeakHashMap<>();
    private static final Map<LivingEntity, Death> PENDING_DEATHS = new IdentityHashMap<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent event) {
        MasteryServer.start(event.getServer());
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        MasteryServer.stop();
        BREAKS.clear();
        DEATHS.clear();
        PENDING_DEATHS.clear();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (var iterator = PENDING_DEATHS.entrySet().iterator(); iterator.hasNext();) {
            var death = iterator.next();
            var entity = death.getKey();
            var candidate = death.getValue();
            if (entity.deathTime > 0 || entity.getRemovalReason() == Entity.RemovalReason.KILLED) {
                if (MasteryServer.canPractice(candidate.player)) {
                    MasteryServer.mobKilled(candidate.player);
                    MasteryServer.practice(candidate.player, entity.getType());
                }
                DEATHS.put(entity, true);
                iterator.remove();
            } else if (++candidate.age >= 3) {
                iterator.remove();
            }
        }
        BREAKS.forEach((location, broken) -> {
            var level = location.level();
            var pos = location.pos();
            if (!level.hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()))
                    || level.getBlockState(pos).is(broken.state.getBlock())) return;
            var placements = PlacedBlocks.get(level);
            boolean placed = placements.contains(level, pos);
            placements.remove(level, pos);
            if (broken.harvest && (!placed || MasteryConfig.ALLOW_PLACED_BLOCKS.get())) {
                MasteryServer.practice(broken.player, broken.state.getBlock());
            }
        });
        BREAKS.clear();
        MasteryServer.tick(event.getServer());
    }

    @SubscribeEvent
    public static void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) MasteryServer.join(player);
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) MasteryServer.leave(player);
    }

    @SubscribeEvent
    public static void reload(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) MasteryServer.reload();
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        MasteryCommands.register(event.getDispatcher());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        var mob = event.getEntity();
        if (mob.level().isClientSide() || DEATHS.containsKey(mob)
                || !(mob instanceof Mob) && !GuideCatalog.containsTarget(mob.getType())) return;
        Entity killer = event.getSource().getEntity();
        if (!(killer instanceof ServerPlayer) && MasteryConfig.ALLOW_INDIRECT_KILLS.get()) killer = mob.getKillCredit();
        if (killer instanceof ServerPlayer player && MasteryServer.canPractice(player)) PENDING_DEATHS.put(mob, new Death(player));
        else PENDING_DEATHS.remove(mob);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0) return;
        Entity source = event.getSource().getEntity();
        double bonus;
        if (source instanceof ServerPlayer player && !(event.getEntity() instanceof net.minecraft.world.entity.player.Player)) {
            bonus = MasteryServer.bonus(player, event.getEntity(), false);
        } else if (event.getEntity() instanceof ServerPlayer player && source != null
                && !(source instanceof net.minecraft.world.entity.player.Player)) {
            bonus = -MasteryServer.bonus(player, source, true);
        } else {
            return;
        }
        if (bonus != 0) event.setAmount((float) (event.getAmount() * (1 + bonus)));
    }

    @SubscribeEvent
    public static void breakSpeed(PlayerEvent.BreakSpeed event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            double bonus = MasteryServer.harvestBonus(player, event.getState().getBlock());
            if (bonus > 0) event.setNewSpeed((float) (event.getNewSpeed() * (1 + bonus)));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void breaking(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getPlayer() instanceof ServerPlayer player)) return;
        var state = event.getState();
        var placements = PlacedBlocks.get(level);
        if (!GuideCatalog.containsTarget(state.getBlock()) && !placements.contains(level, event.getPos())) return;

        var broken = new Break(player, state);
        broken.harvest = player.isCreative() && MasteryConfig.ALLOW_CREATIVE.get() && mature(state);
        BREAKS.put(new BlockLocation(level, event.getPos().immutable()), broken);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void drops(BlockDropsEvent event) {
        if (BREAKS.isEmpty() || !(event.getBreaker() instanceof ServerPlayer player)) return;
        var broken = BREAKS.get(new BlockLocation(event.getLevel(), event.getPos()));
        if (broken != null && broken.player == player && broken.state == event.getState()) {
            broken.harvest = mature(broken.state);
        }
    }

    private static boolean mature(BlockState state) {
        return !(state.getBlock() instanceof CropBlock crop) || crop.isMaxAge(state);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getEntity() == null) return;
        var placements = PlacedBlocks.get(level);
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (var snapshot : multi.getReplacedBlockSnapshots()) markPlacement(level, snapshot.getPos(), placements);
        } else {
            markPlacement(level, event.getPos(), placements);
        }
    }

    private static void markPlacement(ServerLevel level, BlockPos pos, PlacedBlocks placements) {
        var block = level.getBlockState(pos).getBlock();
        placements.remove(level, pos);
        if (!(block instanceof CropBlock) && GuideCatalog.containsTarget(block)) placements.add(level, pos);
    }

    private MasteryEvents() {}
}
