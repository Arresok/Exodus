package com.exodus.cs2ui;

import com.exodus.cs2ui.multitool.MultitoolItem;
import com.exodus.cs2ui.multitool.MultitoolTier;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    private static final ResourceLocation TOOLS_AND_UTILITIES_ID =
            ResourceLocation.withDefaultNamespace("tools_and_utilities");
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExodusCS2Mod.MOD_ID);

    public static final DeferredItem<MultitoolItem> IRON_MULTITOOL =
            ITEMS.register(MultitoolTier.IRON.getId(), () -> new MultitoolItem(MultitoolTier.IRON));
    public static final DeferredItem<MultitoolItem> BRONZE_MULTITOOL =
            ITEMS.register(MultitoolTier.BRONZE.getId(), () -> new MultitoolItem(MultitoolTier.BRONZE));
    public static final DeferredItem<MultitoolItem> STEEL_MULTITOOL =
            ITEMS.register(MultitoolTier.STEEL.getId(), () -> new MultitoolItem(MultitoolTier.STEEL));
    public static final DeferredItem<MultitoolItem> DIAMOND_MULTITOOL =
            ITEMS.register(MultitoolTier.DIAMOND.getId(), () -> new MultitoolItem(MultitoolTier.DIAMOND));
    public static final DeferredItem<MultitoolItem> NETHERITE_MULTITOOL =
            ITEMS.register(MultitoolTier.NETHERITE.getId(), () -> new MultitoolItem(MultitoolTier.NETHERITE));

    private ModItems() {}

    public static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(TOOLS_AND_UTILITIES_ID)) {
            event.accept(IRON_MULTITOOL.get());
            event.accept(BRONZE_MULTITOOL.get());
            event.accept(STEEL_MULTITOOL.get());
            event.accept(DIAMOND_MULTITOOL.get());
            event.accept(NETHERITE_MULTITOOL.get());
        }
    }
}
