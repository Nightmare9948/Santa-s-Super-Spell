package com.christmasraid.mixin;

import com.christmasraid.Raid;
import com.christmasraid.client.HolidayItemModels;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemRenderer.class)
abstract class HolidayItemRendererMixin {
    @Inject(method="renderBakedItemModel",at=@At("HEAD"),cancellable=true)
    private void raid$smoothNormals(BakedModel model,ItemStack stack,int light,int overlay,MatrixStack matrices,VertexConsumer out,CallbackInfo ci){
        if(HolidayItemModels.draw(model,matrices,out,light,overlay))ci.cancel();
    }

    @ModifyVariable(method="renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IILnet/minecraft/client/render/model/BakedModel;)V",at=@At("HEAD"),argsOnly=true)
    private BakedModel raid$displayModel(BakedModel model,ItemStack stack,ModelTransformationMode mode,boolean leftHanded,MatrixStack matrices,VertexConsumerProvider consumers,int light,int overlay,BakedModel input){
        return HolidayItemModels.select(stack,mode,model);
    }

    @Redirect(method="renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IILnet/minecraft/client/render/model/BakedModel;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/client/render/RenderLayers;getItemLayer(Lnet/minecraft/item/ItemStack;Z)Lnet/minecraft/client/render/RenderLayer;"))
    private RenderLayer raid$bottleGlass(ItemStack stack,boolean direct,ItemStack input,ModelTransformationMode mode){
        if(stack.isOf(Raid.SPELL)&&mode!=ModelTransformationMode.GUI&&mode!=ModelTransformationMode.HEAD&&mode!=ModelTransformationMode.NONE){
            return TexturedRenderLayers.getEntityTranslucentCull();
        }
        return RenderLayers.getItemLayer(stack,direct);
    }
}
