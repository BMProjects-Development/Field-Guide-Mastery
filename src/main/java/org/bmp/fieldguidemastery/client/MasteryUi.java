package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.api.GuideEntry;
import com.evandev.fieldguide.ModTags;
import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.entry.EntryResolver;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import org.bmp.fieldguidemastery.network.EntryView;
import java.util.*;

public final class MasteryUi {
    public static final int INK = 0xFF4E3929, MUTED = 0xFF8A785D, ACCENT = 0xFF94652F;
    public static final int PAPER = 0xFFF0E3C5, EDGE = 0xFFA58A5E;
    public static int tierColor(int tier) { return 0xFF000000 | org.bmp.fieldguidemastery.progress.TrophyTier.color(tier); }
    public static String percent(double amount) { return String.format(Locale.ROOT, "%.1f", amount * 100); }
    public static boolean studying(EntryView v) { return v != null && v.id().equals(MasteryClient.activeResearch()); }
    public static Component stage(EntryView v) {
        if (v == null || !v.discovered()) return Component.translatable("mastery.stage.scan");
        if (v.tier() > 0) return Component.translatable("mastery.tier", MasteryScreen.roman(v.tier()));
        if (studying(v)) return Component.translatable("mastery.stage.studying");
        return Component.translatable(v.actions() >= v.required() ? "mastery.stage.ready" : "mastery.stage.practice");
    }
    public static Component next(EntryView v) {
        if (v.tier() == 0 && !MasteryClient.researchMode()) return Component.translatable("mastery.level.classic");
        if (v.tier() == 0) return Component.translatable(v.plant() ? "mastery.practice.plant" : "mastery.practice.mob",
                v.actions(), v.required());
        if (v.nextThreshold() == 0) return Component.translatable(v.plant() ? "mastery.maximum.plant" : "mastery.maximum.mob", v.actions());
        return Component.translatable(v.plant() ? "mastery.remaining.plant" : "mastery.remaining.mob", Math.max(0, v.nextThreshold() - v.actions()),
                MasteryScreen.roman(v.tier() + 1));
    }
    public static List<Component> tooltip(EntryView v) {
        return tooltip(v, net.minecraft.client.gui.screens.Screen.hasShiftDown());
    }
    public static List<Component> tooltip(EntryView v, boolean expanded) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(v.nameKey()).withStyle(s -> s.withColor(tierColor(v.tier()) & 0xFFFFFF)));
        if (!expanded) return lines;
        lines.add(stage(v));
        lines.add(next(v));
        if (MasteryClient.rules() != null) lines.add(Component.translatable("mastery.levels.progress", v.tier(), MasteryClient.rules().levels()).withStyle(ChatFormatting.GRAY));
        if (!v.plant() && v.tier() > 0) {
            lines.add(Component.translatable("mastery.attack", percent(v.attackBonus())).withStyle(ChatFormatting.GREEN));
            lines.add(Component.translatable("mastery.defence", percent(v.defenceBonus())).withStyle(ChatFormatting.GREEN));
        }
        lines.add(Component.translatable("mastery.open_card").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }
    public static boolean supports(Object entry) {
        if (!MasteryClient.researchMode()) return false;
        if (MasteryClient.entry(entry) != null) return true;
        if (entry instanceof GuideEntry ge && (ge.virtual() || ge.structureData() != null
                || ge.hasVisualVariants() || ge.targetEntityType() != null)) return false;
        Object core = EntryResolver.resolveCoreEntry(entry);
        var id = ClientFieldGuideManager.getEntryId(entry);
        if (id == null || ClientFieldGuideManager.getInstance().isKillToUnlock(id)) return false;
        return core instanceof EntityType<?> type && type.getCategory() != MobCategory.MISC
                || core instanceof Block block && (block instanceof BushBlock || block.defaultBlockState().is(ModTags.Blocks.PLANTS));
    }
    public static FormattedText guideHint(Object entry, FormattedText original) {
        if (!supports(entry)) return original;
        EntryView v = MasteryClient.entry(entry);
        if (v != null && v.tier() > 0) return original;
        Component body = v == null ? Component.translatable("mastery.hint.scan")
                : studying(v) ? Component.translatable("mastery.hint.studying", Math.round(MasteryClient.researchProgress() * 100))
                : v.actions() >= v.required() ? Component.translatable("mastery.hint.ready")
                : Component.translatable("mastery.hint.practice", next(v));
        return stage(v).copy().append("\n\n").append(body);
    }
    private MasteryUi() {}
}

