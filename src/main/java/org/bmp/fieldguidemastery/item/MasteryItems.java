package org.bmp.fieldguidemastery.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.bmp.fieldguidemastery.Fieldguidemastery;

public final class MasteryItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Fieldguidemastery.ID);
    public static final DeferredItem<FieldGuideBookItem> FIELD_GUIDE = ITEMS.registerItem("field_guide",
            FieldGuideBookItem::new, new Item.Properties().stacksTo(1));
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Fieldguidemastery.ID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.fieldguidemastery"))
                    .icon(() -> FIELD_GUIDE.get().getDefaultInstance())
                    .displayItems((parameters, output) -> output.accept(FIELD_GUIDE.get()))
                    .build());

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
    }

    private MasteryItems() {}
}
