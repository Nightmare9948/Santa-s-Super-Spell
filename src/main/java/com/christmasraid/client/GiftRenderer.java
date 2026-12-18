package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.game.GiftBomb;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import org.joml.Vector3f;

final class GiftRenderer extends EntityRenderer<GiftBomb> {
    private static final DustParticleEffect RED=new DustParticleEffect(new Vector3f(.95f,.11f,.18f),.8f);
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
    static void trail(GiftBomb e){if(e.fuse()<0 && e.age%3==0)e.getWorld().addParticle(RED,e.getX(),e.getY()+.27,e.getZ(),0,.02,0);}
}
