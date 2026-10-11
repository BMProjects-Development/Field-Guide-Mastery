package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.bmp.fieldguidemastery.network.EntryView;

public final class TrophyInspectScreen extends Screen {
    private final EntryView entry;
    private final boolean locked;
    private final Screen parent;
    private final String ownerName;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final MedalMotion motion = new MedalMotion();
    private final TrophyToyEffects effects = new TrophyToyEffects();
    private int x, y, w, h, displayW, detailX, detailW, centerX;
    private float zoom = 1;
    private boolean turning;
    private boolean dragged, pressedHead, pressedMedal;
    private double pressX, pressY, lastTapX, lastTapY;
    private long lastTap, lastReaction;
    private float reactionAge = 1;
    private SoundInstance activeVoice;
    private long lastFrame;
    private final CoinSession coinSession = new CoinSession();
    private boolean actions;
    public CoinSession coinSession() { return coinSession; }
    public TrophyInspectScreen(EntryView entry, boolean locked, Screen parent) {
        this(entry, locked, parent, TrophyMedal.localOwnerName());
    }
    public TrophyInspectScreen(EntryView entry, boolean locked, Screen parent, String ownerName) {
        super(Component.translatable("mastery.inspect")); this.entry = entry; this.locked = locked; this.parent = parent;
        this.ownerName = ownerName;
    }
    @Override protected void init() {
        w = Math.min(420, width - 12); h = Math.min(260, height - 12); x = (width-w)/2; y = (height-h)/2;
        displayW = Math.min(180, w / 2 - 6); detailX = displayW + 14; detailW = w - detailX - 12; centerX = (displayW + 8) / 2;
        turning = false; lastFrame = System.nanoTime();
        clearWidgets();
        addRenderableWidget(new InkButton(x+8, y+7, 51, 17, Component.translatable("mastery.inspect.back"), this::onClose));
        addRenderableWidget(new InkButton(x+w-23, y+7, 16, 16, Component.literal("×"), this::onClose));
        var card=addRenderableWidget(new InkButton(x+detailX,y+33,(detailW-4)/2,20,Component.translatable("mastery.inspect.card"),()->{ actions=false; rebuildWidgets(); }));
        card.selected=!actions;
        var toys=addRenderableWidget(new InkButton(x+detailX+(detailW+4)/2,y+33,(detailW-4)/2,20,Component.translatable("mastery.inspect.actions"),()->{ actions=true; rebuildWidgets(); }));
        toys.selected=actions;
        if (actions) addRenderableWidget(new InkButton(x+detailX,y+h-43,detailW,22,Component.translatable("mastery.coin.play_short"),()-> {
            if(coinSession.medal.isEmpty() && !locked && minecraft.player!=null && MasteryClient.entries(minecraft.player.getUUID()).containsKey(entry.id())) coinSession.medal=entry.id();
            minecraft.setScreen(new CoinGameScreen(this,coinSession,false));
        }));
        var help=addRenderableWidget(new InkButton(x+12,y+h-27,22,18,Component.literal("?"),()->{}));
        help.setTooltip(Tooltip.create(Component.translatable("mastery.inspect.controls").append("\n").append(Component.translatable("mastery.inspect.touch"))));
        if(!actions) return;
        addRenderableWidget(new InkButton(x+detailX, y+145, detailW, 17, Component.translatable("mastery.inspect.reset"), () -> {
            motion.reset(); zoom=1; effects.clear(); reactionAge=1; lastTap=0;
        }));
        var flip=addRenderableWidget(new InkButton(x+detailX,y+63,detailW,17,Component.translatable("mastery.inspect.flip"),this::flip) {
            @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {}
        });
        flip.setTooltip(Tooltip.create(Component.translatable("mastery.inspect.flip_hint")));
        var toss=addRenderableWidget(new InkButton(x+detailX,y+104,detailW,17,Component.translatable("mastery.inspect.toss"),() -> {
            turning=false; lastTap=0; motion.toss(); metalSound(1.1f);
        }) { @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {} });
        toss.setTooltip(Tooltip.create(Component.translatable("mastery.inspect.toss_hint")));
    }
    private boolean canvas(double mx, double my) { return mx >= x+8 && mx < x+displayW && my >= y+30 && my < y+h-37; }
    private float medalY() { return y+108-motion.lift()*Math.max(4,70-56*zoom); }
    private boolean head(double mx,double my) {
        float scale=Math.min(112,displayW-24)*zoom/32;
        return !locked && canvas(mx,my) && MedalPicking.head((float)(mx-x-centerX)/scale,(float)(my-medalY())/scale,motion.yaw(),motion.pitch(),entry.plant());
    }
    private boolean medal(double mx,double my) {
        float scale=Math.min(112,displayW-24)*zoom/32;
        return MedalPicking.medal((float)(mx-x-centerX)/scale,(float)(my-medalY())/scale,motion.yaw(),motion.pitch());
    }
    private void metalSound(float pitch) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_HIT,pitch,.18f)); }
    private void flip() { turning=false; lastTap=0; motion.flip(); metalSound(.95f); }
    private void react(double mx,double my) {
        long now=System.nanoTime(); if(now-lastReaction<450_000_000L) return;
        lastReaction=now; reactionAge=0; motion.nudge();
        if(activeVoice!=null) minecraft.getSoundManager().stop(activeVoice);
        activeVoice=SimpleSoundInstance.forUI(visuals.sound(entry),.95f+ minecraft.level.random.nextFloat()*.1f,.4f);
        minecraft.getSoundManager().play(activeVoice);
        effects.burst((float)mx,(float)my,MasteryUi.tierColor(entry.tier()),entry.plant());
    }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && canvas(mx, my)) {
            pressedHead=head(mx,my); pressedMedal=medal(mx,my); pressX=mx; pressY=my;
            turning=true; dragged=false; motion.grab(); return true;
        }
        return super.mouseClicked(mx, my, button);
    }
    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (button == 0 && turning) {
            dragged |= Math.hypot(mx-pressX,my-pressY)>4;
            if(dragged) { lastTap=0; motion.drag((float)dx,(float)dy); }
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }
    @Override public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0 && turning) {
            turning=false;
            if(!dragged && Math.hypot(mx-pressX,my-pressY)<=4 && canvas(mx,my)) {
                long now=System.nanoTime();
                if(pressedMedal && now-lastTap<300_000_000L && Math.hypot(mx-lastTapX,my-lastTapY)<7) flip();
                else {
                    lastTap=pressedMedal?now:0; lastTapX=mx; lastTapY=my;
                    if(pressedHead) react(mx,my);
                }
            }
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }
    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (canvas(mx, my)) { zoom = Math.clamp(zoom + (float)vertical * .08f, .75f, 1.18f); return true; }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        long now = System.nanoTime(); float seconds=Math.clamp((now-lastFrame)/1_000_000_000f,0,.05f); lastFrame=now;
        motion.advance(seconds,turning); effects.advance(seconds); reactionAge+=seconds;
        coinSession.advance(seconds);
        if(motion.takeLanding()) {
            metalSound(.8f);
            effects.burst(x+centerX,y+146,MasteryUi.tierColor(entry.tier()),false);
        }
        MasteryUi.panel(g,x,y,w,h);
        g.fill(x+7,y+30,x+displayW,y+h-35,0xFF302D29);
        int inset=Math.round(motion.lift()*14), shadowAlpha=Math.round(18*(1-motion.lift()*.4f));
        for (int i = 0; i < 7; i++) g.fill(x+18+i*3+inset,y+h-53-i/2,x+displayW-18-i*3-inset,y+h-47+i/2,shadowAlpha<<24);
        int c = locked ? MasteryUi.MUTED : MasteryUi.tierColor(entry.tier());
        String name = font.plainSubstrByWidth(entry.displayName().getString(), w-106);
        g.drawString(font,name,x+64,y+11,MasteryUi.INK,false);
        // Keep the model inside its display case even at maximum zoom and oblique angles.
        g.enableScissor(x+8,y+31,x+displayW-1,y+h-36);
        float pulse=reactionAge<.65f?1+.12f*(float)Math.exp(-reactionAge*8)*(float)Math.sin(reactionAge*18):1;
        TrophyMedal.draw(g,visuals,entry,x+centerX,medalY(),Math.min(112,displayW-24)*zoom,motion.yaw(),motion.pitch(),
                locked ? 0 : motion.headX(),locked ? 0 : motion.headY(),locked,1,ownerName,pulse);
        effects.render(g);
        g.disableScissor();
        if(!locked && canvas(mx,my)) g.drawCenteredString(font,Component.translatable("mastery.inspect.touch"),x+centerX,y+h-47,
                head(mx,my)?0xFFF0E3C5:0xFFB5AB96);
        int tx = x+detailX, tw = detailW;
        if(!actions) {
        g.drawWordWrap(font,Component.translatable("mastery.tier",MasteryScreen.roman(entry.tier())),tx,y+61,tw,c);
        g.drawWordWrap(font,Component.translatable(locked ? "mastery.level.locked" : "mastery.inspect.earned"),tx,y+79,tw,MasteryUi.MUTED);
        if (entry.milestone() != null) {
            MasteryUi.paragraph(g, Component.translatable("mastery.medal.requirement", entry.milestone().count(), MasteryScreen.roman(entry.milestone().tier())), tx, y+102, tw, 3, MasteryUi.INK);
            MasteryUi.paragraph(g, MasteryUi.next(entry), tx, y+143, tw, 2, MasteryUi.MUTED);
        } else if (locked && MasteryClient.rules() != null) {
            g.drawWordWrap(font,Component.translatable(entry.plant() ? "mastery.level.require.plant" : "mastery.level.require.mob",
                    MasteryClient.rules().required(entry.tier())),tx,y+102,tw,MasteryUi.INK);
        } else g.drawWordWrap(font,Component.translatable(entry.plant() ? "mastery.inspect.count.plant" : "mastery.inspect.count.mob",entry.actions()),tx,y+102,tw,MasteryUi.INK);
        if (!entry.plant()) {
            MasteryUi.paragraph(g,Component.translatable("mastery.bonuses",MasteryUi.percent(entry.attackBonus()),MasteryUi.percent(entry.defenceBonus())),tx,y+138,tw,2,MasteryUi.ACCENT);
        }
        }
        super.render(g,mx,my,dt);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt) {}
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void removed() {
        if(activeVoice!=null) minecraft.getSoundManager().stop(activeVoice);
        activeVoice=null; turning=false; super.removed();
    }
}
