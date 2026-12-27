package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.game.GiftBomb;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;

final class GiftRenderer extends EntityRenderer<GiftBomb> {

    private final net.minecraft.client.render.item.ItemRenderer items;
    private final ItemStack model=new ItemStack(Raid.GIFT_ICON);
    private final ItemStack flash=new ItemStack(net.minecraft.item.Items.WHITE_WOOL);
    GiftRenderer(EntityRendererFactory.Context ctx){super(ctx);items=ctx.getItemRenderer();shadowRadius=.19f;}
    @Override public Identifier getTexture(GiftBomb gift){return Raid.id("textures/block/gift_wrap.png");}
    @Override public void render(GiftBomb gift,float yaw,float delta,MatrixStack stack,VertexConsumerProvider buffers,int light){
        int fuse=gift.fuse();float time=gift.age+delta;
        stack.push();stack.translate(0,.2,0);stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw+time*(fuse<0?11:4)));stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(fuse<0?7*MathHelper.sin(time*.25f):0));stack.scale(.4f,.4f,.4f);
        boolean blink=fuse>=0&&fuse%6<3;
        items.renderItem(blink?flash:model,ModelTransformationMode.NONE,blink?0x00f000f0:light,OverlayTexture.DEFAULT_UV,stack,buffers,gift.getWorld(),gift.getId());stack.pop();
        super.render(gift,yaw,delta,stack,buffers,light);
    }
    private static final int[] SPARK={0xff5f6d,0x63ff92,0xffd24a,0xffffff};
    static void trail(GiftBomb e){
        if(e.fuse()>=0||e.age%3!=0)return;
        MinecraftClient mc=MinecraftClient.getInstance();
        int k=(e.getId()+e.age/3)&3, rgb=SPARK[k];
        Vec3d p=new Vec3d(e.getX(),e.getY()+.28,e.getZ());
        SleighSpark.emit(Raid.FESTIVE_SPARK,mc,p,new Vec3d(0,.012,0),rgb,1f,.17f,18,.55f,.02f,0f,null);
        if(((e.age/3)+e.getId())%2==0){
            double a=e.age*.9+e.getId()*1.7;
            Vec3d q=p.add(Math.cos(a)*.055,-.075,Math.sin(a)*.055);
            SleighSpark.emit(Raid.FESTIVE_SPARK,mc,q,new Vec3d(Math.cos(a)*.004,-.002,Math.sin(a)*.004),
                    k==3?0xffe6b0:rgb,.85f,.085f,11,.45f,.02f,0f,null);
        }
    }
}
