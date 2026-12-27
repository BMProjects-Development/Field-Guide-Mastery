package org.bmp.fieldguidemastery.server;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.*;
import net.minecraft.server.level.ServerPlayer;
import java.util.Optional;

/** Only new crossings fire this criterion. Rebuilding the catalog never fires it. */
public final class StageTrigger extends SimpleCriterionTrigger<StageTrigger.Instance> {
    public static final StageTrigger INSTANCE = new StageTrigger();
    public record Instance(Optional<ContextAwarePredicate> player, String scope, int percent)
            implements SimpleCriterionTrigger.SimpleInstance {
        static final Codec<Instance> CODEC = RecordCodecBuilder.create(builder -> builder.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Codec.STRING.optionalFieldOf("scope", "overall").forGetter(Instance::scope),
                Codec.intRange(1, 100).fieldOf("percent").forGetter(Instance::percent)
        ).apply(builder, Instance::new));
    }
    @Override public Codec<Instance> codec() { return Instance.CODEC; }
    void crossed(ServerPlayer player, String scope, int percent) {
        trigger(player, criterion -> criterion.scope.equals(scope) && criterion.percent == percent);
    }
    private StageTrigger() {}
}
