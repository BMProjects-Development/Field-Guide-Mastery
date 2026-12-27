package org.bmp.fieldguidemastery.gametest;

import com.evandev.fieldguide.config.ServerConfig;
import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import org.bmp.fieldguidemastery.config.MasteryConfig;
import org.bmp.fieldguidemastery.progress.PlayerProgress;
import org.bmp.fieldguidemastery.progress.ProgressStore;
import org.bmp.fieldguidemastery.server.MasteryServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;

@GameTestHolder("fieldguidemastery")
@PrefixGameTestTemplate(false)
public final class MasteryGameTests {
    private static final String COW = "entity:minecraft/cow";
    private static final String ORE = "block:minecraft/diamond_ore";

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void passiveKillsAreAuthoritative(GameTestHelper helper) {
        ServerPlayer first = player(helper);
        ServerPlayer second = player(helper);
        helper.runAfterDelay(6, () -> {
            unlock(first, COW);
            unlock(second, COW);
            for (int i = 0; i < 8; i++) killCow(helper, first, true);
            killCow(helper, first, false);
            first.setGameMode(GameType.CREATIVE);
            killCow(helper, first, true);
            first.setGameMode(GameType.SURVIVAL);
        });
        helper.runAfterDelay(15, () -> {
            var pasture = org.bmp.fieldguidemastery.api.MasteryApi.category(first, "mastery_test:pasture");
            helper.assertTrue(pasture.total() == 2 && pasture.known() == 1, "Pack category membership");
            var half = first.getServer().getAdvancements().get(ResourceLocation.parse("mastery_test:pasture"));
            helper.assertTrue(first.getAdvancements().getOrStartProgress(half).isDone(), "Custom threshold criterion");
            var cow = EntityType.COW.create(helper.getLevel());
            helper.assertTrue(MasteryServer.bonus(first, cow, false) > 0, "The attacking player's rank applies to cows");
            helper.assertTrue(MasteryServer.bonus(first, cow, true) == 0, "Passive mobs have no defence bonus by default");
            helper.assertTrue(MasteryServer.bonus(second, cow, false) == 0, "Players do not share bonuses");
            var progress = flush(first);
            helper.assertTrue(progress.entries.get(COW).actions == 8, "Only the eight valid player kills count");
            helper.assertTrue(progress.entries.get(COW).earnedTier == 2, "Eight kills earn rank II on a fresh world");
            helper.assertTrue(flush(second).entries.get(COW).actions == 0, "Discovering the entry does not create actions");
            MasteryServer.join(first);
            MasteryServer.reload();
        });
        helper.runAfterDelay(25, () -> {
            var cow = EntityType.COW.create(helper.getLevel());
            helper.assertTrue(MasteryServer.bonus(first, cow, false) > 0, "Reload and rejoin restore earned bonuses");
            helper.assertTrue(flush(first).entries.get(COW).actions == 8, "Reload does not award extra actions");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void onlyValidOreHarvestsCount(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(0, 1, 0));
        var level = helper.getLevel();
        var ore = Blocks.DIAMOND_ORE.defaultBlockState();
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(GuideCatalog.containsTarget(Blocks.DIAMOND_ORE), "Custom Field Guide category indexes vanilla ore");
            unlock(player, ORE);
            level.setBlockAndUpdate(pos, ore);
            helper.assertTrue(player.gameMode.destroyBlock(pos), "The player can break ore barehanded");
        });
        helper.runAfterDelay(10, () -> {
            var before = BlockSnapshot.create(level.dimension(), level, pos);
            level.setBlockAndUpdate(pos, ore);
            NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(before, ore, player));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            helper.assertTrue(player.gameMode.destroyBlock(pos), "The player can remove placed ore");
        });
        helper.runAfterDelay(14, () -> {
            level.setBlockAndUpdate(pos, ore);
            helper.assertTrue(player.gameMode.destroyBlock(pos), "The player can harvest natural ore");
        });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(flush(player).entries.get(ORE).actions == 1, "Placed ore and wrong tools grant no actions");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "rules", timeoutTicks = 80)
    public static void categoryTagAndEntryRulesCompose(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var original = MasteryConfig.ENTRY_RULES.get();
        helper.runAfterDelay(5, () -> {
            MasteryConfig.ENTRY_RULES.set(List.of(
                    "entity:minecraft/sheep enabled=true ranks=2,4",
                    "#entity:mastery_test:subjects attack=0,0.17",
                    "category:mastery_test:rules enabled=false attack=0,0.07",
                    "entity:minecraft/sheep attack=NaN"
            ));
            MasteryServer.reload();
        });
        helper.runAfterDelay(11, () -> {
            unlock(player, "entity:minecraft/sheep");
            unlock(player, "entity:minecraft/rabbit");
            for (int i = 0; i < 4; i++) {
                MasteryServer.practice(player, EntityType.SHEEP);
                MasteryServer.practice(player, EntityType.RABBIT);
            }
            var sheep = EntityType.SHEEP.create(helper.getLevel());
            helper.assertTrue(Math.abs(MasteryServer.bonus(player, sheep, false) - .17) < 1e-9,
                    "The exact rule enables a disabled species, the tag overrides its bonus, and malformed values are ignored");
            var saved = flush(player);
            helper.assertTrue(saved.entries.get("entity:minecraft/sheep").earnedTier == 2, "The exact threshold takes precedence");
            helper.assertTrue(!saved.entries.containsKey("entity:minecraft/rabbit"), "The category exclusion applies to its other entries");
            MasteryConfig.ENTRY_RULES.set(original);
            MasteryServer.reload();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void legacyDiscoveriesDoNotReplayConfiguredRewards(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        String fox = "entity:minecraft/fox";
        var id = ResourceLocation.parse(fox);
        var config = ServerConfig.getLocal();
        var commands = new java.util.HashMap<>(config.entryScanCommands);
        helper.runAfterDelay(7, () -> {
            MasteryServer.leave(player);
            var directory = player.serverLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("fieldguidemastery");
            try {
                Files.createDirectories(directory);
                Files.writeString(directory.resolve(player.getUUID() + ".json"),
                        "{\"entries\":{\"entity:minecraft/fox\":{\"discovered\":true,\"actions\":8}}}");
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            config.entryScanCommands.put(fox, List.of("experience add @s 7 points"));
            MasteryServer.join(player);
        });
        helper.runAfterDelay(17, () -> {
            config.entryScanCommands.clear();
            config.entryScanCommands.putAll(commands);
            var guide = FieldGuideProgressManager.getInstance().getProgress(player);
            helper.assertTrue(guide.isUnlocked(id), "Migrated discovery is visible in Field Guide");
            helper.assertTrue(player.totalExperience == 0, "Migrating an entry never replays the configured reward");
            var progress = flush(player).entries.get(fox);
            helper.assertTrue(progress.actions == 8 && progress.earnedTier == 2, "Old actions and their derived mastery are retained");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void respawnDimensionChangeAndReconnectKeepRanks(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var server = player.serverLevel().getServer();
        helper.runAfterDelay(7, () -> {
            unlock(player, COW);
            for (int i = 0; i < 8; i++) MasteryServer.practice(player, EntityType.COW);
            player.setInvulnerable(false);
            player.kill();
            helper.assertTrue(!player.isAlive(), "The player really died");
            var respawned = server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
            var target = EntityType.COW.create(helper.getLevel());
            helper.assertTrue(MasteryServer.bonus(respawned, target, false) > 0, "Respawning keeps the player bonus");
            var nether = server.getLevel(Level.NETHER);
            respawned.teleportTo(nether, 0.5, 80, 0.5, 0, 0);
            helper.assertTrue(respawned.serverLevel() == nether, "The player changed dimension");
            helper.assertTrue(MasteryServer.bonus(respawned, target, false) > 0, "Changing dimension keeps the player bonus");
            server.getPlayerList().remove(respawned);
            player(helper, player.getGameProfile());
        });
        helper.runAfterDelay(23, () -> {
            var rejoined = server.getPlayerList().getPlayer(player.getUUID());
            helper.assertTrue(rejoined != null && rejoined != player, "A new player instance rejoined with the same UUID");
            helper.assertTrue(flush(rejoined).entries.get(COW).actions == 8, "Reconnection restores the same count");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void fakePlayersRequireOptInAndNativeDiscovery(GameTestHelper helper) {
        var profile = new GameProfile(UUID.randomUUID(), "automation-test");
        var fake = FakePlayerFactory.get(helper.getLevel(), profile);
        var guide = FieldGuideProgressManager.getInstance();
        helper.runAfterDelay(10, () -> {
            guide.onPlayerJoin(fake);
            unlock(fake, COW);
            MasteryServer.practice(fake, EntityType.COW);
            helper.assertTrue(flush(fake).entries.isEmpty(), "A default FakePlayer cannot gain progress even if the entry is known");
            MasteryConfig.ALLOW_FAKE_PLAYERS.set(true);
            try {
                MasteryServer.practice(fake, EntityType.SHEEP);
                MasteryServer.practice(fake, EntityType.COW);
                var saved = flush(fake);
                helper.assertTrue(saved.entries.get(COW).actions == 1, "An opt-in FakePlayer can practice a known entry");
                helper.assertTrue(!saved.entries.containsKey("entity:minecraft/sheep"), "Opt-in does not bypass native discovery");
            } finally {
                MasteryConfig.ALLOW_FAKE_PLAYERS.set(false);
                guide.onPlayerDisconnect(fake);
            }
            helper.succeed();
        });
    }

    private static void unlock(ServerPlayer player, String id) {
        FieldGuideProgressManager.getInstance().getProgress(player).unlock(player, ResourceLocation.parse(id), null, false);
    }

    private static void killCow(GameTestHelper helper, ServerPlayer player, boolean credited) {
        var cow = helper.spawn(EntityType.COW, 0, 2, 0);
        var source = credited ? cow.damageSources().playerAttack(player) : cow.damageSources().magic();
        cow.hurt(source, 100);
        if (credited) NeoForge.EVENT_BUS.post(new LivingDeathEvent(cow, source));
    }

    private static PlayerProgress flush(ServerPlayer player) {
        MasteryServer.leave(player);
        var root = player.serverLevel().getServer().getWorldPath(LevelResource.ROOT);
        return new ProgressStore(root.resolve("fieldguidemastery")).get(player.getUUID());
    }

    private static ServerPlayer player(GameTestHelper helper) {
        UUID uuid = UUID.randomUUID();
        var profile = new GameProfile(uuid, "test-" + uuid.toString().substring(0, 8));
        return player(helper, profile);
    }

    private static ServerPlayer player(GameTestHelper helper, GameProfile profile) {
        var level = helper.getLevel();
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setInvulnerable(true);
        return player;
    }
}
