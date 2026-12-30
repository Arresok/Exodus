package com.exodus.cs2ui;

import appeng.api.config.Actionable;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.storage.IStorageService;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.helpers.ICraftingGridMenu;
import appeng.items.storage.ViewCellItem;
import appeng.me.storage.NullInventory;
import appeng.menu.me.items.CraftingTermMenu;
import appeng.menu.slot.CraftingTermSlot;
import appeng.util.CraftingRecipeUtil;
import appeng.util.prioritylist.IPartitionList;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public final class AE2EmiFillHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("exodus_cs2_ui");
    private record CraftCap(int remaining, ItemStack expectedOutput) {}

    private static final Map<ICraftingGridMenu, CraftCap> ACTIVE_CAPS =
            Collections.synchronizedMap(new WeakHashMap<>());

    public static final ThreadLocal<Boolean> SUPPRESS_REFILL =
            ThreadLocal.withInitial(() -> Boolean.FALSE);

    private AE2EmiFillHandler() {}

    public static void clearCap(ICraftingGridMenu menu) {
        if (menu != null) {
            ACTIVE_CAPS.remove(menu);
        }
    }

    public static int getCap(ICraftingGridMenu menu, ItemStack currentOutput) {
        if (menu == null || currentOutput == null || currentOutput.isEmpty()) return 0;
        CraftCap cap = ACTIVE_CAPS.get(menu);
        if (cap == null) return 0;
        if (cap.remaining() <= 0 || !ItemStack.isSameItemSameComponents(cap.expectedOutput(), currentOutput)) {
            ACTIVE_CAPS.remove(menu);
            return 0;
        }
        return cap.remaining();
    }

    public static void consumeCap(ICraftingGridMenu menu, int crafted) {
        if (menu == null || crafted <= 0) return;
        CraftCap cap = ACTIVE_CAPS.get(menu);
        if (cap == null) return;
        int left = cap.remaining() - crafted;
        if (left <= 0) {
            ACTIVE_CAPS.remove(menu);
        } else {
            ACTIVE_CAPS.put(menu, new CraftCap(left, cap.expectedOutput()));
        }
    }

    public static void handleFill(
            ServerPlayer player,
            String recipeIdStr,
            List<ItemStack> templates,
            int requestedAmount,
            boolean craftMissing
    ) {
        if (!(player.containerMenu instanceof CraftingTermMenu menu)) return;
        try {
            handleFillInternal(player, menu, recipeIdStr, templates, requestedAmount, craftMissing);
        } catch (Throwable t) {
            LOGGER.error("[ExodusCS2] AE2EmiFillHandler.handleFill failed", t);
        }
    }

    private static void handleFillInternal(
            ServerPlayer player,
            CraftingTermMenu menu,
            String recipeIdStr,
            List<ItemStack> templates,
            int requestedAmount,
            boolean craftMissing
    ) {
        clearCap(menu);

        NonNullList<Ingredient> ingredients = resolveIngredients(player, recipeIdStr, templates);
        boolean anyIngredient = false;
        for (Ingredient ing : ingredients) {
            if (!ing.isEmpty()) {
                anyIngredient = true;
                break;
            }
        }
        if (!anyIngredient) return;

        IEnergySource energy = menu.getEnergySource();
        IActionSource src = menu.getActionSource();
        IGridNode node = menu.getGridNode();
        ICraftingService craftingService = null;
        IStorageService storageService = null;
        MEStorage storage = NullInventory.of();
        if (node != null && menu.getLinkStatus().connected()) {
            craftingService = node.getGrid().getCraftingService();
            storageService = node.getGrid().getStorageService();
            storage = storageService.getInventory();
        }
        IPartitionList filter = ViewCellItem.createItemFilter(menu.getViewCells());
        InternalInventory craftMatrix = menu.getCraftingMatrix();
        Inventory inv = player.getInventory();

        // 1. Return existing crafting matrix items to ME storage or player inventory
        for (int i = 0; i < craftMatrix.size(); i++) {
            ItemStack existing = craftMatrix.getStackInSlot(i);
            if (existing.isEmpty()) continue;
            ItemStack rem = existing.copy();
            AEItemKey key = AEItemKey.of(rem);
            if (key != null && storageService != null) {
                long inserted = StorageHelper.poweredInsert(energy, storage, key, rem.getCount(), src);
                if (inserted > 0) {
                    rem.shrink((int) inserted);
                }
            }
            if (!rem.isEmpty()) {
                inv.add(rem);
            }
            craftMatrix.setItemDirect(i, rem.isEmpty() ? ItemStack.EMPTY : rem);
        }

        // 2. Refresh available ME inventory after returning grid items
        KeyCounter available = storageService != null ? storage.getAvailableStacks() : new KeyCounter();

        // 3. Simulate maximum balanced batches (capped at requestedAmount and 64 per slot)
        int clampedRequest = Math.max(1, Math.min(requestedAmount, 2304));
        int gridCap = Math.min(clampedRequest, 64);

        Map<AEItemKey, Long> simMeUsed = new HashMap<>();
        int[] simInvUsed = new int[inv.items.size()];
        int balancedBatches = 0;

        for (int batch = 1; batch <= gridCap; batch++) {
            boolean ok = true;
            for (int i = 0; i < 9 && i < craftMatrix.size(); i++) {
                if (!craftMatrix.getStackInSlot(i).isEmpty()) continue;
                Ingredient ing = ingredients.get(i);
                if (ing.isEmpty()) continue;

                AEItemKey matchedKey = findSimulatedMeKey(ing, filter, available, simMeUsed);
                if (matchedKey != null) {
                    int maxSz = matchedKey.toStack(1).getMaxStackSize();
                    gridCap = Math.min(gridCap, maxSz);
                    if (batch > gridCap) {
                        ok = false;
                        break;
                    }
                    simMeUsed.merge(matchedKey, 1L, Long::sum);
                    continue;
                }

                int invIdx = findSimulatedInvSlot(menu, inv, ing, simInvUsed);
                if (invIdx >= 0) {
                    int maxSz = inv.items.get(invIdx).getMaxStackSize();
                    gridCap = Math.min(gridCap, maxSz);
                    if (batch > gridCap) {
                        ok = false;
                        break;
                    }
                    simInvUsed[invIdx]++;
                    continue;
                }

                ok = false;
                break;
            }
            if (!ok) break;
            balancedBatches = batch;
        }

        // 4. Fill crafting matrix
        if (balancedBatches >= 1) {
            for (int i = 0; i < 9 && i < craftMatrix.size(); i++) {
                if (!craftMatrix.getStackInSlot(i).isEmpty()) continue;
                Ingredient ing = ingredients.get(i);
                if (ing.isEmpty()) continue;

                ItemStack extracted = extractBatchForSlot(
                        menu, inv, energy, storage, src, filter, available, ing, balancedBatches
                );
                if (!extracted.isEmpty()) {
                    craftMatrix.setItemDirect(i, extracted);
                }
            }
        } else {
            // Partial fill (1 per available slot), optionally auto-craft missing on Ctrl
            Map<AEItemKey, List<Integer>> missingSlots = new LinkedHashMap<>();
            for (int i = 0; i < 9 && i < craftMatrix.size(); i++) {
                if (!craftMatrix.getStackInSlot(i).isEmpty()) continue;
                Ingredient ing = ingredients.get(i);
                if (ing.isEmpty()) continue;

                ItemStack extracted = extractBatchForSlot(
                        menu, inv, energy, storage, src, filter, available, ing, 1
                );
                if (!extracted.isEmpty()) {
                    craftMatrix.setItemDirect(i, extracted);
                } else if (craftMissing && craftingService != null) {
                    final int slotIdx = i;
                    findCraftableKey(ing, craftingService).ifPresent(k ->
                            missingSlots.computeIfAbsent(k, x -> new ArrayList<>()).add(slotIdx)
                    );
                }
            }
            if (!missingSlots.isEmpty()) {
                List<ICraftingGridMenu.AutoCraftEntry> entries = new ArrayList<>();
                for (Map.Entry<AEItemKey, List<Integer>> e : missingSlots.entrySet()) {
                    entries.add(new ICraftingGridMenu.AutoCraftEntry(e.getKey(), e.getValue()));
                }
                menu.startAutoCrafting(entries);
            }
        }

        inv.setChanged();
        menu.slotsChanged(craftMatrix.toContainer());

        // 5. Store exact craft cap if output slot produced a valid recipe result
        for (Slot slot : menu.slots) {
            if (slot instanceof CraftingTermSlot outSlot) {
                ItemStack out = outSlot.getItem();
                if (!out.isEmpty()) {
                    ACTIVE_CAPS.put(menu, new CraftCap(clampedRequest, out.copy()));
                }
                break;
            }
        }

        menu.broadcastChanges();
    }

    private static NonNullList<Ingredient> resolveIngredients(
            ServerPlayer player,
            String recipeIdStr,
            List<ItemStack> templates
    ) {
        if (recipeIdStr != null && !recipeIdStr.isBlank()) {
            ResourceLocation rl = ResourceLocation.tryParse(recipeIdStr);
            if (rl != null) {
                Optional<RecipeHolder<?>> opt = player.level().getRecipeManager().byKey(rl);
                if (opt.isPresent()) {
                    try {
                        NonNullList<Ingredient> resolved = CraftingRecipeUtil.ensure3by3CraftingMatrix(opt.get().value());
                        if (resolved.size() >= 9) {
                            return resolved;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        NonNullList<Ingredient> list = NonNullList.withSize(9, Ingredient.EMPTY);
        if (templates != null) {
            for (int i = 0; i < Math.min(9, templates.size()); i++) {
                ItemStack st = templates.get(i);
                if (st != null && !st.isEmpty()) {
                    list.set(i, Ingredient.of(st));
                }
            }
        }
        return list;
    }

    private static AEItemKey findSimulatedMeKey(
            Ingredient ing,
            IPartitionList filter,
            KeyCounter available,
            Map<AEItemKey, Long> simMeUsed
    ) {
        AEItemKey best = null;
        long bestCount = 0L;
        for (Object2LongMap.Entry<AEKey> entry : available) {
            if (!(entry.getKey() instanceof AEItemKey itemKey)) continue;
            if (filter != null && !filter.isEmpty() && !filter.isListed(itemKey)) continue;
            if (!itemKey.matches(ing)) continue;
            long remaining = entry.getLongValue() - simMeUsed.getOrDefault(itemKey, 0L);
            if (remaining > bestCount) {
                bestCount = remaining;
                best = itemKey;
            }
        }
        return best;
    }

    private static int findSimulatedInvSlot(
            CraftingTermMenu menu,
            Inventory inv,
            Ingredient ing,
            int[] simInvUsed
    ) {
        for (int i = 0; i < inv.items.size(); i++) {
            if (menu.isPlayerInventorySlotLocked(i)) continue;
            ItemStack st = inv.items.get(i);
            if (st.isEmpty()) continue;
            if (st.getCount() - simInvUsed[i] <= 0) continue;
            if (ing.test(st)) {
                return i;
            }
        }
        return -1;
    }

    private static ItemStack extractBatchForSlot(
            CraftingTermMenu menu,
            Inventory inv,
            IEnergySource energy,
            MEStorage storage,
            IActionSource src,
            IPartitionList filter,
            KeyCounter available,
            Ingredient ing,
            int wantCount
    ) {
        // Choose best matching AEItemKey from ME storage
        List<AEItemKey> candidates = new ArrayList<>();
        for (Object2LongMap.Entry<AEKey> entry : available) {
            if (!(entry.getKey() instanceof AEItemKey itemKey)) continue;
            if (entry.getLongValue() <= 0L) continue;
            if (filter != null && !filter.isEmpty() && !filter.isListed(itemKey)) continue;
            if (itemKey.matches(ing)) {
                candidates.add(itemKey);
            }
        }
        candidates.sort((a, b) -> Long.compare(available.get(b), available.get(a)));

        ItemStack result = ItemStack.EMPTY;
        int remaining = wantCount;

        for (AEItemKey key : candidates) {
            long ext = StorageHelper.poweredExtraction(energy, storage, key, remaining, src, Actionable.MODULATE);
            if (ext > 0L) {
                available.remove(key, ext);
                result = key.toStack((int) ext);
                remaining -= (int) ext;
                break;
            }
        }

        // Top up from player inventory (must match item & components if partially filled from ME)
        if (remaining > 0) {
            for (int i = 0; i < inv.items.size() && remaining > 0; i++) {
                if (menu.isPlayerInventorySlotLocked(i)) continue;
                ItemStack st = inv.items.get(i);
                if (st.isEmpty()) continue;
                boolean matches = result.isEmpty()
                        ? ing.test(st)
                        : ItemStack.isSameItemSameComponents(result, st);
                if (!matches) continue;
                int maxSz = result.isEmpty() ? st.getMaxStackSize() : result.getMaxStackSize();
                int take = Math.min(remaining, Math.min(st.getCount(), maxSz - result.getCount()));
                if (take <= 0) continue;
                ItemStack split = st.split(take);
                if (result.isEmpty()) {
                    result = split;
                } else {
                    result.grow(split.getCount());
                }
                remaining -= split.getCount();
            }
        }

        return result;
    }

    private static Optional<AEItemKey> findCraftableKey(Ingredient ing, ICraftingService craftingService) {
        for (ItemStack stack : ing.getItems()) {
            AEItemKey key = AEItemKey.of(stack);
            if (key != null && craftingService.isCraftable(key)) {
                return Optional.of(key);
            }
        }
        for (AEKey craftable : craftingService.getCraftables(k -> k instanceof AEItemKey ik && ik.matches(ing))) {
            if (craftable instanceof AEItemKey ik) {
                return Optional.of(ik);
            }
        }
        return Optional.empty();
    }
}
