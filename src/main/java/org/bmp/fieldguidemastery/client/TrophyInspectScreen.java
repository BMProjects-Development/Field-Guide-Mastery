package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.bmp.fieldguidemastery.network.EntryView;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class TrophyInspectScreen extends JournalScreen {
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
    private long lastTap, lastReaction, lastChime, lastDrag;
    private float catchAge = 1, previousYaw = -18;
    private MedalMotion.Catch lastCatch = MedalMotion.Catch.NONE;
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
        prepareJournal();
        w = JOURNAL_WIDTH; h = JOURNAL_HEIGHT; x = (width-w)/2; y = (height-h)/2;
        displayW = w / 2 - 4; detailX = displayW + 12; detailW = w - detailX - 18; centerX = (displayW + 12) / 2;
        turning = false; lastFrame = System.nanoTime();
        clearWidgets();
        addRenderableWidget(new InkButton(x+12, y+6, 51, 18, Component.translatable("mastery.inspect.back"), this::onClose));
        addRenderableWidget(new InkButton(x+w-28, y+6, 16, 16, Component.literal("×"), this::onClose));
        var card=addRenderableWidget(new InkButton(x+detailX,y+33,(detailW-4)/2,20,Component.translatable("mastery.inspect.card"),()->{ actions=false; rebuildWidgets(); }));
        card.selected=!actions;
        var toys=addRenderableWidget(new InkButton(x+detailX+(detailW+4)/2,y+33,(detailW-4)/2,20,Component.translatable("mastery.inspect.actions"),()->{ actions=true; rebuildWidgets(); }));
        toys.selected=actions;
        var help=addRenderableWidget(new InkButton(x+12,y+h-26,22,18,Component.literal("?"),()->{}));
        help.setTooltip(Tooltip.create(Component.translatable("mastery.inspect.controls").append("\n").append(Component.translatable("mastery.inspect.touch"))));
        if (!locked && ownerName.equals(TrophyMedal.localOwnerName()) && minecraft.player != null
                && MasteryClient.entries(minecraft.player.getUUID()).containsKey(entry.id())) {
            addRenderableWidget(new InkButton(x + detailX, y + h - 26, detailW, 18, Component.translatable("mastery.build.title"),
                    () -> BuildClient.request(org.bmp.fieldguidemastery.network.BuildAction.Action.OPEN, entry.id(), 0)));
        }
        if(!actions) return;
        var tricks=addRenderableWidget(new InkButton(x+detailX,y+155,detailW,18,Component.translatable("mastery.tricks.title"),()->minecraft.setScreen(new TrickScreen(this,entry))));
        tricks.active=!locked && minecraft.player!=null && MasteryClient.entries(minecraft.player.getUUID()).containsKey(entry.id());
        tricks.setTooltip(Tooltip.create(Component.translatable("mastery.tricks.intro")));
        addRenderableWidget(new InkButton(x+detailX,y+177,detailW,18,Component.translatable("mastery.coin.play_short"),()-> {
            if(coinSession.medal.isEmpty() && !locked && minecraft.player!=null && MasteryClient.entries(minecraft.player.getUUID()).containsKey(entry.id())) coinSession.medal=entry.id();
            minecraft.setScreen(new CoinGameScreen(this,coinSession,false));
        }));
        addRenderableWidget(new InkButton(x+detailX, y+107, detailW, 17, Component.translatable("mastery.inspect.reset"), () -> {
            motion.reset(); zoom=1; effects.clear(); catchAge=1; lastCatch=MedalMotion.Catch.NONE; lastTap=0;
        }));
        var flip=addRenderableWidget(new InkButton(x+detailX,y+63,detailW,18,Component.translatable("mastery.inspect.flip"),this::flip) {
            @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {}
        });
        flip.setTooltip(Tooltip.create(Component.translatable("mastery.inspect.flip_hint")));
        var toss=addRenderableWidget(new InkButton(x+detailX,y+85,detailW,18,Component.translatable("mastery.inspect.toss"),() -> {
            turning=false; lastTap=0; catchAge=1; motion.toss(); metalSound(1.1f);
        }) { @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {} });
        toss.setTooltip(Tooltip.create(Component.translatable("mastery.inspect.toss_hint")));
    }
    private boolean canvas(double mx, double my) { return mx >= x+8 && mx < x+displayW && my >= y+30 && my < y+h-37; }
    private float medalSize() { return Math.min(112,displayW-24)*zoom; }
    private float medalY() { return y+108-motion.lift()*Math.max(4,70-56*zoom)+motion.bob()*medalSize()/32; }
    private boolean head(double mx,double my) {
        float scale=Math.min(112,displayW-24)*zoom/32;
        return !locked && canvas(mx,my) && MedalPicking.head((float)(mx-x-centerX)/scale,(float)(my-medalY())/scale,motion.yaw(),motion.pitch(),motion.roll(),entry.plant());
    }
    private boolean medal(double mx,double my) {
        float scale=Math.min(112,displayW-24)*zoom/32;
        return MedalPicking.medal((float)(mx-x-centerX)/scale,(float)(my-medalY())/scale,motion.yaw(),motion.pitch(),motion.roll());
    }
    private void metalSound(float pitch) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_HIT,pitch,.18f)); }
    private void flip() { turning=false; lastTap=0; motion.flip(); metalSound(.95f); }
    private void react(double mx,double my) {
        motion.poke((float)(mx-x-centerX)/(medalSize()/2),-.65f,true);
        effects.burst((float)mx,(float)my,MasteryUi.medalColor(entry),entry.plant() && entry.milestone()==null);
        long now=System.nanoTime(); if(now-lastReaction<450_000_000L) return;
        lastReaction=now;
        if(activeVoice!=null) minecraft.getSoundManager().stop(activeVoice);
        activeVoice=SimpleSoundInstance.forUI(visuals.sound(entry),.95f+ minecraft.level.random.nextFloat()*.1f,.4f);
        minecraft.getSoundManager().play(activeVoice);
    }
    @Override protected boolean clickJournal(double mx, double my, int button) {
        if (button == 0 && canvas(mx, my)) {
            pressedHead=head(mx,my); pressedMedal=medal(mx,my); pressX=mx; pressY=my;
            if(pressedMedal && motion.airborne()) {
                lastCatch=motion.catchToss();
                if(lastCatch!=MedalMotion.Catch.NONE) {
                    turning=false; lastTap=0; catchAge=0;
                    boolean perfect=lastCatch==MedalMotion.Catch.PERFECT;
                    effects.ring(x+centerX,medalY(),MasteryUi.medalColor(entry),medalSize()*.42f,perfect);
                    if(perfect) chime(1.5f); else metalSound(1.2f);
                    return true;
                }
            }
            turning=true; dragged=false; lastDrag=System.nanoTime(); motion.grab(); return true;
        }
        return super.clickJournal(mx, my, button);
    }
    @Override protected boolean dragJournal(double mx, double my, int button, double dx, double dy) {
        if (button == 0 && turning) {
            dragged |= Math.hypot(mx-pressX,my-pressY)>4;
            if(dragged) {
                long now=System.nanoTime();
                lastTap=0; motion.drag((float)dx,(float)dy,(now-lastDrag)/1_000_000_000f); lastDrag=now;
            }
            return true;
        }
        return super.dragJournal(mx, my, button, dx, dy);
    }
    @Override protected boolean releaseJournal(double mx, double my, int button) {
        if (button == 0 && turning) {
            turning=false;
            motion.release(dragged && System.nanoTime()-lastDrag<120_000_000L);
            if(!dragged && Math.hypot(mx-pressX,my-pressY)<=4 && canvas(mx,my)) {
                long now=System.nanoTime();
                if(pressedMedal && now-lastTap<300_000_000L && Math.hypot(mx-lastTapX,my-lastTapY)<7) flip();
                else {
                    lastTap=pressedMedal?now:0; lastTapX=mx; lastTapY=my;
                    if(pressedHead) react(mx,my);
                    else if(pressedMedal) {
                        motion.poke((float)(mx-x-centerX)/(medalSize()/2),(float)(my-medalY())/(medalSize()/2),false);
                        effects.ring((float)mx,(float)my,MasteryUi.medalColor(entry),3,false);
                        metalSound(.9f+(float)(my-y)/h*.45f);
                    }
                }
            }
            return true;
        }
        return super.releaseJournal(mx, my, button);
    }
    @Override protected boolean scrollJournal(double mx, double my, double horizontal, double vertical) {
        if (canvas(mx, my)) { zoom = Math.clamp(zoom + (float)vertical * .08f, .75f, 1.18f); return true; }
        return super.scrollJournal(mx, my, horizontal, vertical);
    }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        long now = System.nanoTime(); float seconds=Math.clamp((now-lastFrame)/1_000_000_000f,0,.05f); lastFrame=now;
        boolean watching=!locked && canvas(mx,my) && !turning && !motion.airborne() && Math.cos(Math.toRadians(motion.yaw()))>.25;
        motion.lookAt((mx-x-centerX)/(medalSize()*.4f),(my-medalY())/(medalSize()*.4f),watching);
        motion.advance(seconds,turning); effects.advance(seconds); catchAge+=seconds;
        coinSession.advance(seconds);
        if(motion.takeLanding()) {
            metalSound(.8f);
            effects.ring(x+centerX,medalY()+medalSize()*.4f,MasteryUi.medalColor(entry),medalSize()*.25f,false);
        }
        if(motion.takeSpin()) {
            if(now-lastChime>600_000_000L) { chime(1.2f); lastChime=now; }
            effects.ring(x+centerX,medalY(),MasteryUi.medalColor(entry),medalSize()*.43f,true);
        }
        if(motion.airborne() || (turning && dragged && Math.abs(motion.yaw()-previousYaw)>seconds*100)) {
            var point=new Matrix4f().rotateX((float)Math.toRadians(motion.pitch())).rotateY((float)Math.toRadians(motion.yaw()))
                    .rotateZ((float)Math.toRadians(motion.roll())).transformPosition(new Vector3f(13,-6,3));
            effects.trail(x+centerX+point.x*medalSize()/32,medalY()+point.y*medalSize()/32,MasteryUi.medalColor(entry));
        }
        previousYaw=motion.yaw();
        MasteryUi.panel(g,x,y,w,h);
        MasteryUi.displayCase(g,x+12,y+30,displayW-12,h-65);
        MasteryUi.card(g,x+detailX-6,y+57,detailW+12,actions?71:140);
        if(actions) {
            MasteryUi.card(g,x+detailX-6,y+135,detailW+12,67);
            MasteryUi.text(g,Component.translatable("mastery.inspect.games"),x+detailX,y+142,detailW,MasteryUi.ACCENT);
        } else MasteryUi.divider(g,x+detailX,y+95,detailW);
        int inset=Math.round(motion.lift()*14), shadowAlpha=Math.round(18*(1-motion.lift()*.4f));
        for (int i = 0; i < 7; i++) g.fill(x+18+i*3+inset,y+h-53-i/2,x+displayW-18-i*3-inset,y+h-47+i/2,shadowAlpha<<24);
        int c = locked ? MasteryUi.MUTED : MasteryUi.medalColor(entry);
        String name = font.plainSubstrByWidth(entry.displayName().getString(), w-111);
        g.drawString(font,name,x+69,y+11,MasteryUi.INK,false);
        // Keep the model inside its display case even at maximum zoom and oblique angles.
        journalScissor(g,x+16,y+34,x+displayW-4,y+h-39);
        TrophyMedal.draw(g,visuals,entry,x+centerX,medalY(),medalSize(),motion.yaw(),motion.pitch(),
                locked ? 0 : motion.headX(),locked ? 0 : motion.headY(),locked,1,ownerName,locked?1:motion.headScale(),motion.roll(),
                locked?.15f:.3f+motion.glow()*.7f);
        effects.render(g);
        endJournalScissor(g);
        if(catchAge<.85f || canvas(mx,my)) {
            String hint=catchAge<.85f ? (lastCatch==MedalMotion.Catch.PERFECT ? "mastery.inspect.catch.perfect" : "mastery.inspect.catch.done")
                    : motion.airborne() ? "mastery.inspect.catch" : head(mx,my) ? "mastery.inspect.touch" : medal(mx,my) ? "mastery.inspect.rim" : "mastery.inspect.drag";
            g.drawCenteredString(font,Component.translatable(hint),x+centerX,y+h-47,catchAge<.85f?0xFFF0E3C5:0xFFB5AB96);
        }
        int tx = x+detailX, tw = detailW;
        if(!actions) {
        g.drawWordWrap(font,Component.translatable("mastery.tier",MasteryScreen.roman(entry.milestone() == null ? entry.tier() : entry.milestone().tier())),tx,y+61,tw,c);
        g.drawWordWrap(font,Component.translatable(locked ? "mastery.level.locked" : "mastery.inspect.earned"),tx,y+79,tw,MasteryUi.MUTED);
        if (entry.milestone() != null) {
            MasteryUi.paragraph(g, entry.collectionRequirement(), tx, y+102, tw, 5, MasteryUi.INK);
            MasteryUi.paragraph(g, MasteryUi.next(entry), tx, y+164, tw, 2, MasteryUi.MUTED);
        } else if (locked && MasteryClient.rules() != null) {
            g.drawWordWrap(font,Component.translatable(entry.plant() ? "mastery.level.require.plant" : "mastery.level.require.mob",
                    entry.boss() ? org.bmp.fieldguidemastery.progress.BossRules.required(entry.tier()) : MasteryClient.rules().required(entry.tier())),tx,y+102,tw,MasteryUi.INK);
        } else g.drawWordWrap(font,Component.translatable(entry.plant() ? "mastery.inspect.count.plant" : "mastery.inspect.count.mob",entry.actions()),tx,y+102,tw,MasteryUi.INK);
        if (!entry.plant() && entry.milestone() == null) {
            MasteryUi.bonuses(g,tx,y+151,tw,entry.attackBonus(),entry.defenceBonus());
        }
        }
        super.renderJournal(g,mx,my,dt);
    }
    @Override public boolean isPauseScreen() { return false; }
    private void chime(float pitch) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME,pitch,.23f)); }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt) {}
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void removed() {
        if(activeVoice!=null) minecraft.getSoundManager().stop(activeVoice);
        activeVoice=null; turning=false; super.removed();
    }
}
