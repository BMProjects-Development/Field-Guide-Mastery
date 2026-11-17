package org.bmp.fieldguidemastery.item;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.bmp.fieldguidemastery.Fieldguidemastery;

public final class MasteryItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Fieldguidemastery.ID);
    public static final DeferredItem<FieldGuideBookItem> FIELD_GUIDE = ITEMS.registerItem("field_guide",
            FieldGuideBookItem::new, new Item.Properties().stacksTo(1));

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(MasteryItems::creativeTab);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) event.accept(FIELD_GUIDE);
    }

    private MasteryItems() {}
}
