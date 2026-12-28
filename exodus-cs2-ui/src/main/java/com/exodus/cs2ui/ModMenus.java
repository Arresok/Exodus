package com.exodus.cs2ui;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, ExodusCS2Mod.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<LoadoutMenu>> LOADOUT_MENU =
            MENUS.register("loadout", () -> IMenuTypeExtension.create(LoadoutMenu::new));

    private ModMenus() {}
}
