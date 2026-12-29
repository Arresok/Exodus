package com.exodus.cs2ui.client;

import com.exodus.cs2ui.ModNetworking;
import dev.architectury.event.EventResult;
import dev.ftb.mods.ftblibrary.api.sidebar.SidebarButtonCreatedEvent;
import dev.ftb.mods.ftblibrary.ui.CustomClickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public final class VoidSidebarIntegration {
    private static final ResourceLocation BUTTON_ID =
            ResourceLocation.fromNamespaceAndPath("exodus_cs2_ui", "void_portal");
    private static final ResourceLocation CLICK_TELEPORT =
            ResourceLocation.fromNamespaceAndPath("exodus_cs2_ui", "void_portal");
    private static final ResourceLocation CLICK_BIND =
            ResourceLocation.fromNamespaceAndPath("exodus_cs2_ui", "void_portal_bind");
    private static final ResourceLocation JAVD_VOID_DIM =
            ResourceLocation.fromNamespaceAndPath("javd", "void");

    private VoidSidebarIntegration() {}

    public static void init() {
        SidebarButtonCreatedEvent.EVENT.register(event -> {
            if (!BUTTON_ID.equals(event.getButton().getId())) return;
            event.getButton().addVisibilityCondition(() -> ClientCS2Cache.voidPortalUnlocked);
            event.getButton().setTooltipOverride(() -> {
                Minecraft mc = Minecraft.getInstance();
                boolean inVoid = mc.level != null && JAVD_VOID_DIM.equals(mc.level.dimension().location());
                if (inVoid) {
                    return List.of(
                            Component.literal("§dПортативный портал в Пустоту"),
                            Component.literal("§7ЛКМ: §fВернуться обратно"),
                            Component.literal("§7Shift + ЛКМ: §fСохранить точку прибытия здесь")
                    );
                }
                return List.of(
                        Component.literal("§dПортативный портал в Пустоту"),
                        Component.literal("§7ЛКМ: §fТелепортироваться в Пустоту")
                );
            });
        });

        CustomClickEvent.EVENT.register(event -> {
            if (CLICK_TELEPORT.equals(event.id())) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.getConnection() != null && ClientCS2Cache.voidPortalUnlocked) {
                    mc.setScreen(null);
                    PacketDistributor.sendToServer(new ModNetworking.C2SVoidPortalActionPayload(false));
                }
                return EventResult.interruptTrue();
            }
            if (CLICK_BIND.equals(event.id())) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.getConnection() != null && ClientCS2Cache.voidPortalUnlocked) {
                    mc.setScreen(null);
                    PacketDistributor.sendToServer(new ModNetworking.C2SVoidPortalActionPayload(true));
                }
                return EventResult.interruptTrue();
            }
            return EventResult.pass();
        });
    }
}
