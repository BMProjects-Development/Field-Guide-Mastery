package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.bmp.fieldguidemastery.network.EntryView;

/** A close view of the actual worn ribbons, with purely local pendant gestures. */
public final class MedalRackScreen extends JournalScreen {
    private final Screen parent;
    private final MedalRackInteraction interaction=new MedalRackInteraction();
    private int x,y;
    private float age=2;
    private long frame,lastSound;
    private InkButton inspect;
    public MedalRackScreen(Screen parent) {super(Component.translatable("mastery.rack.title"));this.parent=parent;}
    private EntryView selected() {return BuildClient.state()!=null && BuildClient.state().equipped().contains(interaction.selected())?BuildClient.entry(interaction.selected()):null;}
    private void inspect(EntryView medal) {if(medal!=null)minecraft.setScreen(new TrophyInspectScreen(medal,false,this));}
    @Override protected void init() {
        prepareJournal();x=(width-JOURNAL_WIDTH)/2;y=(height-JOURNAL_HEIGHT)/2;
        frame=System.nanoTime();interaction.cancel();
        addRenderableWidget(new InkButton(x+312,y+6,16,16,Component.literal("×"),this::onClose));
        addRenderableWidget(new InkButton(x+286,y+6,22,16,Component.literal("?"),()->minecraft.setScreen(new MasteryHelpScreen(this,selected()))));
        addRenderableWidget(new InkButton(x+12,y+214,96,18,Component.translatable("mastery.rack.back"),this::onClose));
        inspect=addRenderableWidget(new InkButton(x+118,y+214,102,18,Component.translatable("mastery.build.inspect"),()->inspect(selected())));
        addRenderableWidget(new InkButton(x+230,y+214,98,18,Component.translatable("mastery.rack.settle"),interaction::reset));
    }
    @Override protected void renderJournal(GuiGraphics g,int mx,int my,float partial) {
        long now=System.nanoTime();age+=Math.clamp((now-frame)/1_000_000_000f,0,.05f);frame=now;
        MasteryUi.panel(g,x,y,340,240);MasteryUi.text(g,title,x+12,y+10,264,MasteryUi.INK);
        MasteryUi.displayCase(g,x+12,y+32,316,147);
        journalScissor(g,x+17,y+37,x+323,y+175);
        try {
            renderChest(g);
            var active=interaction.active(mx,my);
            if(active!=null && canvas(mx,my)) {
                g.pose().pushPose();g.pose().translate(0,0,900);
                float r=active.radius()+2;
                for(int i=0;i<16;i++) {
                    double angle=i*Math.PI/8;int px=Math.round(active.x()+(float)Math.cos(angle)*r),py=Math.round(active.y()+(float)Math.sin(angle)*r);
                    g.fill(px,py,px+1,py+1,0xCFE3C48A);
                }
                g.pose().popPose();
            }
        } finally {endJournalScissor(g);}
        var hovered=canvas(mx,my)?interaction.hit(mx,my):null;
        var medal=hovered==null?selected():BuildClient.entry(hovered.id());
        inspect.active=selected()!=null;
        MasteryUi.text(g,medal==null?Component.translatable("mastery.rack.choose"):medal.displayName(),x+16,y+185,308,MasteryUi.INK);
        MasteryUi.text(g,Component.translatable("mastery.rack.controls"),x+16,y+196,308,MasteryUi.MUTED);
        super.renderJournal(g,mx,my,partial);
    }
    private void renderChest(GuiGraphics g) {
        var p=minecraft.player;if(p==null)return;
        float body=p.yBodyRot,head=p.yHeadRot,oldHead=p.yHeadRotO,yaw=p.getYRot(),pitch=p.getXRot();
        try {
            p.yBodyRot=180;p.setYRot(180);p.yHeadRot=p.yHeadRotO=180;p.setXRot(0);
            CharacterPreviewRenderer.drawRack(g,p,x+170,y+106,800,CharacterAnimation.sample(age,-1,0),interaction);
        } finally {p.yBodyRot=body;p.yHeadRot=head;p.yHeadRotO=oldHead;p.setYRot(yaw);p.setXRot(pitch);}
    }
    private boolean canvas(double mx,double my) {return mx>=x+17 && mx<x+323 && my>=y+37 && my<y+175;}
    @Override protected boolean clickJournal(double mx,double my,int button) {
        if(canvas(mx,my)) {
            if(button==0 && interaction.press((float)mx,(float)my))return true;
            if(button==1) {var hit=interaction.hit((float)mx,(float)my);if(hit!=null){inspect(BuildClient.entry(hit.id()));return true;}}
        }
        return super.clickJournal(mx,my,button);
    }
    @Override protected boolean dragJournal(double mx,double my,int button,double dx,double dy) {
        if(button==0 && interaction.holding()) {interaction.drag((float)mx,(float)my);return true;}
        return super.dragJournal(mx,my,button,dx,dy);
    }
    @Override protected boolean releaseJournal(double mx,double my,int button) {
        if(button==0 && interaction.holding()) {
            interaction.release();
            long now=System.nanoTime();
            if(now-lastSound>100_000_000L) {lastSound=now;minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_HIT,1.5f,.15f));}
            return true;
        }
        return super.releaseJournal(mx,my,button);
    }
    @Override public boolean isPauseScreen() {return false;}
    @Override public void removed() {interaction.cancel();super.removed();}
    @Override public void onClose() {minecraft.setScreen(parent);}
}
