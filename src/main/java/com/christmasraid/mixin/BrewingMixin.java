package com.christmasraid.mixin;

import com.christmasraid.Raid;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.*;
import net.minecraft.potion.Potions;
import net.minecraft.recipe.BrewingRecipeRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BrewingRecipeRegistry.class)
abstract class BrewingMixin {
    private static boolean christmas_raid$awkward(ItemStack stack) {
        return stack.isOf(Items.POTION) && stack.getOrDefault(DataComponentTypes.POTION_CONTENTS,PotionContentsComponent.DEFAULT).matches(Potions.AWKWARD);
    }
    @Inject(method="isValidIngredient",at=@At("HEAD"),cancellable=true)
    private void raid$ingredient(ItemStack stack,CallbackInfoReturnable<Boolean> cir) {
        if(stack.isOf(Raid.BELL)) cir.setReturnValue(true);
    }
    @Inject(method="hasRecipe",at=@At("HEAD"),cancellable=true)
    private void raid$match(ItemStack input,ItemStack ingredient,CallbackInfoReturnable<Boolean> cir) {
        if(input.isOf(Raid.SPELL)) cir.setReturnValue(false);
        else if(ingredient.isOf(Raid.BELL)) cir.setReturnValue(christmas_raid$awkward(input));
    }
    @Inject(method="craft",at=@At("HEAD"),cancellable=true)
    private void raid$craft(ItemStack ingredient,ItemStack input,CallbackInfoReturnable<ItemStack> cir) {
        if(ingredient.isOf(Raid.BELL) && christmas_raid$awkward(input)) cir.setReturnValue(new ItemStack(Raid.SPELL));
    }
}
