package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.EntryView;

public final class TrophyInspectScreen extends Screen {
    private final EntryView entry;
    private final boolean locked;
    private final Screen parent;
    private final String ownerName;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final MedalMotion motion = new MedalMotion();
    private int x, y, w, h;
    private float zoom = 1;
    private boolean turning;
    private long lastFrame;
    public TrophyInspectScreen(EntryView entry, boolean locked, Screen parent) {
        this(entry, locked, parent, TrophyMedal.localOwnerName());
    }
    public TrophyInspectScreen(EntryView entry, boolean locked, Screen parent, String ownerName) {
        super(Component.translatable("mastery.inspect")); this.entry = entry; this.locked = locked; this.parent = parent;
        this.ownerName = ownerName;
    }
    @Override protected void init() {
        w = Math.min(360, width - 12); h = Math.min(228, height - 12); x = (width-w)/2; y = (height-h)/2;
        turning = false; lastFrame = System.nanoTime();
        addRenderableWidget(new InkButton(x+8, y+7, 51, 17, Component.translatable("mastery.inspect.back"), this::onClose));
        addRenderableWidget(new InkButton(x+w-23, y+7, 16, 16, Component.literal("×"), this::onClose));
        addRenderableWidget(new InkButton(x+12, y+h-26, 86, 17, Component.translatable("mastery.inspect.reset"), () -> { motion.reset(); zoom = 1; }));
    }
    private boolean canvas(double mx, double my) { return mx >= x+8 && mx < x+180 && my >= y+30 && my < y+h-37; }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && canvas(mx, my)) { turning = true; return true; }
        return super.mouseClicked(mx, my, button);
    }
    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (button == 0 && turning) { motion.drag((float)dx, (float)dy); return true; }
        return super.mouseDragged(mx, my, button, dx, dy);
    }
    @Override public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0 && turning) { turning = false; return true; }
        return super.mouseReleased(mx, my, button);
    }
    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (canvas(mx, my)) { zoom = Math.clamp(zoom + (float)vertical * .08f, .75f, 1.18f); return true; }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        long now = System.nanoTime(); motion.advance((now-lastFrame)/1_000_000_000f, turning); lastFrame = now;
        g.fill(x,y,x+w,y+h,MasteryUi.EDGE); g.fill(x+1,y+1,x+w-1,y+h-1,MasteryUi.PAPER);
        g.fill(x+7,y+30,x+180,y+h-35,0xFF302D29);
        for (int i = 0; i < 7; i++) g.fill(x+25+i*3,y+h-53-i/2,x+162-i*3,y+h-47+i/2,0x12000000);
        int c = locked ? MasteryUi.MUTED : MasteryUi.tierColor(entry.tier());
        String name = font.plainSubstrByWidth(Component.translatable(entry.nameKey()).getString(), w-106);
        g.drawString(font,name,x+64,y+11,MasteryUi.INK,false);
        // Keep the model inside its display case even at maximum zoom and oblique angles.
        g.enableScissor(x+8,y+31,x+179,y+h-36);
        TrophyMedal.draw(g,visuals,entry,x+94,y+108,112*zoom,motion.yaw(),motion.pitch(),
                locked ? 0 : motion.headX(),locked ? 0 : motion.headY(),locked,1,ownerName);
        g.disableScissor();
        int tx = x+194, tw = w-208;
        g.drawWordWrap(font,Component.translatable("mastery.tier",MasteryScreen.roman(entry.tier())),tx,y+47,tw,c);
        g.drawWordWrap(font,Component.translatable(locked ? "mastery.level.locked" : "mastery.inspect.earned"),tx,y+66,tw,MasteryUi.MUTED);
        if (locked && MasteryClient.rules() != null) {
            g.drawWordWrap(font,Component.translatable(entry.plant() ? "mastery.level.require.plant" : "mastery.level.require.mob",
                    MasteryClient.rules().required(entry.tier())),tx,y+91,tw,MasteryUi.INK);
        } else g.drawWordWrap(font,Component.translatable(entry.plant() ? "mastery.inspect.count.plant" : "mastery.inspect.count.mob",entry.actions()),tx,y+91,tw,MasteryUi.INK);
        if (!entry.plant()) {
            g.drawWordWrap(font,Component.translatable("mastery.attack",MasteryUi.percent(entry.attackBonus())),tx,y+125,tw,MasteryUi.INK);
            g.drawWordWrap(font,Component.translatable("mastery.defence",MasteryUi.percent(entry.defenceBonus())),tx,y+148,tw,MasteryUi.INK);
        }
        g.drawWordWrap(font,Component.translatable("mastery.inspect.controls"),x+110,y+h-25,w-122,MasteryUi.MUTED);
        super.render(g,mx,my,dt);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float dt) {}
    @Override public void onClose() { minecraft.setScreen(parent); }
}
