package org.bmp.fieldguidemastery.gametest;

import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import org.bmp.fieldguidemastery.api.MasteryApi;
import org.bmp.fieldguidemastery.server.MasteryServer;
import java.util.UUID;

public class FabricTests implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void discoveryAndPractice(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var profile = new GameProfile(UUID.randomUUID(), "MasteryTest");
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(server, level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setInvulnerable(true);
        var cow = ResourceLocation.parse("entity:minecraft/cow");
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(MasteryApi.overall(player).total() > 0, "Guide catalog synced");
            FieldGuideProgressManager.getInstance().getProgress(player).unlock(player, cow, null, false);
            helper.assertTrue(MasteryServer.canPractice(player), "Survival practice allowed");
            for (int i = 0; i < 8; i++) MasteryServer.practice(player, EntityType.COW);
        });
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(MasteryApi.mod(player, "minecraft").known() > 0, "Discovery reflected in mod progress");
            var progress = MasteryApi.category(player, "mastery_test:pasture");
            helper.assertTrue(progress.known() == 1 && progress.total() == 2, "Deduplicated pack category");
            var half = server.getAdvancements().get(ResourceLocation.parse("mastery_test:pasture"));
            helper.assertTrue(player.getAdvancements().getOrStartProgress(half).isDone(), "Custom threshold criterion");
            MasteryServer.reload();
        });
        helper.runAfterDelay(25, () -> {
            var first = server.getAdvancements().get(ResourceLocation.parse("fieldguidemastery:first_mob"));
            helper.assertTrue(player.getAdvancements().getOrStartProgress(first).isDone(), "Native award retained");
            helper.assertTrue(MasteryServer.bonus(player, EntityType.COW.create(level), false) > 0, "Earned bonus retained");
            helper.succeed();
        });
    }
}
