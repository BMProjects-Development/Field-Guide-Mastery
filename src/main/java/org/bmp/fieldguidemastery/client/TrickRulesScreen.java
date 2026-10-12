package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.bmp.fieldguidemastery.game.TrickRun;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/** Full rules remain readable at every GUI scale; no ellipses hide scoring or conditions. */
public final class TrickRulesScreen extends TrickCompanionScreen {
    private TrickRun.Mode mode;
    private int x,y,w,h,scroll,maxScroll;
    private record Line(net.minecraft.util.FormattedCharSequence text,int color) {}
    private final List<Line> lines=new ArrayList<>();
    public TrickRulesScreen(Screen back,TrickScreen owner,TrickRun.Mode mode) { super(tr("rules.title"),back,owner); this.mode=mode; }
    @Override protected void init() {
        prepareJournal();
        w=JOURNAL_WIDTH; h=JOURNAL_HEIGHT; x=(width-w)/2; y=(height-h)/2;
        for(var m:TrickRun.Mode.values()) {
            int tabW=(w-34)/3;
            var tab=addRenderableWidget(new InkButton(x+12+m.ordinal()*(tabW+5),y+33,tabW,19,tr("mode."+m.name().toLowerCase(Locale.ROOT)),()->{mode=m;scroll=0;rebuildWidgets();})); tab.selected=m==mode;
        }
        addRenderableWidget(new InkButton(x+12,y+h-26,54,18,Component.translatable("mastery.inspect.back"),this::onClose));
        addRenderableWidget(new InkButton(x+w-107,y+h-26,95,18,tr("guide.open"),()->minecraft.setScreen(new TrickGuideScreen(this,owner,mode,owner.medal()))));
        lines.clear();
        String prefix="rules."+mode.name().toLowerCase(Locale.ROOT);
        for(String section:List.of("control","score","precision","strategy")) {
            paragraph(tr("rules.heading."+section),MasteryUi.ACCENT);
            paragraph(tr(prefix+"."+section),MasteryUi.INK);
        }
        paragraph(tr("rules.heading.common"),MasteryUi.ACCENT); paragraph(tr("rules.common"),MasteryUi.INK);
        maxScroll=Math.max(0,lines.size()*11-(h-102)); scroll=Math.clamp(scroll,0,maxScroll);
    }
    private void paragraph(Component text,int color) { for(var line:font.split(text,w-46)) lines.add(new Line(line,color)); lines.add(new Line(Component.empty().getVisualOrderText(),MasteryUi.INK)); }
    @Override protected void renderJournal(GuiGraphics g,int mx,int my,float dt) {
        super.renderBackground(g,mx,my,dt); MasteryUi.panel(g,x,y,w,h); MasteryUi.text(g,title,x+12,y+10,w-24,MasteryUi.INK);
        int top=y+62,bottom=y+h-40;
        MasteryUi.card(g,x+12,top-5,w-34,bottom-top+10);
        journalScissor(g,x+14,top,x+w-24,bottom);
        for(int i=0;i<lines.size();i++) {
            int py=top+i*11-scroll;
            if(py>top-11&&py<bottom) {
                if(lines.get(i).color()==MasteryUi.ACCENT) { g.fill(x+14,py-1,x+w-24,py+10,MasteryUi.SURFACE); g.fill(x+14,py,x+15,py+8,MasteryUi.ACCENT); }
                g.drawString(font,lines.get(i).text(),x+18,py,lines.get(i).color(),false);
            }
        }
        endJournalScissor(g);
        if(maxScroll>0) {
            int track=bottom-top,thumb=Math.max(15,track*track/(track+maxScroll)),ty=top+(track-thumb)*scroll/maxScroll;
            g.fill(x+w-17,top-1,x+w-12,bottom+1,MasteryUi.EDGE);
            g.fill(x+w-16,top,x+w-13,bottom,MasteryUi.TRACK); g.fill(x+w-16,ty,x+w-13,ty+thumb,MasteryUi.ACCENT);
            g.fill(x+w-16,ty,x+w-15,ty+thumb,0xFF9AA77A);
        }
        MasteryUi.text(g,tr("rules.scroll"),x+74,y+h-21,w-190,MasteryUi.MUTED); super.renderJournal(g,mx,my,dt);
    }
    @Override protected boolean scrollJournal(double mx,double my,double horizontal,double vertical) { scroll=Math.clamp(scroll-(int)(vertical*33),0,maxScroll); return true; }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        int movement=switch(key) { case GLFW.GLFW_KEY_DOWN->22; case GLFW.GLFW_KEY_UP->-22; case GLFW.GLFW_KEY_PAGE_DOWN->h-113; case GLFW.GLFW_KEY_PAGE_UP->113-h; case GLFW.GLFW_KEY_HOME->-maxScroll; case GLFW.GLFW_KEY_END->maxScroll; default->0; };
        if(movement!=0) { scroll=Math.clamp(scroll+movement,0,maxScroll); return true; } return super.keyPressed(key,scan,modifiers);
    }
}
