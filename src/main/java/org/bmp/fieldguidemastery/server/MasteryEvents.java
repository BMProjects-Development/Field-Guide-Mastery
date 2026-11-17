package org.bmp.fieldguidemastery.server;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;
import java.util.function.BooleanSupplier;

public final class MasteryEvents {
    private record Pending(ServerPlayer player, Object target, String action, BooleanSupplier success) {}
    private static final Map<String, Pending> PENDING = new LinkedHashMap<>();
    private static final Map<LivingEntity, Boolean> DEATHS = new WeakHashMap<>();
    private static final class Death {
        final ServerPlayer player;
        int age;
        Death(ServerPlayer player) { this.player = player; }
    }
    private static final Map<LivingEntity, Death> PENDING_DEATHS = new IdentityHashMap<>();
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent e) { MasteryServer.start(e.getServer()); PENDING.clear(); DEATHS.clear(); PENDING_DEATHS.clear(); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent e) { MasteryServer.stop(); PENDING.clear(); DEATHS.clear(); PENDING_DEATHS.clear(); }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e) {
        for (var iterator = PENDING_DEATHS.entrySet().iterator(); iterator.hasNext();) {
            var death = iterator.next(); var entity = death.getKey(); var candidate = death.getValue();
            if (entity.deathTime > 0 || entity.isRemoved() && entity.getRemovalReason() == Entity.RemovalReason.KILLED) {
                if (!candidate.player.hasDisconnected()) {
                    if (entity instanceof Mob) MasteryServer.mobKilled(candidate.player);
                    MasteryServer.practice(candidate.player, entity.getType(), "kill");
                }
                DEATHS.put(entity, true); iterator.remove();
            } else if (++candidate.age >= 3) iterator.remove();
        }
        for (var pending : PENDING.values()) if (!pending.player().hasDisconnected() && pending.success().getAsBoolean())
            MasteryServer.practice(pending.player(), pending.target(), pending.action());
        PENDING.clear(); MasteryServer.tick(e.getServer());
    }
    @SubscribeEvent public static void join(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) MasteryServer.join(p);
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) MasteryServer.leave(p);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        if (e.getEntity() instanceof ServerPlayer p) MasteryServer.join(p);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) MasteryServer.cancel(p);
    }
    @SubscribeEvent public static void reload(OnDatapackSyncEvent e) { if (e.getPlayer() == null) MasteryServer.reload(); }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e) { MasteryCommands.register(e.getDispatcher()); }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent e) {
        var entity = e.getEntity();
        if (entity.level().isClientSide() || DEATHS.containsKey(entity)) return;
        if (entity.getKillCredit() instanceof ServerPlayer p) {
            PENDING_DEATHS.putIfAbsent(entity, new Death(p));
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingIncomingDamageEvent e) {
        if (e.getAmount() <= 0) return;
        Entity source = e.getSource().getEntity();
        double multiplier = 1;
        if (source instanceof ServerPlayer p && !(e.getEntity() instanceof net.minecraft.world.entity.player.Player))
            multiplier += MasteryServer.bonus(p, e.getEntity(), false);
        if (e.getEntity() instanceof ServerPlayer p && source != null && !(source instanceof net.minecraft.world.entity.player.Player))
            multiplier *= 1 - MasteryServer.bonus(p, source, true);
        if (multiplier != 1) e.setAmount((float) (e.getAmount() * multiplier));
    }
    @SubscribeEvent public static void breakSpeed(PlayerEvent.BreakSpeed e) {
        if (e.getEntity() instanceof ServerPlayer p) e.setNewSpeed((float) (e.getNewSpeed() * (1 + MasteryServer.harvestBonus(p, e.getState().getBlock()))));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void harvest(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return;
        if (e.getState().getBlock() instanceof CropBlock crop && !crop.isMaxAge(e.getState())) return;
        var level = p.serverLevel(); var pos = e.getPos().immutable(); var state = e.getState();
        boolean placed = PlacedPlants.get(level).contains(level, pos);
        PENDING.put("harvest/" + level.dimension().location() + "/" + pos.asLong(), new Pending(p, state.getBlock(), "harvest", () -> {
            boolean broken = level.hasChunkAt(pos) && !level.getBlockState(pos).equals(state);
            if (broken) PlacedPlants.get(level).remove(level, pos);
            return broken && !placed;
        }));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !(e.getPlacedBlock().getBlock() instanceof CropBlock))
            PlacedPlants.get(p.serverLevel()).add(p.serverLevel(), e.getPos());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void breed(BabyEntitySpawnEvent e) {
        if (!(e.getCausedByPlayer() instanceof ServerPlayer p) || e.getChild() == null) return;
        var child = e.getChild(); var level = p.serverLevel();
        PENDING.put("breed/" + child.getUUID(), new Pending(p, e.getParentA().getType(), "breed",
                () -> level.getEntity(child.getUUID()) == child && child.isAlive()));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tame(AnimalTameEvent e) {
        if (!(e.getTamer() instanceof ServerPlayer p) || !(e.getAnimal() instanceof TamableAnimal animal)) return;
        PENDING.put("tame/" + animal.getUUID(), new Pending(p, animal.getType(), "tame", () -> animal.isTame() && animal.isOwnedBy(p)));
    }
    @SubscribeEvent public static void trade(TradeWithVillagerEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) MasteryServer.practice(p, e.getAbstractVillager().getType(), "trade");
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void interact(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return;
        var target = e.getTarget(); var held = p.getItemInHand(e.getHand());
        if (target instanceof Sheep sheep && !sheep.isSheared() && held.is(Items.SHEARS)) {
            PENDING.put("shear/" + target.getUUID(), new Pending(p, target.getType(), "shear", sheep::isSheared));
        } else if (target instanceof net.minecraft.world.entity.animal.SnowGolem golem && golem.hasPumpkin() && held.is(Items.SHEARS)) {
            PENDING.put("shear/" + target.getUUID(), new Pending(p, target.getType(), "shear", () -> !golem.hasPumpkin()));
        } else if (target instanceof net.minecraft.world.entity.animal.IronGolem golem && held.is(Items.IRON_INGOT)) {
            float health = golem.getHealth();
            PENDING.put("repair/" + target.getUUID(), new Pending(p, target.getType(), "repair", () -> golem.isAlive() && golem.getHealth() > health));
        } else if (target instanceof net.minecraft.world.entity.animal.Cow && !((AgeableMob) target).isBaby() && held.is(Items.BUCKET)) {
            int milk = p.getInventory().countItem(Items.MILK_BUCKET);
            PENDING.put("milk/" + target.getUUID(), new Pending(p, target.getType(), "milk", () -> p.getInventory().countItem(Items.MILK_BUCKET) > milk));
        }
        // Explicit pack overrides may opt a species into its own successful interaction.
        // Generic interactions are deliberately not counted: cancelled/no-op clicks cannot grant progress.
    }
    private MasteryEvents() {}
}
