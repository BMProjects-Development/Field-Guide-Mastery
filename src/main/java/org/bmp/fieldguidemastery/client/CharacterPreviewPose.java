package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.world.entity.LivingEntity;
import java.util.*;

/** Preview-only pose; all shared renderer bones are restored after drawing. */
public final class CharacterPreviewPose {
    private static boolean active;
    private static float sitting;
    private static final Map<ModelPart, PartPose> SAVED = new IdentityHashMap<>();
    public static void begin(float weight) { active = true; sitting = weight; }
    public static void apply(PlayerModel<?> m, LivingEntity entity) {
        if (!active || entity != Minecraft.getInstance().player) return;
        for (ModelPart part : List.of(m.head, m.hat, m.body, m.jacket, m.leftArm, m.rightArm, m.leftSleeve,
                m.rightSleeve, m.leftLeg, m.rightLeg, m.leftPants, m.rightPants)) SAVED.putIfAbsent(part, part.storePose());
        m.body.xRot = .10f * sitting;
        m.leftLeg.xRot = m.rightLeg.xRot = -1.48f * sitting;
        m.leftLeg.yRot = -.6f * sitting; m.rightLeg.yRot = .6f * sitting;
        m.leftLeg.zRot = -.82f * sitting; m.rightLeg.zRot = .82f * sitting;
        m.leftArm.xRot = m.rightArm.xRot = -1.0f * sitting;
        m.leftArm.yRot = -.25f * sitting; m.rightArm.yRot = .25f * sitting;
        m.leftArm.zRot = -.3f * sitting; m.rightArm.zRot = .3f * sitting;
        m.jacket.copyFrom(m.body); m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm);
        m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg);
    }
    public static void end() {
        SAVED.forEach(ModelPart::loadPose); SAVED.clear(); active = false;
    }
    private CharacterPreviewPose() {}
}
