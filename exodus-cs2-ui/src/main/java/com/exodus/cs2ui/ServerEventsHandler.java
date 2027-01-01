package com.exodus.cs2ui;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import com.tacz.guns.api.event.common.GunShootEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.minechestplate.mcpskins.api.UnlockSource;
import org.minechestplate.mcpskins.skin.SkinAttachment;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class ServerEventsHandler {
    private static final class PendingBroadcast {
        final UUID playerId;
        final String message;
        int ticksLeft;

        PendingBroadcast(UUID playerId, String message, int ticksLeft) {
            this.playerId = playerId;
            this.message = message;
            this.ticksLeft = ticksLeft;
        }
    }

    private static final List<PendingBroadcast> PENDING_BROADCASTS = new ArrayList<>();
    private static int serverTickCounter = 0;

    private ServerEventsHandler() {}

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.NORMAL, ServerEventsHandler::onGunHurtPre);
        bus.addListener(EventPriority.LOWEST, ServerEventsHandler::onGunShoot);
        bus.addListener(EventPriority.LOWEST, ServerEventsHandler::onGunKill);
        bus.addListener(EventPriority.NORMAL, BountyManager::onLivingIncomingDamage);
        bus.addListener(EventPriority.NORMAL, AirdropManager::onLivingIncomingDamage);
        bus.addListener(AirdropManager::onEntityJoinLevel);
        bus.addListener(AirdropManager::onRightClickBlock);
        bus.addListener(AirdropManager::onBlockBreak);
        bus.addListener(AirdropManager::onExplosionDetonate);
        bus.addListener(VoidPortalManager::onItemCrafted);
        bus.addListener(VoidPortalManager::onEntityPlaceBlock);
        bus.addListener(VoidPortalManager::onRightClickBlock);
        bus.addListener(VoidPortalManager::onRightClickItem);
        bus.addListener(EventPriority.HIGHEST, RybnadzorHandler::onIncomingDamage);
        bus.addListener(EventPriority.HIGH, RybnadzorHandler::onEntityJoinLevel);
        bus.addListener(RybnadzorHandler::onPlayerTickPre);
        bus.addListener(RybnadzorHandler::onItemToss);
        bus.addListener(RybnadzorHandler::onServerTickPost);
        bus.addListener(ServerEventsHandler::onLivingDeath);
        bus.addListener(ServerEventsHandler::onPlayerTick);
        bus.addListener(ServerEventsHandler::onPlayerLogin);
        bus.addListener(ServerEventsHandler::onPlayerLogout);
        bus.addListener((PlayerEvent.Clone e) -> {
            if (e.getOriginal() instanceof ServerPlayer oldSp && e.getEntity() instanceof ServerPlayer newSp) {
                LoadoutManager.copyOnClone(oldSp, newSp);
                VoidPortalManager.copyOnClone(oldSp, newSp);
            }
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                LoadoutManager.syncToClient(sp);
                ModNetworking.sendSync(sp, false, "");
            }
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                LoadoutManager.syncToClient(sp);
            }
        });
        bus.addListener(ServerEventsHandler::onServerTick);
        bus.addListener((ServerStoppingEvent e) -> AirdropManager.onServerStopping(e.getServer()));
        bus.addListener(ServerEventsHandler::onRegisterCommands);
    }

    public static void scheduleBroadcast(MinecraftServer server, UUID playerId, String message, int delayTicks) {
        synchronized (PENDING_BROADCASTS) {
            PENDING_BROADCASTS.add(new PendingBroadcast(playerId, message, delayTicks));
        }
    }

    private static void onGunHurtPre(EntityHurtByGunEvent.Pre event) {
        if (!event.getLogicalSide().isServer()) return;
        if (!(event.getAttacker() instanceof ServerPlayer sp)) return;

        float mult = 1.0f;
        ArsenalRank.Rank rank = ArsenalRank.forPlayer(sp);
        if (rank.dmgPct() > 0) {
            mult *= (1.0f + rank.dmgPct() / 100.0f);
        }
        ExodusBalanceConfig.BalanceData cfg = ExodusBalanceConfig.current();
        if (PlayerCS2Data.isBoostActive(sp, "stim")) {
            mult *= (1.0f + (float) (cfg.economy().boostStim().value() / 100.0));
        }
        mult *= KillstreakManager.getDamageMultiplier(sp);
        if (BountyManager.isBountyEntity(event.getHurtEntity()) || AirdropManager.isAirdropGuard(event.getHurtEntity())) {
            mult *= cfg.bounty().gunDamageMultiplier();
            if (event.isHeadShot()) {
                event.setHeadshotMultiplier(event.getHeadshotMultiplier() * cfg.bounty().headshotBonusMultiplier());
            }
            if (!event.isCanceled() && AirdropManager.isAirdropGuard(event.getHurtEntity())) {
                AirdropManager.onGuardEngaged(sp, event.getHurtEntity());
            }
        }
        if (mult != 1.0f) {
            event.setBaseAmount(event.getBaseAmount() * mult);
        }
        if (event.isHeadShot() && PlayerCS2Data.isHeadshotSoundEnabled(sp)) {
            sp.playNotifySound(ModSounds.HEADSHOT_DING.get(), SoundSource.PLAYERS, 0.85f, 1.0f);
            if (event.getHurtEntity() != null && sp.level() instanceof ServerLevel sl) {
                var e = event.getHurtEntity();
                sl.sendParticles(ParticleTypes.CRIT,
                        e.getX(), e.getY() + e.getBbHeight() * 0.85, e.getZ(),
                        6, 0.18, 0.12, 0.18, 0.08);
            }
        }
    }

    private static void onGunShoot(GunShootEvent event) {
        if (!event.getLogicalSide().isServer()) return;
        if (!(event.getShooter() instanceof ServerPlayer sp) || sp.isCreative()) return;

        ArsenalRank.Rank rank = ArsenalRank.forPlayer(sp);
        double saveChance = rank.ammoSavePct() / 100.0;
        if (PlayerCS2Data.isBoostActive(sp, "ammo_saver")) {
            saveChance += ExodusBalanceConfig.current().economy().boostAmmo().value();
        }
        saveChance = Math.min(0.50, saveChance);
        if (saveChance <= 0.0) return;

        if (ThreadLocalRandom.current().nextDouble() >= saveChance) return;

        ItemStack stack = event.getGunItemStack();
        IGun igun = IGun.getIGunOrNull(stack);
        if (igun == null) return;

        int maxMag = 30;
        try {
            ResourceLocation gid = igun.getGunId(stack);
            if (gid != null) {
                Optional<CommonGunIndex> opt = TimelessAPI.getCommonGunIndex(gid);
                if (opt.isPresent()) {
                    maxMag = Math.max(1, opt.get().getGunData().getAmmoAmount());
                }
            }
        } catch (Throwable ignored) {
        }

        int cur = igun.getCurrentAmmoCount(stack);
        if (cur >= 0 && cur < maxMag) {
            igun.setCurrentAmmoCount(stack, cur + 1);
        }
    }

    public static boolean checkKillSkins(ServerPlayer sp, String gunId, int kills) {
        SkinCatalog.Snapshot catalog = SkinCatalog.snapshot();
        List<SkinCatalog.KillSkinTier> tiers = catalog.killTiersByGun().get(gunId);
        boolean unlockedAny = false;
        if (tiers != null) {
            for (SkinCatalog.KillSkinTier tier : tiers) {
                if (kills >= tier.requiredKills() && !SkinAttachment.hasSkin(sp, tier.id())) {
                    SkinAttachment.unlockSkin(sp, tier.id(), UnlockSource.API);
                    PlayerCS2Data.recordRecentDrop(sp, tier.id());
                    unlockedAny = true;
                    sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                            SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.0f);
                    if (sp.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                                sp.getX(), sp.getY() + 1.0, sp.getZ(), 22, 0.35, 0.5, 0.35, 0.2);
                    }
                    sp.sendSystemMessage(Component.literal(
                            "§6★ [CS2 Скин] §aОткрыт скин §e" + tier.name()
                                    + " §7(за " + kills + " убийств из этого оружия)!"
                    ));
                }
            }

            if (!unlockedAny) {
                SkinCatalog.KillSkinTier next = null;
                for (SkinCatalog.KillSkinTier tier : tiers) {
                    if (!SkinAttachment.hasSkin(sp, tier.id())) {
                        next = tier;
                        break;
                    }
                }
                if (next != null && (kills == 1 || kills % 10 == 0)) {
                    sp.displayClientMessage(Component.literal(
                            "§7[CS2] §f" + kills + "/" + next.requiredKills()
                                    + " §7убийств до скина §b" + next.name()
                    ), true);
                }
            }
        }
        return unlockedAny;
    }

    private static void onGunKill(EntityKillByGunEvent event) {
        if (!event.getLogicalSide().isServer()) return;
        LivingEntity attacker = event.getAttacker();
        LivingEntity killed = event.getKilledEntity();
        if (!(attacker instanceof ServerPlayer sp) || killed == null || killed instanceof Player) return;

        // Skin Kill-FX works on any killed mob (including passive mobs for easy testing)
        KillFxHandler.onGunKill(sp, killed);

        boolean isHostile = killed instanceof Enemy;
        boolean isSturdy = killed.getMaxHealth() >= 10.0f;
        if (!isHostile && !isSturdy) return;

        String gunId = String.valueOf(event.getGunId());
        boolean doubleKills = PlayerCS2Data.isBoostActive(sp, "double_kills");
        int killDelta = doubleKills ? 2 : 1;
        int kills = PlayerCS2Data.addGunKills(sp, gunId, killDelta);
        if (event.isHeadShot()) {
            PlayerCS2Data.incrementGunHeadshots(sp, gunId);
        }

        // Arsenal Rank & Combat Boost Kill Perks
        ArsenalRank.Rank rank = ArsenalRank.forPlayer(sp);
        if (rank.xpPct() > 0) {
            int baseXp = killed.getMaxHealth() >= 60.0f ? 15 : 5;
            int bonusXp = Math.max(1, (int) Math.round(baseXp * (rank.xpPct() / 100.0)));
            sp.giveExperiencePoints(bonusXp);
        }
        if (event.isHeadShot()) {
            float heal = rank.hsHeal() + (PlayerCS2Data.isBoostActive(sp, "hunter_heal")
                    ? (float) ExodusBalanceConfig.current().economy().boostHeal().value() : 0.0f);
            if (heal > 0.0f) {
                sp.heal(heal);
            }
        }

        boolean unlockedAny = checkKillSkins(sp, gunId, kills);
        boolean contractChanged = ContractManager.onGunKill(sp, gunId, event.isHeadShot());
        boolean streakChanged = KillstreakManager.onGunKill(sp);

        ExodusBalanceConfig.EconomyConfig econ = ExodusBalanceConfig.current().economy();
        double dropChance = (doubleKills ? econ.mobCaseDropChanceDouble() : econ.mobCaseDropChance())
                * KillstreakManager.getCaseDropMultiplier(sp);
        boolean droppedCase = false;
        if (isHostile && ThreadLocalRandom.current().nextDouble() < dropChance) {
            PlayerCS2Data.addCases(sp, 1, "casesFromMobs");
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9f, 1.3f);
            sp.sendSystemMessage(Component.literal(
                    "§6★ [CS2] §a+1 виртуальный кейс CS2 §fза убийство из оружия! §7(открой на [K])"
            ));
            droppedCase = true;
        }

        if (droppedCase || unlockedAny || contractChanged || streakChanged) {
            ModNetworking.sendSync(sp, false, "");
        }
    }

    private static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide()) return;

        if (entity instanceof ServerPlayer deadPlayer) {
            KillstreakManager.reset(deadPlayer.getUUID());
            return;
        }

        // Check active Bounty target & Airdrop guards first
        BountyManager.onLivingDeath(event);
        AirdropManager.onLivingDeath(event);

        String entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        ExodusBalanceConfig.BossDropsConfig bd = ExodusBalanceConfig.current().bossDrops();
        Integer dropCount = bd.cases().get(entityId);
        ExodusBalanceConfig.CoinCost coinDrop = bd.coins().get(entityId);
        if (dropCount == null && coinDrop == null) return;

        ServerPlayer killer = null;
        if (event.getSource() != null && event.getSource().getEntity() instanceof ServerPlayer sp) {
            killer = sp;
        } else if (entity.getKillCredit() instanceof ServerPlayer sp) {
            killer = sp;
        }
        if (killer == null) return;

        StringBuilder msg = new StringBuilder("§6★ [CS2] §fЗа победу над боссом начислено: ");
        boolean hasPart = false;
        if (dropCount != null && dropCount > 0) {
            PlayerCS2Data.addCases(killer, dropCount, "casesFromBosses");
            msg.append("§d+").append(dropCount).append(" ").append(PlayerCS2Data.pluralCases(dropCount));
            hasPart = true;
        }
        if (coinDrop != null && coinDrop.amount() > 0) {
            PlayerCS2Data.addVirtualCoin(killer, coinDrop.coinKey(), coinDrop.amount());
            if (hasPart) msg.append(" §7и ");
            msg.append("§e+").append(PlayerCS2Data.formatCoinsRu(coinDrop.coinKey(), coinDrop.amount()));
        }
        msg.append(" §7(открой на [K])");

        killer.level().playSound(null, killer.getX(), killer.getY(), killer.getZ(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9f, 1.0f);
        killer.sendSystemMessage(Component.literal(msg.toString()));
        ModNetworking.sendSync(killer, false, "");
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        LoadoutManager.tickPlayer(sp);
        if (sp.tickCount % 60 == 0 && PlayerCS2Data.isBoostActive(sp, "stim")) {
            sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 0, true, false));
            sp.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false));
        }
        if (sp.tickCount % 40 == 0 && !VoidPortalManager.isUnlocked(sp)) {
            if (VoidPortalManager.checkAndSyncUnlock(sp, true)) {
                ModNetworking.sendSync(sp, false, "");
            }
        }
        if (sp.tickCount % 100 == 0) {
            if (PlayerCS2Data.checkAndGrantMilestones(sp)) {
                ModNetworking.sendSync(sp, false, "");
            }
        }
    }

    private static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            PlayerCS2Data.applyOneTimeCs2Reset(sp);
            VoidPortalManager.checkAndSyncUnlock(sp, false);
            LoadoutManager.syncToClient(sp);
            ModNetworking.sendSync(sp, false, "");
        }
    }

    private static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            BountyManager.onPlayerLogout(sp);
            KillstreakManager.reset(sp.getUUID());
            VoidPortalManager.onPlayerLogout(sp);
            RybnadzorHandler.onPlayerLogout(sp);
        }
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        serverTickCounter++;
        if (serverTickCounter % 5 == 0) {
            BountyManager.tickServer(server);
            AirdropManager.tickServer(server);
        }

        List<PendingBroadcast> ready = null;
        synchronized (PENDING_BROADCASTS) {
            Iterator<PendingBroadcast> it = PENDING_BROADCASTS.iterator();
            while (it.hasNext()) {
                PendingBroadcast pb = it.next();
                pb.ticksLeft--;
                if (pb.ticksLeft <= 0) {
                    if (ready == null) ready = new ArrayList<>();
                    ready.add(pb);
                    it.remove();
                }
            }
        }
        if (ready != null) {
            for (PendingBroadcast pb : ready) {
                server.getPlayerList().broadcastSystemMessage(Component.literal(pb.message), false);
                ServerPlayer sp = server.getPlayerList().getPlayer(pb.playerId);
                if (sp != null) {
                    sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                            SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.95f, 1.0f);
                    if (sp.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                                sp.getX(), sp.getY() + 1.0, sp.getZ(), 32, 0.4, 0.6, 0.4, 0.25);
                    }
                }
            }
        }
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("cs2")
                .executes(ctx -> openTab(ctx.getSource(), "weapons"))
                .then(Commands.literal("skins").executes(ctx -> openTab(ctx.getSource(), "skins")))
                .then(Commands.literal("cases").executes(ctx -> openTab(ctx.getSource(), "cases")))
                .then(Commands.literal("contracts").executes(ctx -> openTab(ctx.getSource(), "contracts")))
                .then(Commands.literal("bounty").executes(ctx -> openTab(ctx.getSource(), "contracts")))
                .then(Commands.literal("reload")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> handleMasterReload(ctx.getSource())))
                .then(Commands.literal("loadout")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayer();
                            if (sp == null) return 0;
                            LoadoutManager.openMenu(sp);
                            return 1;
                        }))
                .then(Commands.literal("shop")
                        .executes(ctx -> openTab(ctx.getSource(), "shop"))
                        .then(Commands.literal("reload")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> {
                                    ExodusBalanceConfig.ReloadResult res = CoinShopCatalog.reloadValidated();
                                    reportReloadResult(ctx.getSource(), res);
                                    if (res.ok()) {
                                        broadcastShopSync(ctx.getSource().getServer());
                                        return CoinShopCatalog.offers().size();
                                    }
                                    return 0;
                                }))
                        .then(Commands.literal("addhand")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("tier", StringArgumentType.word())
                                        .then(Commands.argument("cost", IntegerArgumentType.integer(1, 1000))
                                                .executes(ctx -> handleShopAddHand(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "tier"),
                                                        IntegerArgumentType.getInteger(ctx, "cost"),
                                                        null))
                                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                                        .executes(ctx -> handleShopAddHand(
                                                                ctx.getSource(),
                                                                StringArgumentType.getString(ctx, "tier"),
                                                                IntegerArgumentType.getInteger(ctx, "cost"),
                                                                StringArgumentType.getString(ctx, "name")))))))
                        .then(Commands.literal("add")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("item_id", ResourceLocationArgument.id())
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                                .then(Commands.argument("tier", StringArgumentType.word())
                                                        .then(Commands.argument("cost", IntegerArgumentType.integer(1, 1000))
                                                                .executes(ctx -> handleShopAddItem(
                                                                        ctx.getSource(),
                                                                        ResourceLocationArgument.getId(ctx, "item_id"),
                                                                        IntegerArgumentType.getInteger(ctx, "count"),
                                                                        StringArgumentType.getString(ctx, "tier"),
                                                                        IntegerArgumentType.getInteger(ctx, "cost"),
                                                                        null))
                                                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                                                        .executes(ctx -> handleShopAddItem(
                                                                                ctx.getSource(),
                                                                                ResourceLocationArgument.getId(ctx, "item_id"),
                                                                                IntegerArgumentType.getInteger(ctx, "count"),
                                                                                StringArgumentType.getString(ctx, "tier"),
                                                                                IntegerArgumentType.getInteger(ctx, "cost"),
                                                                                StringArgumentType.getString(ctx, "name")))))))))
                        .then(Commands.literal("remove")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("offer_id", StringArgumentType.word())
                                        .executes(ctx -> {
                                            String offerId = StringArgumentType.getString(ctx, "offer_id");
                                            CoinShopCatalog.Offer removed = CoinShopCatalog.removeOffer(offerId);
                                            if (removed == null) {
                                                ctx.getSource().sendFailure(Component.literal("§cТовар не найден: " + offerId));
                                                return 0;
                                            }
                                            broadcastShopSync(ctx.getSource().getServer());
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§a[CS2 Магазин] §fУдалён товар §e" + removed.nameRu()
                                                            + " §7(" + removed.id() + ")§f и синхронизирован!"
                                            ), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("list")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> handleShopList(ctx.getSource(), ""))
                                .then(Commands.argument("query", StringArgumentType.greedyString())
                                        .executes(ctx -> handleShopList(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "query"))))))
                .then(Commands.literal("buyback")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("reload")
                                .executes(ctx -> {
                                    ExodusBalanceConfig.ReloadResult res = BuybackCatalog.reloadValidated();
                                    reportReloadResult(ctx.getSource(), res);
                                    if (res.ok()) {
                                        broadcastShopSync(ctx.getSource().getServer());
                                        return BuybackCatalog.offers().size();
                                    }
                                    return 0;
                                }))
                        .then(Commands.literal("addhand")
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 256))
                                        .then(Commands.argument("tier", StringArgumentType.word())
                                                .then(Commands.argument("reward", IntegerArgumentType.integer(1, 1000))
                                                        .executes(ctx -> handleBuybackAddHand(
                                                                ctx.getSource(),
                                                                IntegerArgumentType.getInteger(ctx, "count"),
                                                                StringArgumentType.getString(ctx, "tier"),
                                                                IntegerArgumentType.getInteger(ctx, "reward"),
                                                                null))
                                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                                .executes(ctx -> handleBuybackAddHand(
                                                                        ctx.getSource(),
                                                                        IntegerArgumentType.getInteger(ctx, "count"),
                                                                        StringArgumentType.getString(ctx, "tier"),
                                                                        IntegerArgumentType.getInteger(ctx, "reward"),
                                                                        StringArgumentType.getString(ctx, "name"))))))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("offer_id", StringArgumentType.word())
                                        .executes(ctx -> {
                                            String offerId = StringArgumentType.getString(ctx, "offer_id");
                                            BuybackCatalog.BuybackOffer removed = BuybackCatalog.removeOffer(offerId);
                                            if (removed == null) {
                                                ctx.getSource().sendFailure(Component.literal("§cПозиция не найдена: " + offerId));
                                                return 0;
                                            }
                                            broadcastShopSync(ctx.getSource().getServer());
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§a[CS2 Скупка] §fУдалена позиция §e" + removed.nameRu()
                                                            + " §7(" + removed.id() + ")§f и синхронизирована!"
                                            ), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("list")
                                .executes(ctx -> handleBuybackList(ctx.getSource(), ""))
                                .then(Commands.argument("query", StringArgumentType.greedyString())
                                        .executes(ctx -> handleBuybackList(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "query"))))))
                .then(Commands.literal("market").executes(ctx -> openTab(ctx.getSource(), "shop")))
                .then(Commands.literal("stats").executes(ctx -> openTab(ctx.getSource(), "stats")))
                .then(Commands.literal("overview").executes(ctx -> openTab(ctx.getSource(), "stats")))
                .then(Commands.literal("reset")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                    int removed = PlayerCS2Data.revokeAllCs2Skins(target);
                                    ModNetworking.sendSync(target, false, "");
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "§a[CS2] §fСброшено CS2-скинов у §e" + target.getGameProfile().getName()
                                                    + "§f: §c" + removed
                                    ), true);
                                    return removed;
                                })))
                .then(Commands.literal("givecases")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 500))
                                        .executes(ctx -> {
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                            int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                            PlayerCS2Data.addCases(target, amount, "");
                                            ModNetworking.sendSync(target, false, "");
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§a[CS2] §fВыдано §a+" + amount + " " + PlayerCS2Data.pluralCases(amount)
                                                            + " §fигроку §e" + target.getGameProfile().getName()
                                            ), true);
                                            return amount;
                                        }))))
                .then(Commands.literal("givecoins")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("tier", StringArgumentType.word())
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1000))
                                                .executes(ctx -> {
                                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                                    String tier = StringArgumentType.getString(ctx, "tier").toLowerCase(Locale.ROOT);
                                                    int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                                    String vKey = switch (tier) {
                                                        case "common" -> PlayerCS2Data.VCOIN_COMMON;
                                                        case "rare" -> PlayerCS2Data.VCOIN_RARE;
                                                        case "legendary" -> PlayerCS2Data.VCOIN_LEGENDARY;
                                                        case "mythic" -> PlayerCS2Data.VCOIN_MYTHIC;
                                                        default -> null;
                                                    };
                                                    if (vKey == null) {
                                                        ctx.getSource().sendFailure(Component.literal("§cТип монет: common | rare | legendary | mythic"));
                                                        return 0;
                                                    }
                                                    PlayerCS2Data.addVirtualCoin(target, vKey, amount);
                                                    ModNetworking.sendSync(target, false, "");
                                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                                            "§a[CS2] §fВыдано §a+" + PlayerCS2Data.formatCoinsRu(vKey, amount)
                                                                    + " §fигроку §e" + target.getGameProfile().getName()
                                                    ), true);
                                                    return amount;
                                                })))))
                .then(Commands.literal("resetcd")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                    PlayerCS2Data.resetAllBountyCooldowns(target);
                                    ModNetworking.sendSync(target, false, "");
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "§a[CS2] §fПерезарядка Охоты сброшена у §e" + target.getGameProfile().getName()
                                    ), true);
                                    return 1;
                                })))
                .then(Commands.literal("airdrop")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("spawn")
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayer();
                                    ServerLevel lvl = sp != null ? sp.serverLevel() : ctx.getSource().getServer().overworld();
                                    BlockPos anchor = sp != null ? sp.blockPosition() : lvl.getSharedSpawnPos();
                                    String res = AirdropManager.spawnAirdrop(lvl, anchor, 120, 240,
                                            sp != null ? sp.getGameProfile().getName() : "Консоль");
                                    if (res.startsWith("ERROR:")) {
                                        ctx.getSource().sendFailure(Component.literal("§c" + res.substring(6)));
                                        return 0;
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal("§a[Сброс груза] §f" + res), true);
                                    return 1;
                                })
                                .then(Commands.literal("here")
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayer();
                                            if (sp == null) {
                                                ctx.getSource().sendFailure(Component.literal("§cКоманда доступна только игроку."));
                                                return 0;
                                            }
                                            String res = AirdropManager.spawnAirdrop(sp.serverLevel(), sp.blockPosition(), 30, 50,
                                                    sp.getGameProfile().getName());
                                            if (res.startsWith("ERROR:")) {
                                                ctx.getSource().sendFailure(Component.literal("§c" + res.substring(6)));
                                                return 0;
                                            }
                                            ctx.getSource().sendSuccess(() -> Component.literal("§a[Сброс груза] §f" + res), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("status")
                                .executes(ctx -> {
                                    ctx.getSource().sendSuccess(() -> Component.literal(AirdropManager.statusText()), false);
                                    return 1;
                                }))
                        .then(Commands.literal("cancel")
                                .executes(ctx -> {
                                    String res = AirdropManager.cancelAirdrop(ctx.getSource().getServer());
                                    if (res.startsWith("ERROR:")) {
                                        ctx.getSource().sendFailure(Component.literal("§c" + res.substring(6)));
                                        return 0;
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal("§a[Сброс груза] §f" + res), true);
                                    return 1;
                                }))));
        d.register(Commands.literal("cs2stats")
                .executes(ctx -> openTab(ctx.getSource(), "stats")));
    }

    private static int openTab(CommandSourceStack source, String tab) {
        ServerPlayer sp = source.getPlayer();
        if (sp == null) return 0;
        ModNetworking.sendSync(sp, true, tab);
        return 1;
    }

    private static void broadcastShopSync(MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ModNetworking.sendSync(p, false, "");
        }
    }

    private static int handleMasterReload(CommandSourceStack source) {
        ExodusBalanceConfig.ReloadResult rBal = ExodusBalanceConfig.reloadValidated();
        ExodusBalanceConfig.ReloadResult rShop = CoinShopCatalog.reloadValidated();
        ExodusBalanceConfig.ReloadResult rBuy = BuybackCatalog.reloadValidated();

        reportReloadResult(source, rBal);
        reportReloadResult(source, rShop);
        reportReloadResult(source, rBuy);

        boolean anyOk = rBal.ok() || rShop.ok() || rBuy.ok();
        if (anyOk) {
            broadcastShopSync(source.getServer());
        }
        int okCount = (rBal.ok() ? 1 : 0) + (rShop.ok() ? 1 : 0) + (rBuy.ok() ? 1 : 0);
        if (okCount == 3) {
            source.sendSuccess(() -> Component.literal("§a[CS2 Reload] §fВсе 3 конфига применены и синхронизированы игрокам!"), true);
        } else {
            source.sendFailure(Component.literal("§e[CS2 Reload] §fПрименено §a" + okCount + "/3§f — ошибочные файлы отклонены, рабочие версии сохранены."));
        }
        return okCount;
    }

    private static void reportReloadResult(CommandSourceStack source, ExodusBalanceConfig.ReloadResult res) {
        if (res.ok()) {
            source.sendSuccess(() -> Component.literal("§a✔ " + res.label() + "§f: " + res.summary()), true);
        } else {
            source.sendFailure(Component.literal("§c✖ " + res.label() + "§f: " + res.summary()));
            int shown = Math.min(5, res.errors().size());
            for (int i = 0; i < shown; i++) {
                String err = res.errors().get(i);
                source.sendFailure(Component.literal("  §c• §7" + err));
            }
            if (res.errors().size() > shown) {
                source.sendFailure(Component.literal("  §8... и ещё " + (res.errors().size() - shown) + " ош."));
            }
        }
        int wShown = Math.min(5, res.warnings().size());
        for (int i = 0; i < wShown; i++) {
            String w = res.warnings().get(i);
            source.sendSuccess(() -> Component.literal("  §e⚠ §7" + w), false);
        }
        if (res.warnings().size() > wShown) {
            source.sendSuccess(() -> Component.literal("  §8... и ещё " + (res.warnings().size() - wShown) + " пред."), false);
        }
    }

    private static int handleShopAddHand(CommandSourceStack source, String tier, int cost, String customName) {
        ServerPlayer sp = source.getPlayer();
        if (sp == null) {
            source.sendFailure(Component.literal("§cКоманда доступна только игроку."));
            return 0;
        }
        ItemStack held = sp.getMainHandItem();
        if (held.isEmpty()) {
            source.sendFailure(Component.literal("§cВозьмите предмет в основную руку!"));
            return 0;
        }
        String coinKey = CoinShopCatalog.coinKeyFromTier(tier);
        if (coinKey == null) {
            source.sendFailure(Component.literal("§cТип монет: common | rare | legendary | mythic"));
            return 0;
        }

        String itemId = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        int count = Math.max(1, Math.min(64, held.getCount()));
        String enchantId = null;
        int enchantLevel = 1;
        String displayName = (customName != null && !customName.isBlank())
                ? customName.trim()
                : held.getHoverName().getString();

        if (held.is(Items.ENCHANTED_BOOK)) {
            ItemEnchantments stored = EnchantmentHelper.getEnchantmentsForCrafting(held);
            for (Object2IntMap.Entry<Holder<Enchantment>> entry : stored.entrySet()) {
                Holder<Enchantment> holder = entry.getKey();
                enchantId = holder.unwrapKey().map(k -> k.location().toString()).orElse(null);
                enchantLevel = Math.max(1, entry.getIntValue());
                if (customName == null || customName.isBlank()) {
                    displayName = "Книга: " + Enchantment.getFullname(holder, enchantLevel).getString();
                }
                break;
            }
        }

        String offerId = CoinShopCatalog.generateOfferId(itemId);
        CoinShopCatalog.Offer offer = new CoinShopCatalog.Offer(
                offerId, itemId, count, enchantId, enchantLevel, displayName, coinKey, cost,
                CoinShopCatalog.tierIndexFromKey(coinKey)
        );
        CoinShopCatalog.addOffer(offer);
        broadcastShopSync(source.getServer());

        source.sendSuccess(() -> Component.literal(
                "§a[CS2 Магазин] §fДобавлен товар §e" + offer.nameRu()
                        + " §a×" + offer.count() + " §fза §b" + PlayerCS2Data.formatCoinsRu(offer.coinKey(), offer.cost())
                        + " §7(ID: §f" + offer.id() + "§7)"
        ), true);
        return 1;
    }

    private static int handleShopAddItem(CommandSourceStack source, ResourceLocation itemRl, int count,
                                         String tier, int cost, String customName) {
        String coinKey = CoinShopCatalog.coinKeyFromTier(tier);
        if (coinKey == null) {
            source.sendFailure(Component.literal("§cТип монет: common | rare | legendary | mythic"));
            return 0;
        }
        Item item = BuiltInRegistries.ITEM.getOptional(itemRl).orElse(Items.AIR);
        if (item == Items.AIR) {
            source.sendFailure(Component.literal("§cПредмет не найден: " + itemRl));
            return 0;
        }

        String itemId = itemRl.toString();
        int safeCount = Math.max(1, Math.min(64, count));
        String displayName = (customName != null && !customName.isBlank())
                ? customName.trim()
                : new ItemStack(item).getHoverName().getString();
        String offerId = CoinShopCatalog.generateOfferId(itemId);

        CoinShopCatalog.Offer offer = new CoinShopCatalog.Offer(
                offerId, itemId, safeCount, null, 1, displayName, coinKey, cost,
                CoinShopCatalog.tierIndexFromKey(coinKey)
        );
        CoinShopCatalog.addOffer(offer);
        broadcastShopSync(source.getServer());

        source.sendSuccess(() -> Component.literal(
                "§a[CS2 Магазин] §fДобавлен товар §e" + offer.nameRu()
                        + " §a×" + offer.count() + " §fза §b" + PlayerCS2Data.formatCoinsRu(offer.coinKey(), offer.cost())
                        + " §7(ID: §f" + offer.id() + "§7)"
        ), true);
        return 1;
    }

    private static int handleShopList(CommandSourceStack source, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<CoinShopCatalog.Offer> all = CoinShopCatalog.offers();
        List<CoinShopCatalog.Offer> matched = new ArrayList<>();
        for (CoinShopCatalog.Offer o : all) {
            if (q.isEmpty()
                    || o.id().toLowerCase(Locale.ROOT).contains(q)
                    || o.nameRu().toLowerCase(Locale.ROOT).contains(q)
                    || o.itemId().toLowerCase(Locale.ROOT).contains(q)) {
                matched.add(o);
            }
        }
        if (matched.isEmpty()) {
            source.sendSuccess(() -> Component.literal("§e[CS2 Магазин] §7Ничего не найдено (всего: " + all.size() + ")"), false);
            return 0;
        }
        int limit = Math.min(25, matched.size());
        source.sendSuccess(() -> Component.literal(
                "§a[CS2 Магазин] §fПоказано §e" + limit + "§f из §e" + matched.size()
                        + " §7(всего: " + all.size() + ", файл: config/exodus_cs2_shop.json)"
        ), false);
        for (int i = 0; i < limit; i++) {
            CoinShopCatalog.Offer o = matched.get(i);
            source.sendSuccess(() -> Component.literal(
                    "§7" + o.id() + " §f— " + o.nameRu() + " §a×" + o.count()
                            + " §8(" + PlayerCS2Data.formatCoinsRu(o.coinKey(), o.cost()) + ")"
            ), false);
        }
        return matched.size();
    }

    private static int handleBuybackAddHand(CommandSourceStack source, int count, String tier, int reward, String customName) {
        ServerPlayer sp = source.getPlayer();
        if (sp == null) {
            source.sendFailure(Component.literal("§cКоманда доступна только игроку."));
            return 0;
        }
        ItemStack held = sp.getMainHandItem();
        if (held.isEmpty()) {
            source.sendFailure(Component.literal("§cВозьмите предмет в основную руку!"));
            return 0;
        }
        String coinKey = CoinShopCatalog.coinKeyFromTier(tier);
        if (coinKey == null) {
            source.sendFailure(Component.literal("§cТип монет: common | rare | legendary | mythic"));
            return 0;
        }
        String itemId = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        int safeCount = Math.max(1, Math.min(256, count));
        String displayName = (customName != null && !customName.isBlank())
                ? customName.trim()
                : held.getHoverName().getString();
        String offerId = BuybackCatalog.generateOfferId(itemId);
        BuybackCatalog.BuybackOffer offer = new BuybackCatalog.BuybackOffer(
                offerId, itemId, safeCount, displayName, coinKey, reward,
                CoinShopCatalog.tierIndexFromKey(coinKey)
        );
        BuybackCatalog.addOffer(offer);
        broadcastShopSync(source.getServer());
        source.sendSuccess(() -> Component.literal(
                "§a[CS2 Скупка] §fДобавлена скупка §e" + offer.nameRu()
                        + " §a×" + offer.count() + " §f→ §b+" + PlayerCS2Data.formatCoinsRu(offer.coinKey(), offer.reward())
                        + " §7(ID: §f" + offer.id() + "§7)"
        ), true);
        return 1;
    }

    private static int handleBuybackList(CommandSourceStack source, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<BuybackCatalog.BuybackOffer> all = BuybackCatalog.offers();
        List<BuybackCatalog.BuybackOffer> matched = new ArrayList<>();
        for (BuybackCatalog.BuybackOffer o : all) {
            if (q.isEmpty()
                    || o.id().toLowerCase(Locale.ROOT).contains(q)
                    || o.nameRu().toLowerCase(Locale.ROOT).contains(q)
                    || o.itemId().toLowerCase(Locale.ROOT).contains(q)) {
                matched.add(o);
            }
        }
        if (matched.isEmpty()) {
            source.sendSuccess(() -> Component.literal("§e[CS2 Скупка] §7Ничего не найдено (всего: " + all.size() + ")"), false);
            return 0;
        }
        int limit = Math.min(25, matched.size());
        source.sendSuccess(() -> Component.literal(
                "§a[CS2 Скупка] §fПоказано §e" + limit + "§f из §e" + matched.size()
                        + " §7(всего: " + all.size() + ", файл: config/exodus_cs2_buyback.json)"
        ), false);
        for (int i = 0; i < limit; i++) {
            BuybackCatalog.BuybackOffer o = matched.get(i);
            source.sendSuccess(() -> Component.literal(
                    "§7" + o.id() + " §f— " + o.nameRu() + " §a×" + o.count()
                            + " §8→ +" + PlayerCS2Data.formatCoinsRu(o.coinKey(), o.reward())
            ), false);
        }
        return matched.size();
    }
}
