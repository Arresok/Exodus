package com.exodus.cs2ui.mixin.client;

import appeng.integration.modules.emi.EmiUseCraftingRecipeHandler;
import appeng.menu.me.items.CraftingTermMenu;
import com.exodus.cs2ui.ModNetworking;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = EmiUseCraftingRecipeHandler.class, remap = false)
public abstract class AE2EmiCraftingMixin {
    @Inject(method = "craft", at = @At("HEAD"), cancellable = true)
    private void exodus$batchFillAE2Grid(
            EmiRecipe recipe,
            EmiCraftContext<?> context,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(context.getScreenHandler() instanceof CraftingTermMenu menu)) return;
        int amount = Math.max(1, context.getAmount());
        boolean capped = Screen.hasShiftDown() || amount > 1;
        if (!capped) return;

        EmiUseCraftingRecipeHandler<?> self = (EmiUseCraftingRecipeHandler<?>) (Object) this;
        if (!self.supportsRecipe(recipe)) return;

        String recipeIdStr = "";
        ResourceLocation candidateId = null;
        RecipeHolder<?> backing = recipe.getBackingRecipe();
        if (backing != null) {
            candidateId = backing.id();
        } else if (recipe.getId() != null) {
            candidateId = recipe.getId();
        }
        if (candidateId != null && menu.getPlayer().level().getRecipeManager().byKey(candidateId).isPresent()) {
            recipeIdStr = candidateId.toString();
        }

        List<ItemStack> templates = new ArrayList<>(9);
        List<EmiIngredient> inputs = recipe.getInputs();
        for (int i = 0; i < 9; i++) {
            ItemStack chosen = ItemStack.EMPTY;
            if (i < inputs.size()) {
                for (EmiStack es : inputs.get(i).getEmiStacks()) {
                    ItemStack st = es.getItemStack();
                    if (st != null && !st.isEmpty()) {
                        chosen = st.copyWithCount(1);
                        break;
                    }
                }
            }
            templates.add(chosen);
        }

        boolean craftMissing = Screen.hasControlDown();
        PacketDistributor.sendToServer(new ModNetworking.C2SAE2EmiFillPayload(recipeIdStr, templates, amount, craftMissing));
        Minecraft.getInstance().setScreen(context.getScreen());
        cir.setReturnValue(true);
    }
}
