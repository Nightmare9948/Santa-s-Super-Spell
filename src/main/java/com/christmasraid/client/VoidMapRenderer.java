package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import java.util.*;

final class VoidMapRenderer {
    private static final Set<UUID> ACTIVE=new HashSet<>();
    private static final RenderLayer BOARD=RenderLayer.getEntityTranslucent(Raid.id("textures/entity/void_tactical_map.png"));
    static void set(UUID id,boolean active){if(active)ACTIVE.add(id);else ACTIVE.remove(id);}
    static void clear(){ACTIVE.clear();}
    static void render(WorldRenderContext ctx){
        if(ACTIVE.isEmpty()||!RaidConfig.client.void_map_board||ctx.consumers()==null||ctx.matrixStack()==null)return;
        var mc=MinecraftClient.getInstance();
        var stack=ctx.matrixStack();
        float delta=ctx.tickCounter().getTickDelta(false);
        for(UUID id:ACTIVE){
            var p=ctx.world().getPlayerByUuid(id);
            if(p==null||p==mc.player||p.isRemoved()||!p.isAlive())continue;
            var rel=p.getLerpedPos(delta).add(0,p.getStandingEyeHeight(),0).add(p.getRotationVec(delta).multiply(.5)).subtract(ctx.camera().getPos());
            if(rel.lengthSquared()>64*64)continue;
            stack.push();
            stack.translate(rel.x,rel.y+.015*Math.sin((ctx.world().getTime()+delta)*.08+id.hashCode()),rel.z);
            stack.multiply(ctx.camera().getRotation());
            quad(stack.peek(),ctx.consumers().getBuffer(BOARD),.5f,.375f,.125f,.875f,0xffffffff);
            stack.pop();
        }
    }
    static void quad(MatrixStack.Entry entry,VertexConsumer vertex,float w,float h,float top,float bottom,int color){
        for(int i=0;i<4;i++){
            boolean right=i==1||i==2,high=i>=2;
            vertex.vertex(entry,right?w:-w,high?h:-h,0).color(color).texture(right?1:0,high?top:bottom)
                    .overlay(OverlayTexture.DEFAULT_UV).light(0xf000f0).normal(entry,0,0,1);
        }
    }
}
