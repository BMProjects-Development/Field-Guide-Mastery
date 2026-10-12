package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.game.*;
import java.util.*;

/** Browsing and replaying any style is local; only equipping sends a server request. */
public final class TrickEffectsScreen extends TrickCompanionScreen {
    public static final int COUNT = TrickCosmetics.COUNT;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final TrophyToyEffects particles = new TrophyToyEffects();
    private final List<EffectCard> cards = new ArrayList<>();
    private int selected, x, y, w, h;
    private InkButton equip;
    private long last = System.nanoTime();
    private float previewAge;
    private boolean burstPlayed;
    public TrickEffectsScreen(TrickScreen owner) {
        super(tr("effects.title"), owner, owner);
        selected = owner.state() == null ? 0 : owner.state().cosmetic();
    }
    public static int color(int effect, int classic) {
        return switch (effect) {
            case 1 -> 0xFFD99A62; case 2 -> 0xFF8CDCC6; case 3 -> 0xFFFFE49B;
            case 4 -> 0xFF9EBD72; case 5 -> 0xFF9CCFE8; case 6 -> 0xFFBE9EE6;
            case 7 -> 0xFFA9B9F1; default -> classic;
        };
    }
    private int unlocked() { return owner.state() == null ? 0 : owner.state().unlocked(); }
    private boolean available(int effect) { return TrickCosmetics.unlocked(effect, unlocked()); }
    private int effectColor() { return color(selected, MasteryUi.medalColor(owner.medal())); }
    @Override protected void init() {
        prepareJournal();
        w = JOURNAL_WIDTH; h = JOURNAL_HEIGHT; x = (width-w)/2; y = (height-h)/2; cards.clear();
        for (int i=0; i<COUNT; i++) cards.add(addRenderableWidget(new EffectCard(x+12+i%2*60, y+35+i/2*43, i)));
        addRenderableWidget(new InkButton(x+12,y+h-26,54,18,Component.translatable("mastery.inspect.back"),this::onClose));
        var replay = addRenderableWidget(new InkButton(x+70,y+h-26,110,18,tr("effects.replay"),this::replay));
        replay.setTooltip(Tooltip.create(tr("effects.try_hint")));
        equip = addRenderableWidget(new InkButton(x+184,y+h-26,144,18,tr("effects.equip"),()-> { owner.chooseEffect(selected); refresh(); }));
        equip.primary();
        addRenderableWidget(new InkButton(x+142,y+57,178,68,tr("effects.try"),this::replay) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt) { renderPreview(g,isHoveredOrFocused()); }
        });
        replay(); refresh();
    }
    private void replay() {
        previewAge = 0; burstPlayed = false; particles.clear(); particles.style(selected);
        particles.ring(x+231,y+90,effectColor(),17,true);
    }
    @Override protected void stateChanged() { refresh(); }
    private void refresh() {
        if (equip == null) return;
        boolean wearing = owner.state()!=null && selected==owner.state().cosmetic();
        equip.active = available(selected) && !wearing && !owner.waiting();
        equip.setMessage(tr(owner.waiting()?"waiting":wearing?"effects.equipped":!available(selected)?"effects.locked":"effects.equip"));
        for (var card:cards) card.selected = card.index==selected;
    }
    @Override protected void renderJournal(GuiGraphics g,int mx,int my,float dt) {
        long now = System.nanoTime(); float seconds = Math.clamp((now-last)/1e9f,0,.05f); last=now;
        previewAge+=seconds; particles.advance(seconds);
        super.renderBackground(g,mx,my,dt); MasteryUi.panel(g,x,y,w,h);
        MasteryUi.text(g,title,x+12,y+10,w-96,MasteryUi.INK);
        String count=TrickCosmetics.unlockedCount(unlocked())+" / "+COUNT;
        g.drawString(font,count,x+w-12-font.width(count),y+10,MasteryUi.MUTED,false);
        frame(g,x+134,y+35,194,169,selected,false);
        MasteryUi.text(g,tr("effects.name."+selected),x+142,y+42,178,MasteryUi.INK);
        MasteryUi.text(g,tr(available(selected)?"effects.preview_ready":"effects.preview_locked"),x+142,y+130,178,MasteryUi.ACCENT);
        MasteryUi.paragraph(g,tr("effects.description."+selected),x+142,y+144,178,2,MasteryUi.MUTED);
        int level=TrickCosmetics.level(selected);
        Component requirement=level==0?tr("effects.default"):tr("effects.requirement",
                TrickRun.format(TrickRun.Mode.BALANCE,TrickRun.thresholds(TrickRun.Mode.BALANCE)[level-1]),
                TrickRun.thresholds(TrickRun.Mode.CATCH)[level-1]);
        MasteryUi.paragraph(g,requirement,x+142,y+168,178,2,MasteryUi.INK);
        float progress=level==0?1:0;
        if (level>0 && owner.state()!=null) for (var mode:TrickRun.Mode.values())
            progress=Math.max(progress,owner.state().bests().get(mode.ordinal()).score()/(float)TrickRun.thresholds(mode)[level-1]);
        MasteryUi.progress(g,x+142,y+192,178,progress,effectColor());
        super.renderJournal(g,mx,my,dt);
    }
    private void renderPreview(GuiGraphics g,boolean hovered) {
        MasteryUi.displayCase(g,x+142,y+57,178,68);
        journalScissor(g,x+146,y+61,x+316,y+121);
        float t=Math.min(previewAge,2.5f), cx=x+231, cy=y+90;
        float px=cx+(float)Math.sin(t*Math.PI*2/2.5)*27, py=cy-(float)Math.sin(t*Math.PI/2.5)*10;
        if (previewAge<2.5f) {
            particles.trail(px+18,py,effectColor());
            if (previewAge>=1.1f && !burstPlayed) { particles.ring(px,py,effectColor(),19,true); burstPlayed=true; }
        }
        TrophyMedal.draw(g,visuals,owner.medal(),px,py,44,-18+t*155,-8,0,0,false,1);
        particles.render(g);
        endJournalScissor(g);
        if (hovered) InkButton.corners(g,x+144,y+59,174,64,0xFFF4E8BD);
        MasteryUi.text(g,tr("effects.try"),x+149,y+112,164,0xFFE4D9BD);
    }
    private final class EffectCard extends InkButton {
        private final int index;
        EffectCard(int x,int y,int index) {
            super(x,y,56,40,tr("effects.name."+index),()-> { TrickEffectsScreen.this.selected=index; replay(); refresh(); });
            this.index=index;
            setTooltip(Tooltip.create(tr("effects.name."+index).append("\n").append(tr("effects.description."+index))));
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt) {
            boolean locked=!available(index);
            frame(g,getX(),getY(),width,height,index,selected);
            MasteryUi.text(g,tr("effects.short."+index),getX()+5,getY()+6,width-10,locked?MasteryUi.MUTED:MasteryUi.INK);
            TrophyMedal.draw(g,visuals,owner.medal(),getX()+17,getY()+27,21,-18,-8,0,0,locked,1);
            int c=locked?MasteryUi.MUTED:color(index,MasteryUi.ACCENT);
            if (locked) {
                g.renderOutline(getX()+38,getY()+23,5,5,c); g.fill(getX()+37,getY()+26,getX()+44,getY()+32,c);
                g.fill(getX()+40,getY()+28,getX()+41,getY()+30,MasteryUi.PAPER);
            } else {
                g.fill(getX()+37,getY()+27,getX()+40,getY()+30,c); g.fill(getX()+40,getY()+25,getX()+42,getY()+28,c);
                g.fill(getX()+42,getY()+23,getX()+44,getY()+26,c);
            }
            if (owner.state()!=null && owner.state().cosmetic()==index) g.fill(getX()+5,getBottom()-3,getRight()-5,getBottom()-1,MasteryUi.ACCENT);
            if (isHoveredOrFocused()) InkButton.corners(g,getX()+1,getY()+1,width-2,height-3,MasteryUi.ACCENT);
        }
    }
    /** Metal rim with a dark recess, lit upper bevel and inset rivets. */
    private static void frame(GuiGraphics g,int x,int y,int w,int h,int effect,boolean selected) {
        int metal=color(effect,0xFFB7A17D), dark=0xFF64543F;
        g.fill(x+2,y+2,x+w,y+h,dark);
        g.fill(x,y,x+w-1,y+h-2,dark);
        g.fill(x+1,y+1,x+w-2,y+h-3,metal);
        g.fill(x+2,y+2,x+w-3,y+3,0x88FFFFFF);
        g.fill(x+2,y+3,x+3,y+h-4,0x55FFFFFF);
        g.fill(x+3,y+4,x+w-4,y+h-5,selected?0xFFE1E6CC:0xFFF6EDDA);
        g.fill(x+3,y+4,x+w-4,y+5,0xFFCEBE9D);
        for(int px:new int[]{x+2,x+w-5}) for(int py:new int[]{y+2,y+h-6}) g.fill(px,py,px+1,py+1,0xFFFFF1CD);
        if(selected) g.renderOutline(x,y,w-1,h-2,MasteryUi.ACCENT);
    }
}
