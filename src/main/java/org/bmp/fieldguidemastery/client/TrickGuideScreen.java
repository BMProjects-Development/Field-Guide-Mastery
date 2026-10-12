package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.game.*;
import org.bmp.fieldguidemastery.network.EntryView;
import org.lwjgl.glfw.GLFW;
import java.util.Locale;

/** In-game video guide: real medal, recorded controls, transport controls and scrub timeline. */
public final class TrickGuideScreen extends TrickCompanionScreen {
    private TrickRun.Mode mode;
    private TrickLesson lesson;
    private final EntryView medal;
    private final TrophyVisuals visuals=new TrophyVisuals();
    private final TrophyToyEffects effects=new TrophyToyEffects();
    private int x,y,w,h,bw,dx,dw,timelineY;
    private long lastFrame;
    private double accumulator;
    private double speed=.5;
    private boolean playing=true,scrubbing;
    private boolean lastDown;
    private float clickAge=1;
    private InkButton play;
    public TrickGuideScreen(Screen back,TrickScreen owner,TrickRun.Mode mode,EntryView medal) {
        super(tr("guide.title"),back,owner); this.mode=mode; this.medal=medal; lesson=new TrickLesson(mode);
    }
    @Override protected void init() {
        prepareJournal();
        w=JOURNAL_WIDTH; h=JOURNAL_HEIGHT; x=(width-w)/2; y=(height-h)/2;
        bw=Math.round((w-40)*.58f); dx=x+bw+24; dw=x+w-18-dx; timelineY=y+h-53; lastFrame=System.nanoTime();
        var rate=addRenderableWidget(new InkButton(x+w-46,y+6,34,18,Component.literal(speed==.5?"0.5×":"1×"),()->{ speed=speed==.5?1:.5; rebuildWidgets(); }));
        rate.setTooltip(net.minecraft.client.gui.components.Tooltip.create(tr("guide.speed")));
        for(var m:TrickRun.Mode.values()) {
            int tabW=(w-34)/3;
            var tab=addRenderableWidget(new InkButton(x+12+m.ordinal()*(tabW+5),y+33,tabW,19,tr("mode."+m.name().toLowerCase(Locale.ROOT)),()->{
                mode=m; lesson=new TrickLesson(m); accumulator=0; effects.clear(); rebuildWidgets();
            })); tab.selected=m==mode;
        }
        addRenderableWidget(new InkButton(x+12,y+h-26,52,18,Component.translatable("mastery.inspect.back"),this::onClose));
        play=addRenderableWidget(new InkButton(x+68,y+h-26,68,18,tr(playing?"guide.pause":"guide.play"),this::toggle));
        var restart=addRenderableWidget(new InkButton(x+140,y+h-26,22,18,tr("guide.restart"),()->seek(0)) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt) {
                renderPaper(g,isHoveredOrFocused()); int px=getX()+7,py=getY()+5;
                g.fill(px,py,px+1,py+8,MasteryUi.INK);
                for(int row=0;row<8;row++) { int length=4-Math.abs(3-row); g.fill(px+6-length,py+row,px+7,py+row+1,MasteryUi.INK); }
            }
        });
        restart.setTooltip(net.minecraft.client.gui.components.Tooltip.create(tr("guide.restart")));
        var previous=addRenderableWidget(new InkButton(x+166,y+h-26,22,18,Component.literal("‹"),()->seek(lesson.frame()-60)));
        previous.setTooltip(net.minecraft.client.gui.components.Tooltip.create(tr("guide.previous")));
        var next=addRenderableWidget(new InkButton(x+192,y+h-26,22,18,Component.literal("›"),()->seek(lesson.frame()+60)));
        next.setTooltip(net.minecraft.client.gui.components.Tooltip.create(tr("guide.next")));
        addRenderableWidget(new InkButton(x+w-94,y+h-26,82,18,tr("rules.open"),()->minecraft.setScreen(new TrickRulesScreen(this,owner,mode))));
    }
    private void toggle() { playing=!playing; play.setMessage(tr(playing?"guide.pause":"guide.play")); lastFrame=System.nanoTime(); }
    private void seek(int frame) { lesson.seek(frame); effects.clear(); accumulator=0; clickAge=1; lastDown=false; lastFrame=System.nanoTime(); }
    private void scrub(double mx) { seek((int)Math.round(Math.clamp((mx-x-12)/(w-24),0,1)*lesson.length())); }
    @Override protected void renderJournal(GuiGraphics g,int mx,int my,float dt) {
        super.renderBackground(g,mx,my,dt);
        long now=System.nanoTime(); double seconds=Math.clamp((now-lastFrame)/1e9,0,.25); lastFrame=now;
        if(playing) clickAge+=(float)seconds;
        if(playing&&!scrubbing) {
            accumulator+=seconds*speed;
            while(accumulator>=1.0/TrickRun.HZ) {
                lesson.advance(); accumulator-=1.0/TrickRun.HZ;
                if(lesson.run().event()==TrickRun.Event.PERFECT) effects.ring(x+12+bw/2f,y+60+(h-131)/2f,0xFFFFE49B,22,true);
            }
            effects.advance((float)seconds);
        }
        MasteryUi.panel(g,x,y,w,h);
        MasteryUi.text(g,title,x+12,y+10,w-63,MasteryUi.INK);
        int by=y+60,bh=h-131; float cx=x+12+bw/2f,cy=by+bh/2f,sx=bw/2f,sy=Math.max(18,(bh-18)/2f);
        MasteryUi.displayCase(g,x+12,by,bw,bh);
        MasteryUi.card(g,dx-6,y+60,dw+12,h-117);
        MasteryUi.divider(g,dx,y+83,dw);
        var run=lesson.run(); var input=lesson.input(); float px=cx,py=cy,size=Math.min(77,bw*.34f),yaw=-18,pitch=-8,roll=0;
        journalScissor(g,x+16,by+4,x+8+bw,by+bh-4);
        for(int row=0;row<12;row++) g.fill(x+16,by+bh-16+row,x+8+bw,by+bh-15+row,(10+row*2)<<24|0xA18C63);
        if(mode==TrickRun.Mode.BALANCE) {
            yaw=66; roll=(float)(run.tilt()*60);
            g.fill(x+22,(int)(cy+size*.46),x+bw-2,(int)(cy+size*.46)+2,0xFF827968);
            int hand=Math.round(cx+input.x()/1000f*sx); g.fill(hand-5,(int)(cy+size*.46)+4,hand+6,(int)(cy+size*.46)+6,0xFFFFE49B);
        } else if(mode==TrickRun.Mode.SPIN) {
            yaw=(float)run.angle();
            if(run.released()) ring(g,cx,cy,sx*.36f,sy*.36f,run.turns()>0&&Math.abs(StrictMath.IEEEremainder(run.angle(),180))<=12?0xFFFFE49B:0xFF827968);
        } else {
            size=Math.min(42,bw*.20f); px+=run.medalX()*sx; py+=run.medalY()*sy; yaw=run.airborne()?(float)(run.phase()*360):-18;
            if(run.airborne()) ring(g,px,py,sx*.26f,sy*.26f,0xFFB5AB96);
            if(run.airborne() && run.phase()>=.68&&run.phase()<=.88) ring(g,px,py,sx*.12f,sy*.12f,0xFFFFE49B);
        }
        TrophyMedal.draw(g,visuals,medal,px,py,size,yaw,pitch,0,0,false,1,TrophyMedal.localOwnerName(),1,roll,.55f);
        effects.render(g);
        // A high-contrast cursor and click flash make the controls visible without watching the player's mouse.
        g.pose().pushPose(); g.pose().translate(0,0,450);
        int pointerX=Math.round(cx+input.x()/1000f*sx),pointerY=Math.round(cy+input.y()/1000f*sy);
        if(input.down() && !lastDown) clickAge=0;
        lastDown=input.down();
        if(input.down()) ring(g,pointerX,pointerY,7,7,0x887D9B66);
        if(clickAge<.35f) ring(g,pointerX,pointerY,4+clickAge*24,4+clickAge*24,((int)(220*(1-clickAge/.35f))<<24)|0xFFE49B);
        cursor(g,pointerX,pointerY,input.down());
        g.pose().popPose(); endJournalScissor(g);
        MasteryUi.paragraph(g,tr("guide.step."+lesson.stage()),dx,y+63,dw,2,MasteryUi.ACCENT);
        MasteryUi.paragraph(g,tr("guide.explain."+lesson.stage()),dx,y+89,dw,Math.max(2,(h-169)/11),MasteryUi.INK);
        boolean space=mode==TrickRun.Mode.CATCH&&lesson.frame()<=61;
        Component control=tr(space?"guide.space":input.down()?"guide.mouse_down":"guide.mouse_up");
        controlIcon(g,x+13,by+bh+3,space,input.down() || input.toss());
        MasteryUi.text(g,control,x+(space?43:32),by+bh+6,bw-(space?35:24),MasteryUi.INK);
        MasteryUi.text(g,tr("guide.demo_only"),dx,y+h-72,dw,MasteryUi.MUTED);
        MasteryUi.bar(g,x+12,timelineY,w-24,lesson.frame()/(float)lesson.length(),MasteryUi.ACCENT);
        int marker=x+12+Math.round((w-24)*lesson.frame()/(float)lesson.length());
        g.fill(marker-1,timelineY-2,marker+2,timelineY+6,MasteryUi.INK);
        String time=String.format(Locale.ROOT,"0:%02d / 0:%02d",lesson.frame()/TrickRun.HZ,lesson.length()/TrickRun.HZ);
        MasteryUi.text(g,Component.literal(time),x+12,timelineY+9,w-24,MasteryUi.MUTED);
        super.renderJournal(g,mx,my,dt);
    }
    private static final String[] CURSOR={
            "O.........","OO........","OHO.......","OHHO......","OHHHO.....","OHHHHO....",
            "OHHHHHO...","OHHHHHHO..","OHHHOOOO..","OHHOHO....","OO.OHHO...","....OHO...",".....O...."
    };
    private static final String[] MOUSE={
            "....OOOO....","..OOHHHHOO..",".OHHHHHHHHO.",".OHHHHHHHHO.","OHHHHHHHHHHO","OHHHHHHHHHHO",
            "OHHHHHHHHHHO","OHHHHHHHHHHO","OHHHHHHHHHHO",".OHHHHHHHHO.",".OHHHHHHHHO.","..OHHHHHHO..","...OOOOOO..."
    };
    private static void cursor(GuiGraphics g,int x,int y,boolean down) {
        for(int row=0;row<CURSOR.length;row++) for(int col=0;col<CURSOR[row].length();col++) {
            char c=CURSOR[row].charAt(col); if(c=='.') continue;
            g.fill(x+col+1,y+row+1,x+col+2,y+row+2,0x88413725);
        }
        for(int row=0;row<CURSOR.length;row++) for(int col=0;col<CURSOR[row].length();col++) {
            char c=CURSOR[row].charAt(col); if(c=='.') continue;
            g.fill(x+col,y+row,x+col+1,y+row+1,c=='O'?0xFF24251F:down?0xFFFFDB81:0xFFFFF9E9);
        }
    }
    private static void controlIcon(GuiGraphics g,int x,int y,boolean space,boolean down) {
        if(space) {
            g.fill(x,y+1,x+25,y+13,MasteryUi.EDGE); g.fill(x+1,y,x+24,y+12,MasteryUi.INK);
            g.fill(x+2,y+1,x+23,y+10,down?0xFFE0C986:MasteryUi.SURFACE);
            g.fill(x+5,y+5,x+6,y+8,MasteryUi.MUTED); g.fill(x+6,y+7,x+19,y+8,MasteryUi.MUTED); g.fill(x+19,y+5,x+20,y+8,MasteryUi.MUTED);
        } else {
            for(int row=0;row<MOUSE.length;row++) for(int col=0;col<MOUSE[row].length();col++) {
                char c=MOUSE[row].charAt(col); if(c=='.') continue;
                int color=c=='O'?MasteryUi.INK:col<6&&row<6?(down?0xFFD5AB55:0xFFFFFBEF):MasteryUi.SURFACE;
                g.fill(x+col,y+row,x+col+1,y+row+1,color);
            }
            g.fill(x+5,y-2,x+7,y,MasteryUi.INK);
            g.fill(x+6,y+1,x+7,y+7,MasteryUi.EDGE); g.fill(x+1,y+6,x+11,y+7,MasteryUi.EDGE);
            g.fill(x+5,y+2,x+7,y+4,MasteryUi.ACCENT);
        }
    }
    private static void ring(GuiGraphics g,float cx,float cy,float rx,float ry,int color) {
        for(int i=0;i<32;i++) { double a=i*Math.PI/16; int px=Math.round(cx+(float)Math.cos(a)*rx),py=Math.round(cy+(float)Math.sin(a)*ry); g.fill(px,py,px+2,py+2,color); }
    }
    @Override protected boolean clickJournal(double mx,double my,int button) {
        if(button==0 && mx>=x+12&&mx<x+w-12&&my>=timelineY-4&&my<timelineY+10) { scrubbing=true; scrub(mx); return true; }
        return super.clickJournal(mx,my,button);
    }
    @Override protected boolean dragJournal(double mx,double my,int button,double deltaX,double deltaY) {
        if(scrubbing&&button==0) { scrub(mx); return true; } return super.dragJournal(mx,my,button,deltaX,deltaY);
    }
    @Override protected boolean releaseJournal(double mx,double my,int button) { if(button==0) scrubbing=false; return super.releaseJournal(mx,my,button); }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(key==GLFW.GLFW_KEY_SPACE) { toggle(); return true; }
        if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT) { seek(lesson.frame()+(key==GLFW.GLFW_KEY_LEFT?-60:60)); return true; }
        return super.keyPressed(key,scan,modifiers);
    }
}
