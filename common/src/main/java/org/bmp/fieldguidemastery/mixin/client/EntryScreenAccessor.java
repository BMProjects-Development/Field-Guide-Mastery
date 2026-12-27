package org.bmp.fieldguidemastery.mixin.client;

import com.evandev.fieldguide.client.gui.screens.FieldGuideEntryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(value = FieldGuideEntryScreen.class, remap = false)
public interface EntryScreenAccessor {
    @Accessor("entry") Object mastery$getEntry();
}
