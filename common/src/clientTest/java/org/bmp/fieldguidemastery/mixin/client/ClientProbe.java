package org.bmp.fieldguidemastery.mixin.client;

import com.evandev.fieldguide.client.gui.screens.FieldGuideCategoryScreen;
import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.bmp.fieldguidemastery.client.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Opt-in test in an isolated game directory. Never included in a published jar. */
@Mixin(Minecraft.class)
abstract class ClientProbe {
    @Unique private int mastery$step, mastery$time, mastery$wait;
    @Unique private volatile int mastery$reload;
    @Unique private volatile Throwable mastery$error;
    @Unique private long mastery$earned;

    @Inject(method = "tick", at = @At("TAIL"))
    private void mastery$tick(CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        if (mastery$error != null) throw new AssertionError(mastery$error);
        if (++mastery$time > 3000) throw new AssertionError("Probe timeout " + mastery$step);
        if (mastery$wait-- > 0 || mc.getOverlay() != null) return;
        if (mastery$step == 0) {
            if (!(mc.screen instanceof TitleScreen)) return;
            String name = Boolean.getBoolean("mastery.upgrade") ? "upgrade-010" : "mastery-regression";
            mastery$step++;
            if (mc.getLevelSource().levelExists(name)) {
                mc.createWorldOpenFlows().openWorld(name, () -> { throw new AssertionError("Open failed"); });
            } else {
                var settings = new LevelSettings(name, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(1337L, false, false),
                        WorldPresets::createNormalWorldDimensions, mc.screen);
            }
            return;
        }
        if (mc.player == null || !MasteryClient.enabled()) return;
        var server = mc.getSingleplayerServer();
        if (mastery$step <= 3) {
            if (mastery$reload != mastery$step - 1) return;
            int round = mastery$step++;
            var uuid = mc.player.getUUID();
            server.execute(() -> {
                try {
                    var player = server.getPlayerList().getPlayer(uuid);
                    if (org.bmp.fieldguidemastery.Platform.loaded("fieldguide_overhaul")) {
                        var recipes = org.bmp.fieldguidemastery.api.MasteryApi.category(player, "fieldguidemastery:recipes");
                        var sites = org.bmp.fieldguidemastery.api.MasteryApi.category(player, "fieldguide_overhaul:landmarks");
                        System.out.println("MASTERY_PROBE recipes " + recipes + " sites " + sites);
                        if (recipes.total() == 0 || sites.total() == 0) throw new AssertionError("Missing integration scopes");
                    }
                    if (Boolean.getBoolean("mastery.upgrade")) {
                        var zombie = MasteryClient.entry("entity:minecraft/zombie");
                        if (zombie == null || zombie.actions() != 500 || zombie.tier() != 7)
                            throw new AssertionError("Lost v0.1.0 rank");
                        System.out.println("MASTERY_PROBE upgrade " + zombie.actions() + " actions, rank " + zombie.tier());
                    }
                    if (round == 1 && Boolean.getBoolean("mastery.quiet")) {
                        var rule = server.getGameRules().getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS);
                        boolean previous = rule.get();
                        rule.set(false, server);
                        try {
                            for (int i = 0; i < 5; i++) org.bmp.fieldguidemastery.server.MasteryServer.mobKilled(player);
                            var goal = server.getAdvancements().get(ResourceLocation.parse("fieldguidemastery:kills/5"));
                            if (!player.getAdvancements().getOrStartProgress(goal).isDone()) throw new AssertionError("Missing quiet goal");
                            System.out.println("MASTERY_PROBE quiet five-kill goal");
                        } finally { rule.set(previous, server); }
                    }
                    if (round == 1) {
                        var guide = FieldGuideProgressManager.getInstance().getProgress(player);
                        guide.unlock(player, ResourceLocation.parse("entity:minecraft/cow"), null, false);
                    }
                    var holder = server.getAdvancements().get(ResourceLocation.parse("fieldguidemastery:first_mob"));
                    var date = player.getAdvancements().getOrStartProgress(holder).getFirstProgressDate();
                    if (date == null || round > 1 && date.getEpochSecond() != mastery$earned)
                        throw new AssertionError("Lost native award on reload");
                    mastery$earned = date.getEpochSecond();
                    System.out.println("MASTERY_PROBE native award " + mastery$earned + " round " + round);
                    if (round <= 2) {
                        server.reloadResources(server.getPackRepository().getSelectedIds()).whenComplete((unused, failure) -> {
                            mastery$error = failure;
                            mastery$reload = round;
                        });
                    } else mastery$reload = round;
                } catch (Throwable ex) { mastery$error = ex; }
            });
            mastery$wait = 50;
            return;
        }
        if (mastery$reload < 3) return;
        if (mastery$step <= 9) {
            int scale = (mastery$step - 4) / 2 + 1;
            if (mastery$step > 4 && mastery$step % 2 == 0)
                net.minecraft.client.Screenshot.grab(mc.gameDirectory, "stats-" + (scale - 1) + ".png", mc.getMainRenderTarget(), message -> {});
            if (mastery$step % 2 == 0) {
                mc.options.guiScale().set(scale);
                mc.resizeDisplay();
                var book = new FieldGuideCategoryScreen();
                mc.setScreen(book);
                AbstractWidget tab = book.children().stream().filter(TrophyTabButton.class::isInstance)
                        .map(TrophyTabButton.class::cast).findFirst().orElseThrow();
                if (!tab.visible || tab.getX() < 0 || tab.getY() < 0 || tab.getX() + 24 > book.width || tab.getY() + 24 > book.height)
                    throw new AssertionError("Offscreen bookmark");
                for (var widget : book.children()) if (widget instanceof AbstractWidget other && tab != other && other.visible
                        && tab.getRectangle().intersection(other.getRectangle()) != null) throw new AssertionError("Overlap with " + other);
                System.out.println("MASTERY_PROBE book " + book.width + "x" + book.height + " scale " + scale + " widgets " + book.children().size());
            } else {
                net.minecraft.client.Screenshot.grab(mc.gameDirectory, "book-" + scale + ".png", mc.getMainRenderTarget(), message -> {});
                net.minecraft.client.gui.screens.Screen collection = new MasteryScreen("", mc.screen);
                mc.setScreen(collection);
                collection.children().stream().filter(TrophyTabButton.class::isInstance).map(net.minecraft.client.gui.components.AbstractButton.class::cast)
                        .findFirst().orElseThrow().onPress();
                if (mc.screen == collection) throw new AssertionError("No statistics page");
            }
            mastery$step++;
            mastery$wait = 16;
        } else if (mastery$step == 10) {
            mastery$step++;
            System.out.println("MASTERY_PROBE PASS");
            mc.level.disconnect();
            mc.disconnect();
            mc.stop();
        }
    }
}
