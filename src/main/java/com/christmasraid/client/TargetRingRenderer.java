package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.*;

final class TargetRingRenderer {
    // Vanilla's emissive entity layer tests depth but only writes colour.
    private static final RenderLayer BAND=RenderLayer.getEntityTranslucentEmissive(Raid.id("textures/entity/target_ring.png"));
    private static final double[] COS=new double[65],SIN=new double[65];
    private static final double[] OFFSETS={-.43,-.135,0,.135,.43};
    private static final double[] X=new double[325],Y=new double[325],Z=new double[325];
    static {
        for(int i=0;i<=64;i++){double angle=(i%64)*Math.TAU/64;COS[i]=Math.cos(angle);SIN[i]=Math.sin(angle);}
    }
    static void render(WorldRenderContext ctx){
        if(!RaidConfig.client.target_ring_enabled)return;
        var quality=RaidConfig.client.client_fidelity;
        if(quality==RaidConfig.Fidelity.OFF||ctx.matrixStack()==null||ctx.consumers()==null)return;
        int step=quality==RaidConfig.Fidelity.FULL?1:2;
        float delta=ctx.tickCounter().getTickDelta(false);
        Vec3d eye=ctx.camera().getPos();
        VertexConsumer out=null;
        for(TargetRing r:TargetRing.active()){
            double t=r.time(delta);
            if(r.world!=ctx.world()||!r.visible(t)||r.mark.squaredDistanceTo(eye)>128*128)continue;
            if(out==null)out=ctx.consumers().getBuffer(BAND);
            double radius=r.radius(t);
            for(int i=0;i<=64;i+=step)for(int j=0;j<5;j++){
                double d=Math.max(0,radius+OFFSETS[j]);int k=i*5+j;
                X[k]=r.mark.x+d*COS[i];Z[k]=r.mark.z+d*SIN[i];Y[k]=r.surface(X[k],Z[k]);
            }
            float fade=r.strength(t);
            for(int i=0;i<64;i+=step){
                int a=i*5,b=(i+step)*5;
                // A segment may straddle a chunk corner even when its endpoints are loaded.
                if(!loaded(r,a,b))continue;
                for(int j=0;j<4;j++){
                    int l=a+j,h=b+j;
                    if(!Double.isFinite(Y[l]+Y[h]+Y[l+1]+Y[h+1]))continue;
                    strip(ctx.matrixStack().peek(),out,eye,l,h,i,step,.5f+(float)(OFFSETS[j]/.86),
                            .5f+(float)(OFFSETS[j+1]/.86),0x448fff,(int)(176*fade));
                    if(j==1||j==2)strip(ctx.matrixStack().peek(),out,eye,l,h,i,step,(j-1)*.5f,j*.5f,0xffffff,(int)(240*fade));
                }
            }
        }
    }
    private static boolean loaded(TargetRing r,int a,int b){
        int x1=MathHelper.floor(Math.min(Math.min(X[a],X[b]),Math.min(X[a+4],X[b+4])))>>4;
        int x2=MathHelper.floor(Math.max(Math.max(X[a],X[b]),Math.max(X[a+4],X[b+4])))>>4;
        int z1=MathHelper.floor(Math.min(Math.min(Z[a],Z[b]),Math.min(Z[a+4],Z[b+4])))>>4;
        int z2=MathHelper.floor(Math.max(Math.max(Z[a],Z[b]),Math.max(Z[a+4],Z[b+4])))>>4;
        for(int x=x1;x<=x2;x++)for(int z=z1;z<=z2;z++)if(!r.world.getChunkManager().isChunkLoaded(x,z))return false;
        return true;
    }
    private static void strip(MatrixStack.Entry m,VertexConsumer out,Vec3d eye,int a,int b,int i,int step,float v,float w,int rgb,int alpha){
        int tint=alpha<<24|rgb;
        vertex(m,out,eye,a,i/8f,v,tint);vertex(m,out,eye,b,(i+step)/8f,v,tint);
        vertex(m,out,eye,b+1,(i+step)/8f,w,tint);vertex(m,out,eye,a+1,i/8f,w,tint);
    }
    private static void vertex(MatrixStack.Entry m,VertexConsumer out,Vec3d eye,int k,float u,float v,int color){
        out.vertex(m,(float)(X[k]-eye.x),(float)(Y[k]-eye.y),(float)(Z[k]-eye.z)).color(color).texture(u,v)
                .overlay(OverlayTexture.DEFAULT_UV).light(0xf000f0).normal(m,0,1,0);
    }
}
