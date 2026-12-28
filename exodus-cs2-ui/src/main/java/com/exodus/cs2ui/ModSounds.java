package com.exodus.cs2ui;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, ExodusCS2Mod.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> HEADSHOT_DING =
            SOUND_EVENTS.register("headshot_ding", () ->
                    SoundEvent.createVariableRangeEvent(
                            ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "headshot_ding")));

    private ModSounds() {}
}
