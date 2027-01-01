package com.exodus.cs2ui;

import com.exodus.cs2ui.client.ExodusCS2Client;
import com.exodus.cs2ui.multitool.MultitoolConfig;
import com.exodus.cs2ui.multitool.MultitoolItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.minechestplate.mcpskins.api.UnlockSource;
import org.minechestplate.mcpskins.skin.SkinAttachment;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class ModNetworking {
    private ModNetworking() {}

    public record C2SRequestSyncPayload(boolean openScreen, String openTab) implements CustomPacketPayload {
        public static final Type<C2SRequestSyncPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "request_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SRequestSyncPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.BOOL, C2SRequestSyncPayload::openScreen,
                        ByteBufCodecs.stringUtf8(32), C2SRequestSyncPayload::openTab,
                        C2SRequestSyncPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CSyncDataPayload(String json, boolean openScreen, String openTab) implements CustomPacketPayload {
        public static final Type<S2CSyncDataPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "sync_data"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CSyncDataPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(262144), S2CSyncDataPayload::json,
                        ByteBufCodecs.BOOL, S2CSyncDataPayload::openScreen,
                        ByteBufCodecs.stringUtf8(32), S2CSyncDataPayload::openTab,
                        S2CSyncDataPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SOpenCasePayload() implements CustomPacketPayload {
        public static final Type<C2SOpenCasePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "open_case"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SOpenCasePayload> CODEC =
                StreamCodec.unit(new C2SOpenCasePayload());

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CCaseResultPayload(String winnerSkinId, boolean allOwned, String message) implements CustomPacketPayload {
        public static final Type<S2CCaseResultPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "case_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CCaseResultPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(256), S2CCaseResultPayload::winnerSkinId,
                        ByteBufCodecs.BOOL, S2CCaseResultPayload::allOwned,
                        ByteBufCodecs.stringUtf8(512), S2CCaseResultPayload::message,
                        S2CCaseResultPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SExchangeCoinsPayload(int tier) implements CustomPacketPayload {
        public static final Type<C2SExchangeCoinsPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "exchange_coins"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SExchangeCoinsPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT, C2SExchangeCoinsPayload::tier,
                        C2SExchangeCoinsPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SDepositCoinsPayload() implements CustomPacketPayload {
        public static final Type<C2SDepositCoinsPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "deposit_coins"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SDepositCoinsPayload> CODEC =
                StreamCodec.unit(new C2SDepositCoinsPayload());

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SOpenMultiCasePayload(int count) implements CustomPacketPayload {
        public static final Type<C2SOpenMultiCasePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "open_multi_case"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SOpenMultiCasePayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT, C2SOpenMultiCasePayload::count,
                        C2SOpenMultiCasePayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CMultiCaseResultPayload(String winnerIdsCsv, int compCount, String message) implements CustomPacketPayload {
        public static final Type<S2CMultiCaseResultPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "multi_case_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CMultiCaseResultPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(2048), S2CMultiCaseResultPayload::winnerIdsCsv,
                        ByteBufCodecs.VAR_INT, S2CMultiCaseResultPayload::compCount,
                        ByteBufCodecs.stringUtf8(512), S2CMultiCaseResultPayload::message,
                        S2CMultiCaseResultPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // ---- New Gameplay Expansion Payloads ----
    public record C2SClaimContractPayload(int index) implements CustomPacketPayload {
        public static final Type<C2SClaimContractPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "claim_contract"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SClaimContractPayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, C2SClaimContractPayload::index, C2SClaimContractPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SRerollContractPayload(int index) implements CustomPacketPayload {
        public static final Type<C2SRerollContractPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "reroll_contract"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SRerollContractPayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, C2SRerollContractPayload::index, C2SRerollContractPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SStartBountyPayload(int tier, boolean payBypass) implements CustomPacketPayload {
        public static final Type<C2SStartBountyPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "start_bounty"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SStartBountyPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT, C2SStartBountyPayload::tier,
                        ByteBufCodecs.BOOL, C2SStartBountyPayload::payBypass,
                        C2SStartBountyPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SCancelBountyPayload() implements CustomPacketPayload {
        public static final Type<C2SCancelBountyPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "cancel_bounty"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SCancelBountyPayload> CODEC =
                StreamCodec.unit(new C2SCancelBountyPayload());

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SBuyBlackMarketPayload(int slot) implements CustomPacketPayload {
        public static final Type<C2SBuyBlackMarketPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "buy_black_market"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SBuyBlackMarketPayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, C2SBuyBlackMarketPayload::slot, C2SBuyBlackMarketPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SRerollBlackMarketPayload() implements CustomPacketPayload {
        public static final Type<C2SRerollBlackMarketPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "reroll_black_market"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SRerollBlackMarketPayload> CODEC =
                StreamCodec.unit(new C2SRerollBlackMarketPayload());

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SBuyShopItemPayload(String itemId, int quantity) implements CustomPacketPayload {
        public static final Type<C2SBuyShopItemPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "buy_shop_item"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SBuyShopItemPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(128), C2SBuyShopItemPayload::itemId,
                        ByteBufCodecs.VAR_INT, C2SBuyShopItemPayload::quantity,
                        C2SBuyShopItemPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SSellAllBuybackPayload(List<String> offerIds) implements CustomPacketPayload {
        public static final Type<C2SSellAllBuybackPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "sell_all_buyback"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SSellAllBuybackPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(256)), C2SSellAllBuybackPayload::offerIds,
                        C2SSellAllBuybackPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SToggleKillFxPayload() implements CustomPacketPayload {
        public static final Type<C2SToggleKillFxPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "toggle_kill_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SToggleKillFxPayload> CODEC =
                StreamCodec.unit(new C2SToggleKillFxPayload());

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SToggleHeadshotSoundPayload() implements CustomPacketPayload {
        public static final Type<C2SToggleHeadshotSoundPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "toggle_hs_sound"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SToggleHeadshotSoundPayload> CODEC =
                StreamCodec.unit(new C2SToggleHeadshotSoundPayload());

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SLoadoutActionPayload(int action) implements CustomPacketPayload {
        public static final Type<C2SLoadoutActionPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "loadout_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SLoadoutActionPayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, C2SLoadoutActionPayload::action, C2SLoadoutActionPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SOpenLoadoutPayload() implements CustomPacketPayload {
        public static final Type<C2SOpenLoadoutPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "open_loadout"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SOpenLoadoutPayload> CODEC =
                StreamCodec.unit(new C2SOpenLoadoutPayload());

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CLoadoutStatePayload(CompoundTag tag) implements CustomPacketPayload {
        public static final Type<S2CLoadoutStatePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "loadout_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CLoadoutStatePayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.COMPOUND_TAG, S2CLoadoutStatePayload::tag,
                        S2CLoadoutStatePayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SToggleLoadoutHudPayload() implements CustomPacketPayload {
        public static final Type<C2SToggleLoadoutHudPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "toggle_loadout_hud"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SToggleLoadoutHudPayload> CODEC =
                StreamCodec.unit(new C2SToggleLoadoutHudPayload());

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CActionFeedbackPayload(String message, boolean error) implements CustomPacketPayload {
        public static final Type<S2CActionFeedbackPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "action_feedback"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CActionFeedbackPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(512), S2CActionFeedbackPayload::message,
                        ByteBufCodecs.BOOL, S2CActionFeedbackPayload::error,
                        S2CActionFeedbackPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SVoidPortalActionPayload(boolean bindAnchor) implements CustomPacketPayload {
        public static final Type<C2SVoidPortalActionPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "void_portal_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SVoidPortalActionPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.BOOL, C2SVoidPortalActionPayload::bindAnchor,
                        C2SVoidPortalActionPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SAE2EmiFillPayload(String recipeId, List<ItemStack> templates, int amount, boolean craftMissing) implements CustomPacketPayload {
        public static final Type<C2SAE2EmiFillPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "ae2_emi_fill"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SAE2EmiFillPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(256), C2SAE2EmiFillPayload::recipeId,
                        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(9)), C2SAE2EmiFillPayload::templates,
                        ByteBufCodecs.VAR_INT, C2SAE2EmiFillPayload::amount,
                        ByteBufCodecs.BOOL, C2SAE2EmiFillPayload::craftMissing,
                        C2SAE2EmiFillPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record C2SUpdateMultitoolConfigPayload(MultitoolConfig config) implements CustomPacketPayload {
        public static final Type<C2SUpdateMultitoolConfigPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "update_multitool_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SUpdateMultitoolConfigPayload> CODEC =
                StreamCodec.composite(
                        MultitoolConfig.STREAM_CODEC, C2SUpdateMultitoolConfigPayload::config,
                        C2SUpdateMultitoolConfigPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar("1");
        reg.playToServer(C2SRequestSyncPayload.TYPE, C2SRequestSyncPayload.CODEC, ModNetworking::handleRequestSync);
        reg.playToClient(S2CSyncDataPayload.TYPE, S2CSyncDataPayload.CODEC, ModNetworking::handleSyncClient);
        reg.playToServer(C2SOpenCasePayload.TYPE, C2SOpenCasePayload.CODEC, ModNetworking::handleOpenCase);
        reg.playToClient(S2CCaseResultPayload.TYPE, S2CCaseResultPayload.CODEC, ModNetworking::handleCaseResultClient);
        reg.playToServer(C2SOpenMultiCasePayload.TYPE, C2SOpenMultiCasePayload.CODEC, ModNetworking::handleOpenMultiCase);
        reg.playToClient(S2CMultiCaseResultPayload.TYPE, S2CMultiCaseResultPayload.CODEC, ModNetworking::handleMultiCaseResultClient);
        reg.playToServer(C2SExchangeCoinsPayload.TYPE, C2SExchangeCoinsPayload.CODEC, ModNetworking::handleExchangeCoins);
        reg.playToServer(C2SDepositCoinsPayload.TYPE, C2SDepositCoinsPayload.CODEC, ModNetworking::handleDepositCoins);

        reg.playToServer(C2SClaimContractPayload.TYPE, C2SClaimContractPayload.CODEC, ModNetworking::handleClaimContract);
        reg.playToServer(C2SRerollContractPayload.TYPE, C2SRerollContractPayload.CODEC, ModNetworking::handleRerollContract);
        reg.playToServer(C2SStartBountyPayload.TYPE, C2SStartBountyPayload.CODEC, ModNetworking::handleStartBounty);
        reg.playToServer(C2SCancelBountyPayload.TYPE, C2SCancelBountyPayload.CODEC, ModNetworking::handleCancelBounty);
        reg.playToServer(C2SBuyBlackMarketPayload.TYPE, C2SBuyBlackMarketPayload.CODEC, ModNetworking::handleBuyBlackMarket);
        reg.playToServer(C2SRerollBlackMarketPayload.TYPE, C2SRerollBlackMarketPayload.CODEC, ModNetworking::handleRerollBlackMarket);
        reg.playToServer(C2SBuyShopItemPayload.TYPE, C2SBuyShopItemPayload.CODEC, ModNetworking::handleBuyShopItem);
        reg.playToServer(C2SSellAllBuybackPayload.TYPE, C2SSellAllBuybackPayload.CODEC, ModNetworking::handleSellAllBuyback);
        reg.playToServer(C2SToggleKillFxPayload.TYPE, C2SToggleKillFxPayload.CODEC, ModNetworking::handleToggleKillFx);
        reg.playToServer(C2SToggleHeadshotSoundPayload.TYPE, C2SToggleHeadshotSoundPayload.CODEC, ModNetworking::handleToggleHeadshotSound);
        reg.playToServer(C2SLoadoutActionPayload.TYPE, C2SLoadoutActionPayload.CODEC, ModNetworking::handleLoadoutAction);
        reg.playToServer(C2SOpenLoadoutPayload.TYPE, C2SOpenLoadoutPayload.CODEC, ModNetworking::handleOpenLoadout);
        reg.playToClient(S2CLoadoutStatePayload.TYPE, S2CLoadoutStatePayload.CODEC, ModNetworking::handleLoadoutStateClient);
        reg.playToServer(C2SToggleLoadoutHudPayload.TYPE, C2SToggleLoadoutHudPayload.CODEC, ModNetworking::handleToggleLoadoutHud);
        reg.playToClient(S2CActionFeedbackPayload.TYPE, S2CActionFeedbackPayload.CODEC, ModNetworking::handleActionFeedbackClient);
        reg.playToServer(C2SVoidPortalActionPayload.TYPE, C2SVoidPortalActionPayload.CODEC, ModNetworking::handleVoidPortalAction);
        reg.playToServer(C2SAE2EmiFillPayload.TYPE, C2SAE2EmiFillPayload.CODEC, ModNetworking::handleAE2EmiFill);
        reg.playToServer(C2SUpdateMultitoolConfigPayload.TYPE, C2SUpdateMultitoolConfigPayload.CODEC, ModNetworking::handleUpdateMultitoolConfig);
    }

    public static void sendSync(ServerPlayer player, boolean openScreen, String openTab) {
        PlayerCS2Data.checkAndGrantMilestones(player);
        String json = PlayerCS2Data.buildSyncJson(player);
        PacketDistributor.sendToPlayer(player, new S2CSyncDataPayload(json, openScreen, openTab == null ? "" : openTab));
    }

    private static void sendFeedback(ServerPlayer sp, String rawResult) {
        if (rawResult == null || rawResult.isBlank()) return;
        boolean isErr = rawResult.startsWith("ERROR:");
        String msg = isErr ? rawResult.substring(6) : rawResult;
        PacketDistributor.sendToPlayer(sp, new S2CActionFeedbackPayload(msg, isErr));
    }

    private static void handleRequestSync(C2SRequestSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                sendSync(sp, payload.openScreen(), payload.openTab());
            }
        });
    }

    private static void handleSyncClient(S2CSyncDataPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                ExodusCS2Client.handleSync(payload.json(), payload.openScreen(), payload.openTab());
            }
        });
    }

    private static void handleCaseResultClient(S2CCaseResultPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                ExodusCS2Client.handleCaseResult(payload.winnerSkinId(), payload.allOwned(), payload.message());
            }
        });
    }

    private static void handleMultiCaseResultClient(S2CMultiCaseResultPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                ExodusCS2Client.handleMultiCaseResult(payload.winnerIdsCsv(), payload.compCount(), payload.message());
            }
        });
    }

    private static void handleActionFeedbackClient(S2CActionFeedbackPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                ExodusCS2Client.handleActionFeedback(payload.message(), payload.error());
            }
        });
    }

    private static void handleClaimContract(C2SClaimContractPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            String res = ContractManager.claim(sp, payload.index());
            sendFeedback(sp, res);
            sendSync(sp, false, "");
        });
    }

    private static void handleRerollContract(C2SRerollContractPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            String res = ContractManager.rerollDaily(sp, payload.index());
            sendFeedback(sp, res);
            sendSync(sp, false, "");
        });
    }

    private static void handleStartBounty(C2SStartBountyPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            String res = BountyManager.startBounty(sp, payload.tier(), payload.payBypass());
            sendFeedback(sp, res);
            sendSync(sp, false, "");
        });
    }

    private static void handleCancelBounty(C2SCancelBountyPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            String res = BountyManager.cancelBounty(sp);
            sendFeedback(sp, res);
            sendSync(sp, false, "");
        });
    }

    private static void handleBuyBlackMarket(C2SBuyBlackMarketPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            String res = ShopManager.buyBlackMarket(sp, payload.slot());
            sendFeedback(sp, res);
            sendSync(sp, false, "");
        });
    }

    private static void handleRerollBlackMarket(C2SRerollBlackMarketPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            String res = ShopManager.rerollBlackMarket(sp);
            sendFeedback(sp, res);
            sendSync(sp, false, "");
        });
    }

    private static void handleBuyShopItem(C2SBuyShopItemPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            String res = ShopManager.buyShopItem(sp, payload.itemId(), payload.quantity());
            sendFeedback(sp, res);
            sendSync(sp, false, "");
        });
    }

    private static void handleSellAllBuyback(C2SSellAllBuybackPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            String res = ShopManager.sellAllBuyback(sp, payload.offerIds());
            sendFeedback(sp, res);
            sendSync(sp, false, "");
        });
    }

    private static void handleToggleKillFx(C2SToggleKillFxPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            boolean next = !PlayerCS2Data.isKillFxEnabled(sp);
            PlayerCS2Data.setKillFxEnabled(sp, next);
            sendFeedback(sp, next ? "Kill-FX для Тайных скинов: ВКЛ" : "Kill-FX для Тайных скинов: ВЫКЛ");
            sendSync(sp, false, "");
        });
    }

    private static void handleToggleHeadshotSound(C2SToggleHeadshotSoundPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            boolean next = !PlayerCS2Data.isHeadshotSoundEnabled(sp);
            PlayerCS2Data.setHeadshotSoundEnabled(sp, next);
            sendFeedback(sp, next ? "Звук хэдшота: ВКЛ" : "Звук хэдшота: ВЫКЛ");
            sendSync(sp, false, "");
        });
    }

    private static void handleLoadoutAction(C2SLoadoutActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                LoadoutManager.handleSlotAction(sp, payload.action());
            }
        });
    }

    private static void handleOpenLoadout(C2SOpenLoadoutPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                LoadoutManager.openMenu(sp);
            }
        });
    }

    public static void sendLoadoutSync(ServerPlayer player, CompoundTag tag) {
        if (player == null || tag == null) return;
        PacketDistributor.sendToPlayer(player, new S2CLoadoutStatePayload(tag));
    }

    private static void handleLoadoutStateClient(S2CLoadoutStatePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                ExodusCS2Client.handleLoadoutState(payload.tag());
            }
        });
    }

    private static void handleToggleLoadoutHud(C2SToggleLoadoutHudPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            boolean next = !LoadoutManager.isHudEnabled(sp);
            LoadoutManager.setHudEnabled(sp, next);
            sendFeedback(sp, next ? "HUD слотов оружия: ВКЛ" : "HUD слотов оружия: ВЫКЛ");
            sendSync(sp, false, "");
        });
    }

    private static void handleOpenMultiCase(C2SOpenMultiCasePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            int req = Math.max(1, Math.min(5, payload.count()));
            SkinCatalog.Snapshot catalog = SkinCatalog.snapshot();
            List<String> wonIds = new ArrayList<>();
            List<String> wonNames = new ArrayList<>();
            int compCount = 0;

            for (int i = 0; i < req; i++) {
                if (!PlayerCS2Data.consumeCase(sp)) break;

                List<SkinCatalog.SkinInfo> pool = new ArrayList<>();
                for (SkinCatalog.SkinInfo s : catalog.casePool()) {
                    if (!SkinAttachment.hasSkin(sp, s.id())) {
                        pool.add(s);
                    }
                }
                if (pool.isEmpty()) {
                    for (SkinCatalog.SkinInfo s : catalog.allCs2Skins()) {
                        if (!SkinAttachment.hasSkin(sp, s.id())) {
                            pool.add(s);
                        }
                    }
                }

                if (pool.isEmpty()) {
                    sp.giveExperiencePoints(1000);
                    PlayerCS2Data.addVirtualCoin(sp, PlayerCS2Data.VCOIN_MYTHIC, 1);
                    compCount++;
                } else {
                    SkinCatalog.SkinInfo winner = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
                    SkinAttachment.unlockSkin(sp, winner.id(), UnlockSource.API);
                    PlayerCS2Data.recordRecentDrop(sp, winner.id());
                    wonIds.add(winner.id());
                    wonNames.add(winner.name());
                }
            }

            if (wonIds.isEmpty() && compCount == 0) {
                sendSync(sp, false, "");
                return;
            }

            if (!wonIds.isEmpty()) {
                String msg = "§c★ [Кейс CS2 ×" + wonIds.size() + "] §e" + sp.getGameProfile().getName()
                        + " §fвыбил(а): §6" + String.join("§f, §6", wonNames) + "§f!";
                sp.server.getPlayerList().broadcastSystemMessage(Component.literal(msg), false);
                sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.95f, 1.0f);
                if (sp.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                            sp.getX(), sp.getY() + 1.0, sp.getZ(), 32, 0.4, 0.6, 0.4, 0.25);
                }
            } else {
                sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 1.2f);
            }

            String summary = compCount > 0
                    ? "Компенсация ×" + compCount + ": +" + (compCount * 1000) + " XP и +" + PlayerCS2Data.formatCoinsRu(PlayerCS2Data.VCOIN_MYTHIC, compCount)
                    : "";
            PacketDistributor.sendToPlayer(sp, new S2CMultiCaseResultPayload(
                    String.join(",", wonIds), compCount, summary
            ));
            sendSync(sp, false, "");
        });
    }

    private static void handleOpenCase(C2SOpenCasePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (!PlayerCS2Data.consumeCase(sp)) {
                sendSync(sp, false, "");
                return;
            }

            SkinCatalog.Snapshot catalog = SkinCatalog.snapshot();
            List<SkinCatalog.SkinInfo> pool = new ArrayList<>();
            for (SkinCatalog.SkinInfo s : catalog.casePool()) {
                if (!SkinAttachment.hasSkin(sp, s.id())) {
                    pool.add(s);
                }
            }
            if (pool.isEmpty()) {
                for (SkinCatalog.SkinInfo s : catalog.allCs2Skins()) {
                    if (!SkinAttachment.hasSkin(sp, s.id())) {
                        pool.add(s);
                    }
                }
            }

            if (pool.isEmpty()) {
                sp.giveExperiencePoints(1000);
                PlayerCS2Data.addVirtualCoin(sp, PlayerCS2Data.VCOIN_MYTHIC, 1);
                sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 1.2f);
                int totalSkins = catalog.allCs2Skins().size();
                PacketDistributor.sendToPlayer(sp, new S2CCaseResultPayload(
                        "", true, "Все " + totalSkins + " скинов открыты! +1000 XP и +1 виртуальная мифическая монета"
                ));
                sendSync(sp, false, "");
                return;
            }

            SkinCatalog.SkinInfo winner = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
            SkinAttachment.unlockSkin(sp, winner.id(), UnlockSource.API);
            PlayerCS2Data.recordRecentDrop(sp, winner.id());

            boolean isCovert = "legendary".equalsIgnoreCase(winner.rarityId());
            String label = isCovert ? "§c§lТАЙНОЕ§f" : "§d§lСКИН§f";
            String msg = "§c★ [Кейс CS2] §e" + sp.getGameProfile().getName()
                    + " §fвыбил(а) " + label + ": §6" + winner.name() + "§f!";
            ServerEventsHandler.scheduleBroadcast(sp.server, sp.getUUID(), msg, 78);

            PacketDistributor.sendToPlayer(sp, new S2CCaseResultPayload(winner.id(), false, ""));
            sendSync(sp, false, "");
        });
    }

    private static void handleDepositCoins(C2SDepositCoinsPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            int[] dep = PlayerCS2Data.depositAllPhysicalCoins(sp);
            int total = dep[0] + dep[1] + dep[2] + dep[3];
            if (total > 0) {
                sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.25f);
                sendFeedback(sp, "Внесено в виртуальный кошелёк: +" + total + " монет");
            }
            sendSync(sp, false, "");
        });
    }

    private static void handleExchangeCoins(C2SExchangeCoinsPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            var tiers = ExodusBalanceConfig.current().economy().coinToCases();
            int idx = payload.tier();
            if (idx < 0 || idx >= tiers.size()) return;
            ExodusBalanceConfig.CoinCaseTier tier = tiers.get(idx);
            if (!PlayerCS2Data.consumeVirtualCoin(sp, tier.coinKey(), tier.cost())) {
                sendFeedback(sp, "ERROR:Недостаточно виртуальных монет для обмена.");
                sendSync(sp, false, "");
                return;
            }
            PlayerCS2Data.addCases(sp, tier.rewardCases(), "");
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.25f);
            sendFeedback(sp, "Обмен выполнен: +" + tier.rewardCases() + " " + PlayerCS2Data.pluralCases(tier.rewardCases()) + " на баланс!");
            sendSync(sp, false, "");
        });
    }

    private static void handleVoidPortalAction(C2SVoidPortalActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                VoidPortalManager.handlePortalAction(sp, payload.bindAnchor());
            }
        });
    }

    private static void handleAE2EmiFill(C2SAE2EmiFillPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                AE2EmiFillHandler.handleFill(sp, payload.recipeId(), payload.templates(), payload.amount(), payload.craftMissing());
            }
        });
    }

    private static void handleUpdateMultitoolConfig(C2SUpdateMultitoolConfigPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            ItemStack target = sp.getMainHandItem();
            if (!(target.getItem() instanceof MultitoolItem)) {
                target = sp.getOffhandItem();
            }
            if (!(target.getItem() instanceof MultitoolItem tool)) return;
            MultitoolConfig sanitized = payload.config().clampedFor(tool.getMultitoolTier());
            target.set(ModDataComponents.MULTITOOL_CONFIG.get(), sanitized);
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.35f, 1.25f);
        });
    }
}
