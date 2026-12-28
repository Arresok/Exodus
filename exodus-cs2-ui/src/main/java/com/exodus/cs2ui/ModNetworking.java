package com.exodus.cs2ui;

import com.exodus.cs2ui.client.ExodusCS2Client;
import net.minecraft.core.particles.ParticleTypes;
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

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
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

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record C2SOpenCasePayload() implements CustomPacketPayload {
        public static final Type<C2SOpenCasePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "open_case"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SOpenCasePayload> CODEC =
                StreamCodec.unit(new C2SOpenCasePayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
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

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record C2SExchangeCoinsPayload(int tier) implements CustomPacketPayload {
        public static final Type<C2SExchangeCoinsPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "exchange_coins"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SExchangeCoinsPayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT, C2SExchangeCoinsPayload::tier,
                        C2SExchangeCoinsPayload::new
                );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record C2SDepositCoinsPayload() implements CustomPacketPayload {
        public static final Type<C2SDepositCoinsPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "deposit_coins"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SDepositCoinsPayload> CODEC =
                StreamCodec.unit(new C2SDepositCoinsPayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record C2SOpenMultiCasePayload(int count) implements CustomPacketPayload {
        public static final Type<C2SOpenMultiCasePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExodusCS2Mod.MOD_ID, "open_multi_case"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SOpenMultiCasePayload> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT, C2SOpenMultiCasePayload::count,
                        C2SOpenMultiCasePayload::new
                );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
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

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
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
    }

    public static void sendSync(ServerPlayer player, boolean openScreen, String openTab) {
        PlayerCS2Data.checkAndGrantMilestones(player);
        String json = PlayerCS2Data.buildSyncJson(player);
        PacketDistributor.sendToPlayer(player, new S2CSyncDataPayload(json, openScreen, openTab == null ? "" : openTab));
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
                    ? "Компенсация ×" + compCount + ": +" + (compCount * 1000) + " XP и +" + compCount + " миф. монет"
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
                PacketDistributor.sendToPlayer(sp, new S2CCaseResultPayload(
                        "", true, "Все 179 скинов открыты! +1000 XP и +1 виртуальная мифическая монета"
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
                sp.sendSystemMessage(Component.literal(
                        "§a[CS2] §fВнесено в виртуальный кошелёк: §a+" + total + " монет"
                ));
            }
            sendSync(sp, false, "");
        });
    }

    private static void handleExchangeCoins(C2SExchangeCoinsPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            String vKey;
            int cost;
            int reward;
            switch (payload.tier()) {
                case 0 -> { vKey = PlayerCS2Data.VCOIN_COMMON; cost = 4; reward = 1; }
                case 1 -> { vKey = PlayerCS2Data.VCOIN_RARE; cost = 2; reward = 3; }
                case 2 -> { vKey = PlayerCS2Data.VCOIN_LEGENDARY; cost = 1; reward = 5; }
                case 3 -> { vKey = PlayerCS2Data.VCOIN_MYTHIC; cost = 1; reward = 10; }
                default -> { return; }
            }
            if (!PlayerCS2Data.consumeVirtualCoin(sp, vKey, cost)) {
                sp.sendSystemMessage(Component.literal("§cНедостаточно виртуальных монет для обмена."));
                sendSync(sp, false, "");
                return;
            }
            PlayerCS2Data.addCases(sp, reward, "");
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.25f);
            sp.sendSystemMessage(Component.literal(
                    "§a[CS2] §fОбмен выполнен: §a+" + reward + " " + PlayerCS2Data.pluralCases(reward) + " §fна баланс!"
            ));
            sendSync(sp, false, "");
        });
    }
}
