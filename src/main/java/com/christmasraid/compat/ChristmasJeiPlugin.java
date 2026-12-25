package com.christmasraid.compat;

import com.christmasraid.Raid;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potions;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;

public final class ChristmasJeiPlugin implements IModPlugin {
    @Override public Identifier getPluginUid() { return Raid.id("jei_plugin"); }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        ItemStack awkward = PotionContentsComponent.createStack(Items.POTION, Potions.AWKWARD);
        var recipe = registration.getVanillaRecipeFactory().createBrewingRecipe(
                List.of(new ItemStack(Raid.BELL)), awkward, new ItemStack(Raid.SPELL),
                Raid.id("jei/brewing/spell_bottle"));
        registration.addRecipes(RecipeTypes.BREWING, List.of(recipe));
        registration.addItemStackInfo(new ItemStack(Raid.SPELL), Text.translatable("christmas_raid.jei.spell_bottle"));
    }
}
