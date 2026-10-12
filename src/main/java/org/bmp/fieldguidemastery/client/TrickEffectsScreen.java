package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.game.TrickRun;
import java.util.*;

/** The whole cosmetic path is visible, including grey silhouettes of locked tiers. */
public final class TrickEffectsScreen extends TrickCompanionScreen {
    public static final int COUNT=4;
    private final TrophyVisuals visuals=new TrophyVisuals();
    private final List<EffectCard> cards=new ArrayList<>();
    private int selected,x,y,w,h;
    private InkButton equip;
    public TrickEffectsScreen(TrickScreen owner) { super(tr("effects.title"),owner,owner); selected=owner.state()==null?0:owner.state().cosmetic(); }
    public static int color(int effect,int classic) {
        return switch(effect) { case 1->0xFFD99A62; case 2->0xFF8CDCC6; case 3->0xFFFFE49B; default->classic; };
    }
    private int unlocked() { return owner.state()==null?0:owner.state().unlocked(); }
    @Override protected void init() {
        prepareJournal();
        w=JOURNAL_WIDTH; h=JOURNAL_HEIGHT; x=(width-w)/2; y=(height-h)/2; cards.clear();
        int cardW=(w-36)/COUNT;
        for(int i=0;i<COUNT;i++) cards.add(addRenderableWidget(new EffectCard(x+12+i*(cardW+4),y+35,cardW,h-128,i)));
        addRenderableWidget(new InkButton(x+12,y+h-26,54,18,Component.translatable("mastery.inspect.back"),this::onClose));
        equip=addRenderableWidget(new InkButton(x+w-130,y+h-26,118,18,tr("effects.equip"),()-> { owner.chooseEffect(selected); refresh(); }));
        refresh();
    }
    @Override protected void stateChanged() { refresh(); }
    private void refresh() {
        if(equip==null) return;
        boolean wearing=owner.state()!=null&&selected==owner.state().cosmetic();
        equip.active=selected<=unlocked()&&!wearing&&!owner.waiting();
        equip.setMessage(tr(owner.waiting()?"waiting":wearing?"effects.equipped":selected>unlocked()?"effects.locked":"effects.equip"));
        for(var card:cards) card.selected=card.index==selected;
    }
    @Override protected void renderJournal(GuiGraphics g,int mx,int my,float dt) {
        super.renderBackground(g,mx,my,dt); MasteryUi.panel(g,x,y,w,h);
        MasteryUi.text(g,title,x+12,y+10,w-96,MasteryUi.INK);
        g.drawString(font,(unlocked()+1)+" / "+COUNT,x+w-50,y+10,MasteryUi.MUTED,false);
        MasteryUi.card(g,x+12,y+h-88,w-24,57);
        MasteryUi.text(g,tr("effects.name."+selected),x+18,y+h-83,w-36,MasteryUi.ACCENT);
        Component requirement=selected==0?tr("effects.default"):tr("effects.requirement",
                TrickRun.format(TrickRun.Mode.BALANCE,TrickRun.thresholds(TrickRun.Mode.BALANCE)[selected-1]),
                TrickRun.thresholds(TrickRun.Mode.CATCH)[selected-1]);
        MasteryUi.paragraph(g,requirement,x+18,y+h-67,w-36,2,MasteryUi.INK);
        float progress=1;
        if(selected>0 && owner.state()!=null) {
            progress=0;
            for(var mode:TrickRun.Mode.values()) progress=Math.max(progress,owner.state().bests().get(mode.ordinal()).score()/(float)TrickRun.thresholds(mode)[selected-1]);
        }
        MasteryUi.progress(g,x+18,y+h-40,w-36,progress,MasteryUi.ACCENT);
        MasteryUi.text(g,tr("effects.cosmetic_only"),x+74,y+h-21,w-212,MasteryUi.MUTED);
        super.renderJournal(g,mx,my,dt);
    }
    private final class EffectCard extends InkButton {
        private final int index;
        private final TrophyToyEffects particles=new TrophyToyEffects();
        private long last=System.nanoTime();
        private float age,nextBurst;
        EffectCard(int x,int y,int w,int h,int index) {
            super(x,y,w,h,tr("effects.name."+index),()-> { TrickEffectsScreen.this.selected=index; refresh(); }); this.index=index;
            setTooltip(Tooltip.create(tr("effects.name."+index).append("\n").append(tr(index<=unlocked()?"effects.preview":"effects.locked_preview"))));
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt) {
            long now=System.nanoTime(); float seconds=Math.clamp((now-last)/1e9f,0,.05f); last=now; age+=seconds;
            boolean locked=index>unlocked(); int ink=locked?0xFF92918B:color(index,MasteryUi.EDGE);
            MasteryUi.card(g,getX(),getY(),width,height);
            if(selected) g.fill(getX()+3,getY()+3,getRight()-3,getBottom()-3,MasteryUi.SURFACE);
            frame(g,getX(),getY(),width,height,index,ink);
            if(selected) g.fill(getX()+5,getBottom()-3,getRight()-5,getBottom()-1,MasteryUi.ACCENT);
            MasteryUi.text(g,tr("effects.short."+index),getX()+6,getY()+9,width-12,locked?MasteryUi.MUTED:MasteryUi.INK);
            int top=getY()+24,bottom=getBottom()-22;
            MasteryUi.displayCase(g,getX()+5,top,width-10,bottom-top);
            journalScissor(g,getX()+6,top+1,getRight()-6,bottom-1);
            float cx=getX()+width/2f,cy=(top+bottom)/2f;
            float px=cx+(float)Math.sin(age*2.5)*Math.min(14,width*.18f),py=cy+(float)Math.cos(age*3)*3;
            float size=Math.min(42,Math.min(width-20,(bottom-top)*.65f));
            if(locked) {
                for(int i=0;i<6;i++) g.fill(Math.round(cx-18+i*5),Math.round(cy+7),Math.round(cx-18+i*5)+2,Math.round(cy+7)+2,0xFF72726E);
            } else {
                particles.advance(seconds); particles.trail(px,py,color(index,MasteryUi.medalColor(owner.medal())));
                if(age>=nextBurst) { particles.ring(cx,cy,color(index,MasteryUi.medalColor(owner.medal())),size*.5f,true); nextBurst=age+1.4f; }
            }
            TrophyMedal.draw(g,visuals,owner.medal(),px,py,size,locked?-18:(float)Math.sin(age)*25,-8,0,0,locked,1);
            if(!locked) particles.render(g);
            endJournalScissor(g);
            String status=locked?"effects.locked":owner.state()!=null&&owner.state().cosmetic()==index?"effects.equipped":"effects.unlocked";
            MasteryUi.text(g,tr(status),getX()+6,getBottom()-15,width-12,locked?MasteryUi.MUTED:MasteryUi.ACCENT);
            if(isHoveredOrFocused()) InkButton.corners(g,getX()-1,getY()-1,width+2,height+2,MasteryUi.ACCENT);
        }
    }
    private static void frame(GuiGraphics g,int x,int y,int w,int h,int tier,int color) {
        g.renderOutline(x,y,w,h,color);
        if(tier>=1) {
            g.renderOutline(x+2,y+2,w-4,h-4,color);
            for(int px:new int[]{x+3,x+w-6}) for(int py:new int[]{y+3,y+h-6}) g.fill(px,py,px+3,py+3,color);
        }
        if(tier>=2) {
            for(int side:new int[]{0,1}) {
                int left=side==0?x+4:x+w-15;
                g.fill(left,y+4,left+11,y+6,color); g.fill(left,y+h-6,left+11,y+h-4,color);
            }
        }
        if(tier>=3) {
            int center=x+w/2;
            g.fill(center-5,y+1,center+6,y+3,color); g.fill(center-2,y+1,center+3,y+6,color);
            for(int i=0;i<3;i++) { g.fill(x+1,y+12+i*4,x+4,y+14+i*4,color); g.fill(x+w-4,y+12+i*4,x+w-1,y+14+i*4,color); }
        }
    }
}
