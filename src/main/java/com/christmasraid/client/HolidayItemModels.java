package com.christmasraid.client;

import com.christmasraid.Raid;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

public final class HolidayItemModels {
    private static final Identifier BELL=Raid.id("item/christmas_bell_3d");
    private static final Identifier BOTTLE=Raid.id("item/spell_bottle_3d");

    public static void register(){ModelLoadingPlugin.register(context->context.addModels(BELL,BOTTLE));}

    public static BakedModel select(ItemStack stack,ModelTransformationMode mode,BakedModel original){
        if(mode==ModelTransformationMode.GUI||mode==ModelTransformationMode.HEAD||mode==ModelTransformationMode.NONE)return original;
        Identifier id=stack.isOf(Raid.BELL)?BELL:stack.isOf(Raid.SPELL)?BOTTLE:null;
        if(id==null)return original;
        var manager=MinecraftClient.getInstance().getBakedModelManager();
        BakedModel model=manager.getModel(id);
        return model==null||model==manager.getMissingModel()?original:model;
    }
}
