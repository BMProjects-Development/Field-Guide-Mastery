package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.bmp.fieldguidemastery.network.MasteryCatalog;

/** References Field Guide's original tab atlas and the category's own resource-pack icon. */
public final class GuideCategoryButton extends InkButton {
    private static final ResourceLocation WIDGETS = ResourceLocation.parse("fieldguide:textures/gui/widgets.png");
    private ResourceLocation icon = ResourceLocation.parse("fieldguide:textures/gui/icons/book.png");
    public GuideCategoryButton(int x, int y, Runnable action) { super(x, y, 24, 24, Component.empty(), action); }
    public void category(MasteryCatalog.CategoryView category, boolean selected) {
        setMessage(Component.translatable(category.nameKey())); setTooltip(Tooltip.create(getMessage()));
        ResourceLocation resource = ResourceLocation.tryParse(category.icon());
        icon = resource == null ? ResourceLocation.parse("fieldguide:textures/gui/icons/book.png") : resource;
        this.selected = selected;
    }
    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
        g.blit(WIDGETS, getX(), getY(), 0, selected ? 168 : 144, 24, 24, 256, 256);
        g.blit(icon, getX() + 3 + (selected ? 1 : 0), getY() + 4, 0, 0, 16, 16, 16, 16);
        if (isHoveredOrFocused()) g.fill(getX() + 1, getY() + 1, getX() + 23, getY() + 23, 0x1865764C);
    }
}
