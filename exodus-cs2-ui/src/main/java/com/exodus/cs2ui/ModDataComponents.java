package com.exodus.cs2ui;

import com.exodus.cs2ui.multitool.MultitoolConfig;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExodusCS2Mod.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MultitoolConfig>> MULTITOOL_CONFIG =
            DATA_COMPONENTS.registerComponentType("multitool_config", builder -> builder
                    .persistent(MultitoolConfig.CODEC)
                    .networkSynchronized(MultitoolConfig.STREAM_CODEC)
            );

    private ModDataComponents() {}
}
