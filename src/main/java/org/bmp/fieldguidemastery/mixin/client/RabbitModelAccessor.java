package org.bmp.fieldguidemastery.mixin.client;

import net.minecraft.client.model.RabbitModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RabbitModel.class)
public interface RabbitModelAccessor {
    @Accessor("head") ModelPart mastery$head();
    @Accessor("leftEar") ModelPart mastery$leftEar();
    @Accessor("rightEar") ModelPart mastery$rightEar();
    @Accessor("nose") ModelPart mastery$nose();
}
