package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.bmp.fieldguidemastery.game.*;
import org.bmp.fieldguidemastery.network.*;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/** A short game within inspection; the medal is a skin, and the normalized playfield is always identical. */
public final class TrickScreen extends JournalScreen {
    private final Screen parent;
    private final EntryView medal;
    private final UUID screen;
    private final TrophyVisuals visuals=new TrophyVisuals();
    private final TrophyToyEffects effects=new TrophyToyEffects();
    private TrickRun.Mode mode=TrickRun.Mode.BALANCE;
    private TrickState state;
    private TrickRun run;
    private final byte[] replay=new byte[TrickRun.MAX_REPLAY];
    private int x,y,w,h,boardW,detailX,detailW,friend;
    private boolean waiting, submitting, down, click, toss, connected;
    private long lastFrame, requestTime;
    private double accumulator;
    private String notice="";
    private InkButton start,style,invite,player;
    private InkButton guide,rules;
    private final List<InkButton> tabs=new ArrayList<>();
    public TrickScreen(Screen parent,EntryView medal) { this(parent,medal,UUID.randomUUID()); connected=false; }
    public TrickScreen(Screen parent,EntryView medal,UUID screen) {
        super(Component.translatable("mastery.tricks.title")); this.parent=parent; this.medal=medal; this.screen=screen;
        connected=true;
    }
    private static Component tr(String key,Object... args) { return Component.translatable("mastery.tricks."+key,args); }
    private String modeKey() { return mode.name().toLowerCase(Locale.ROOT); }
    public EntryView medal() { return medal; }
    public TrickState state() { return state; }
    public boolean waiting() { return waiting||submitting; }
    public void pollRequestTimeout() {
        if(waiting && System.nanoTime()-requestTime>10_000_000_000L) {
            waiting=submitting=false; notice="mastery.tricks.timeout";
            if(run!=null && run.finished()) run=null;
            refreshWidgets();
        }
    }
    @Override protected void init() {
        prepareJournal();
        w=JOURNAL_WIDTH; h=JOURNAL_HEIGHT; x=(width-w)/2; y=(height-h)/2;
        boardW=(w-32)/2; detailX=x+boardW+24; detailW=x+w-18-detailX;
        lastFrame=System.nanoTime(); down=click=toss=false; tabs.clear();
        guide=addRenderableWidget(new InkButton(x+w-154,y+6,48,18,tr("guide.short"),()->minecraft.setScreen(new TrickGuideScreen(this,this,mode,medal))));
        guide.setTooltip(Tooltip.create(tr("guide.open")));
        rules=addRenderableWidget(new InkButton(x+w-103,y+6,48,18,tr("rules.short"),()->minecraft.setScreen(new TrickRulesScreen(this,this,mode))));
        rules.setTooltip(Tooltip.create(tr("rules.title")));
        for(var m:TrickRun.Mode.values()) {
            int i=m.ordinal(),tabW=(w-34)/3;
            InkButton button=addRenderableWidget(new InkButton(x+12+i*(tabW+5),y+33,tabW,19,
                    tr("mode."+m.name().toLowerCase(Locale.ROOT)),()->select(m)));
            tabs.add(button);
        }
        addRenderableWidget(new InkButton(x+12,y+h-26,54,18,Component.translatable("mastery.inspect.back"),this::onClose));
        start=addRenderableWidget(new InkButton(x+70,y+h-26,Math.max(74,boardW-58),18,tr("start"),this::start));
        style=addRenderableWidget(new InkButton(detailX-6,y+h-26,detailW+12,18,tr("effects.title"),()->minecraft.setScreen(new TrickEffectsScreen(this))));
        style.setTooltip(Tooltip.create(tr("cosmetic_hint")));
        player=addRenderableWidget(new InkButton(detailX,y+h-80,detailW,18,Component.empty(),()-> { friend++; refreshWidgets(); }));
        invite=addRenderableWidget(new InkButton(detailX,y+h-57,detailW,18,tr("challenge"),this::invite));
        if(!connected) { connected=true; request(TrickAction.Action.OPEN,CoinAction.NONE,0,new byte[0]); }
        refreshWidgets();
    }
    public void update(TrickState packet) {
        if(!packet.screen().equals(screen)) return;
        state=packet; mode=packet.mode(); waiting=false; submitting=false; notice=packet.notice();
        if(packet.phase()==TrickState.Phase.READY) {
            run=new TrickRun(mode); accumulator=0; lastFrame=System.nanoTime(); effects.clear(); down=click=toss=false;
        } else if(packet.phase()==TrickState.Phase.LOBBY) run=null;
        refreshWidgets();
    }
    private void request(TrickAction.Action action,UUID target,int cosmetic,byte[] data) {
        TrickClient.send(new TrickAction(action,screen,target,medal.id(),mode,cosmetic,data));
        if(action!=TrickAction.Action.CANCEL && action!=TrickAction.Action.INVITE) {
            waiting=true; requestTime=System.nanoTime();
        }
    }
    private UUID challenge() { return state==null ? CoinAction.NONE : state.challenge(); }
    private boolean running() { return run!=null && !run.finished(); }
    private void start() {
        if(waiting || submitting || running()) return;
        notice=""; request(TrickAction.Action.START,challenge(),0,new byte[0]); refreshWidgets();
    }
    private void select(TrickRun.Mode selected) {
        if(running() || waiting || submitting) return;
        mode=selected; run=null; state=null;
        request(TrickAction.Action.OPEN,CoinAction.NONE,0,new byte[0]); refreshWidgets();
    }
    public void chooseEffect(int effect) {
        if(state==null || waiting || running() || submitting) return;
        if(!TrickCosmetics.unlocked(effect,state.unlocked())) return;
        request(TrickAction.Action.STYLE,challenge(),effect,new byte[0]); refreshWidgets();
    }
    private void invite() {
        if(state==null || state.result()==null || state.players().isEmpty()) return;
        request(TrickAction.Action.INVITE,state.players().get(friend%state.players().size()).id(),0,new byte[0]);
    }
    private void refreshWidgets() {
        if(start==null) return;
        boolean idle=!running()&&!waiting&&!submitting;
        start.active=idle && state!=null && state.medal()!=null;
        start.setMessage(tr(waiting||submitting?"waiting":run!=null&&run.finished()||state!=null&&state.phase()==TrickState.Phase.RESULT?"retry":"start"));
        guide.active=rules.active=idle;
        style.active=idle && state!=null;
        style.setMessage(tr("effects.open",TrickCosmetics.unlockedCount(state==null?0:state.unlocked()),TrickCosmetics.COUNT));
        for(int i=0;i<tabs.size();i++) { tabs.get(i).active=idle; tabs.get(i).selected=i==mode.ordinal(); }
        boolean result=idle && state!=null && state.phase()==TrickState.Phase.RESULT && state.result()!=null;
        player.visible=invite.visible=result;
        invite.active=result && state.result().score()>0 && !state.players().isEmpty();
        player.active=result && !state.players().isEmpty();
        player.setMessage(state==null||state.players().isEmpty()?tr("no_friends"):
                Component.literal(MasteryUi.fit(font,state.players().get(friend%state.players().size()).name(),detailW-12)));
    }
    @Override protected void renderJournal(GuiGraphics g,int mx,int my,float dt) {
        super.renderBackground(g,mx,my,dt);
        long now=System.nanoTime(); double elapsed=Math.max(0,(now-lastFrame)/1e9); lastFrame=now;
        pollRequestTimeout();
        if(running()) {
            accumulator+=elapsed;
            while(accumulator>=1.0/TrickRun.HZ && running()) {
                var input=new TrickRun.Input(normalize((mx-(x+12+boardW/2.0))/(boardW/2.0)),
                        normalize((my-boardCenterY())/boardHalfHeight()),down||click,toss);
                input.write(replay,run.ticks()); run.step(input); click=toss=false; accumulator-=1.0/TrickRun.HZ;
                if(run.event()!=TrickRun.Event.NONE) feedback();
            }
            if(run.finished()) {
                submitting=true;
                request(TrickAction.Action.FINISH,state.run(),0,Arrays.copyOf(replay,run.ticks()*TrickRun.SAMPLE_BYTES));
                refreshWidgets();
            }
        }
        effects.style(state==null?0:state.cosmetic());
        effects.advance((float)elapsed);
        MasteryUi.panel(g,x,y,w,h);
        MasteryUi.text(g,title,x+12,y+10,w-174,MasteryUi.INK);
        String time=running()?String.format(Locale.ROOT,"%.1f s",(TrickRun.LIMIT-run.ticks())/(double)TrickRun.HZ):"30 s";
        g.drawString(font,time,x+w-12-font.width(time),y+10,MasteryUi.MUTED,false);
        MasteryUi.card(g,detailX-6,y+60,detailW+12,139);
        MasteryUi.divider(g,detailX,y+96,detailW);
        g.fill(detailX-2,y+115,detailX+detailW+2,y+132,MasteryUi.SURFACE);
        drawBoard(g,mx,my);
        String hint=running()?modeKey()+".live":modeKey()+".help";
        if(running() && mode==TrickRun.Mode.CATCH) hint=run.airborne()?"catch.aim":"catch.launch";
        if(running() && mode==TrickRun.Mode.SPIN && run.released()) hint="spin.intercept";
        MasteryUi.paragraph(g,tr(hint),detailX,y+63,detailW,3,MasteryUi.INK);
        int score=run==null?0:run.score();
        if(state!=null && state.phase()==TrickState.Phase.RESULT && state.result()!=null) score=state.result().score();
        MasteryUi.text(g,tr("score",TrickRun.format(mode,score)),detailX,y+103,detailW,MasteryUi.INK);
        int best=state==null?0:state.bests().get(mode.ordinal()).score();
        MasteryUi.text(g,tr("best",TrickRun.format(mode,best)),detailX,y+120,detailW,MasteryUi.ACCENT);
        if(mode!=TrickRun.Mode.BALANCE) {
            int combo=run==null?0:run.combo();
            if(!running() && state!=null && state.result()!=null) combo=state.result().combo();
            MasteryUi.text(g,tr(running()?"combo":"best_combo",combo),detailX,y+137,detailW,MasteryUi.MUTED);
        } else {
            int accurate=run==null?0:run.perfects();
            if(!running() && state!=null && state.result()!=null) accurate=state.result().perfects();
            MasteryUi.text(g,tr("stability",score==0?0:Math.round(accurate*100f/score)),detailX,y+137,detailW,MasteryUi.MUTED);
        }
        if(!challenge().equals(CoinAction.NONE) && state.phase()!=TrickState.Phase.RESULT) {
            MasteryUi.text(g,tr("goal",TrickRun.format(mode,state.targetScore())),detailX,y+153,detailW,MasteryUi.ACCENT);
            MasteryUi.text(g,Component.literal(state.challenger()),detailX,y+166,detailW,MasteryUi.MUTED);
        } else if(state!=null && state.phase()!=TrickState.Phase.RESULT) {
            int level=state.unlocked();
            MasteryUi.paragraph(g,level==3?tr("all_unlocked"):tr("next_style",TrickRun.format(mode,TrickRun.thresholds(mode)[level])),detailX,y+153,detailW,2,MasteryUi.MUTED);
        }
        super.renderJournal(g,mx,my,dt);
        if(state!=null && mx>=detailX && mx<detailX+detailW && my>=y+120 && my<y+132) {
            var record=state.bests().get(mode.ordinal());
            journalTooltip(g,List.of(mode==TrickRun.Mode.BALANCE ? tr("precision_record",record.score()==0?0:Math.round(record.perfects()*100f/record.score()))
                    : tr("record_detail",record.combo(),record.perfects())),mx,my);
        }
    }
    private double boardHalfHeight() { return Math.max(20,(h-111)/2.0); }
    private double boardCenterY() { return y+64+boardHalfHeight(); }
    private static int normalize(double v) { return (int)Math.round(Math.clamp(v,-1,1)*1000); }
    private int effectColor() { return TrickEffectsScreen.color(state==null?0:state.cosmetic(),MasteryUi.medalColor(medal)); }
    private void drawBoard(GuiGraphics g,int mx,int my) {
        int bx=x+12,by=y+60,bh=h-101; double cx=bx+boardW/2.0,cy=boardCenterY();
        MasteryUi.displayCase(g,bx,by,boardW,bh);
        journalScissor(g,bx+4,by+4,bx+boardW-4,by+bh-4);
        float size=Math.min(94,boardW*.36f),yaw=-18,pitch=-8,roll=0;
        double px=cx,py=cy;
        if(mode==TrickRun.Mode.CATCH) {
            py=cy+boardHalfHeight()*.55;
            if(run!=null) {
                px=cx+run.medalX()*boardW/2; py=cy+run.medalY()*boardHalfHeight();
                if(run.airborne()) yaw=(float)(run.phase()*360);
            }
            size=Math.min(46,boardW*.21f);
            // The drawn catch target is the exact normalized hit radius, independent of medal thickness.
            if(run!=null && run.airborne()) ring(g,(float)px,(float)py,boardW*.13f,(float)boardHalfHeight()*.26f,0xAAE5D9BC);
            if(run!=null && run.airborne() && run.phase()>=.68 && run.phase()<=.88)
                ring(g,(float)px,(float)py,boardW*.06f,(float)boardHalfHeight()*.12f,0xFFFFE49B);
        } else if(mode==TrickRun.Mode.SPIN) {
            if(run!=null) yaw=(float)run.angle();
            if(run!=null && run.released()) {
                ring(g,(float)cx,(float)cy,boardW*.18f,(float)boardHalfHeight()*.36f,
                        run.turns()>0 && StrictMath.abs(StrictMath.IEEEremainder(run.angle(),180))<=12?0xFFFFE49B:0xFF827968);
                MasteryUi.text(g,tr("turns",run.turns()),bx+8,by+8,boardW-16,0xFFF0E3C5);
            }
        } else {
            yaw=66; pitch=-8; roll=run==null?0:(float)(run.tilt()*60);
            g.fill(bx+18,(int)(cy+size*.46),bx+boardW-18,(int)(cy+size*.46)+2,0xFF827968);
            int hand=(int)Math.clamp(mx,bx+12,bx+boardW-12);
            g.fill(hand-7,(int)(cy+size*.46)+4,hand+8,(int)(cy+size*.46)+6,effectColor());
            int gaugeY=by+bh-25;
            g.fill(bx+20,gaugeY,bx+boardW-20,gaugeY+3,0xFF827968);
            int marker=(int)(cx+(run==null?0:run.tilt())*(boardW/2-22));
            g.fill(marker-2,gaugeY-3,marker+3,gaugeY+6,run!=null&&Math.abs(run.tilt())>.7?0xFFE38C72:effectColor());
        }
        if(running() && (mode==TrickRun.Mode.SPIN || run.airborne())) effects.trail((float)px+size*.4f*(float)StrictMath.cos(Math.toRadians(yaw)),(float)py,effectColor());
        TrophyMedal.draw(g,visuals,medal,(float)px,(float)py,size,yaw,pitch,0,0,false,1,TrophyMedal.localOwnerName(),1,roll,.55f);
        effects.render(g);
        endJournalScissor(g);
        if(state!=null && state.phase()==TrickState.Phase.RESULT && !challenge().equals(CoinAction.NONE))
            MasteryUi.text(g,tr("goal",TrickRun.format(mode,state.targetScore())),bx+8,by+8,boardW-16,0xFFF0E3C5);
        Component message=Component.empty();
        if(!notice.isEmpty()) message=Component.translatable(notice);
        else if(submitting||waiting) message=tr("waiting");
        else if(state!=null && state.phase()==TrickState.Phase.RESULT) message=tr(state.newBest()?"new_best":"finished");
        else if(run!=null && run.feedback()>0) message=tr("event."+run.feedbackEvent().name().toLowerCase(Locale.ROOT));
        else if(state!=null && (state.learned() & 1<<mode.ordinal())==0) message=tr("lesson");
        MasteryUi.text(g,message,bx+6,by+bh-12,boardW-12,0xFFF0E3C5);
    }
    private static void ring(GuiGraphics g,float x,float y,float rx,float ry,int color) {
        for(int i=0;i<48;i++) {
            double angle=i*Math.PI/24; int px=Math.round(x+(float)Math.cos(angle)*rx),py=Math.round(y+(float)Math.sin(angle)*ry);
            g.fill(px,py,px+2,py+2,color);
        }
    }
    private void feedback() {
        boolean perfect=run.event()==TrickRun.Event.PERFECT;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(run.event()==TrickRun.Event.MISS?SoundEvents.CHAIN_HIT:SoundEvents.AMETHYST_BLOCK_CHIME,perfect?1.5f:1f,.2f));
        if(run.event()!=TrickRun.Event.MISS) effects.ring(x+12+boardW/2f,(float)boardCenterY(),effectColor(),25,perfect);
    }
    @Override protected boolean clickJournal(double mx,double my,int button) {
        if(button==0 && running() && mx>=x+12 && mx<x+12+boardW && my>=y+60 && my<y+h-41) { down=click=true; return true; }
        return super.clickJournal(mx,my,button);
    }
    @Override protected boolean releaseJournal(double mx,double my,int button) {
        if(button==0) down=false;
        return super.releaseJournal(mx,my,button);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(key==GLFW.GLFW_KEY_SPACE && running() && mode==TrickRun.Mode.CATCH) { toss=true; return true; }
        if((key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_R) && !running()) { start(); return true; }
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public void removed() { request(TrickAction.Action.CANCEL,CoinAction.NONE,0,new byte[0]); super.removed(); }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt) {}
}
