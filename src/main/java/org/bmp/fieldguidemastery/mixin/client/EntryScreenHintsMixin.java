package org.bmp.fieldguidemastery.mixin.client;

import com.evandev.fieldguide.client.gui.screens.FieldGuideEntryScreen;
import net.minecraft.network.chat.FormattedText;
import org.bmp.fieldguidemastery.client.MasteryUi;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = FieldGuideEntryScreen.class, remap = false)
public abstract class EntryScreenHintsMixin {
    @Shadow @Final private Object entry;

    @ModifyArg(method = "render", at = @At(value = "INVOKE", ordinal = 0, target =
        "Lcom/evandev/fieldguide/client/gui/util/GuiCompat;textWithWordWrap(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/FormattedText;IIII)V"), index = 2)
    private FormattedText mastery$researchHint(FormattedText original) {
        return MasteryUi.guideHint(entry, original);
    }
}

