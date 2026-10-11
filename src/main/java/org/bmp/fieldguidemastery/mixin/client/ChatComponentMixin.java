package org.bmp.fieldguidemastery.mixin.client;

import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Style;
import org.bmp.fieldguidemastery.client.TrophyChat;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.util.List;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    @Shadow @Final private List<GuiMessage.Line> trimmedMessages;
    @Shadow private int chatScrollbarPos;
    @Shadow public abstract int getLinesPerPage();
    @Shadow public abstract int getWidth();
    @Shadow public abstract double getScale();
    @Shadow private int getLineHeight() { throw new AssertionError(); }
    @Shadow private boolean isChatHidden() { throw new AssertionError(); }

    @Inject(method = "render", at = @At("RETURN"))
    private void mastery$drawPictures(GuiGraphics g, int ticks, int mx, int my, boolean focused, CallbackInfo ci) {
        if (!isChatHidden()) TrophyChat.render(g, trimmedMessages, chatScrollbarPos, getLinesPerPage(),
                getLineHeight(), getScale(), getWidth(), ticks, focused);
    }
    @Inject(method = "getClickedComponentStyleAt", at = @At("HEAD"), cancellable = true)
    private void mastery$pictureLink(double mx, double my, CallbackInfoReturnable<Style> cir) {
        if (isChatHidden()) return;
        Style style = TrophyChat.styleAt(mx, my, trimmedMessages, chatScrollbarPos, getLinesPerPage(), getLineHeight(), getScale(), getWidth());
        if (style != null) cir.setReturnValue(style);
    }
    @Inject(method = "clearMessages", at = @At("HEAD"))
    private void mastery$clearPictures(boolean history, CallbackInfo ci) { TrophyChat.clear(); }
}
