package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.TrickState;

/** Inspection pages share their owner's state even while a style acknowledgement arrives. */
abstract class TrickCompanionScreen extends JournalScreen {
    protected final Screen back;
    protected final TrickScreen owner;
    protected TrickCompanionScreen(Component title,Screen back,TrickScreen owner) { super(title); this.back=back; this.owner=owner; }
    final void accept(TrickState packet) { owner.update(packet); stateChanged(); }
    protected void stateChanged() {}
    @Override public void onClose() { minecraft.setScreen(back); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(net.minecraft.client.gui.GuiGraphics g,int mx,int my,float dt) {}
    protected static net.minecraft.network.chat.MutableComponent tr(String key,Object... args) { return Component.translatable("mastery.tricks."+key,args); }
    @Override public void tick() { boolean pending=owner.waiting(); owner.pollRequestTimeout(); if(pending!=owner.waiting()) stateChanged(); }
}
