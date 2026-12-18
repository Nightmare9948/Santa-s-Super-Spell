package com.christmasraid.client;

import net.minecraft.client.model.*;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import java.util.*;

final class SleighModel {
    private record Piece(ModelPart mesh,int color,int deer,int limb) {}
    private final List<Piece> pieces=new ArrayList<>();
    private static final int RED=0xb31831, GOLD=0xf8bc49, DARK=0x552733, WHITE=0xf6f4e6, BROWN=0x8a4e36, LIGHT=0xc58b54, HOOF=0x382622;
    SleighModel(){
        box(-14,-5,-16,28,6,32,RED);box(-14,-18,10,28,13,6,RED);
        box(-14,-13,-16,4,10,26,RED);box(10,-13,-16,4,10,26,RED);
        box(-14,-14,-16,4,2,27,GOLD);box(10,-14,-16,4,2,27,GOLD);
        for(int x:new int[]{-12,10}){box(x,5,-21,3,2,42,GOLD);box(x,1,-23,3,6,4,GOLD);box(x,-1,-12,3,7,3,DARK);box(x,-1,10,3,7,3,DARK);}
        box(-8,-13,-4,16,9,13,DARK);
        box(-7,-30,-3,14,17,11,RED);box(-7,-18,-4,14,3,12,DARK);box(-3,-18,-5,6,3,1,GOLD);
        box(-7,-17,-11,6,5,8,RED);box(1,-17,-11,6,5,8,RED);box(-7,-12,-12,6,4,5,DARK);box(1,-12,-12,6,4,5,DARK);
        box(-11,-28,-8,4,5,11,RED);box(7,-28,-8,4,5,11,RED);box(-11,-28,-11,4,5,3,WHITE);box(7,-28,-11,4,5,3,WHITE);
        box(-5,-39,-5,10,10,9,0xf2b78d);box(-5,-35,-6,10,6,3,WHITE);box(-3,-30,-7,6,4,3,WHITE);
        box(-3,-37,-6,1,1,1,DARK);box(2,-37,-6,1,1,1,DARK);
        box(-6,-41,-6,12,3,11,WHITE);box(-5,-46,-4,10,5,8,RED);box(-3,-49,-1,6,3,5,RED);box(1,-51,2,4,4,4,WHITE);
        box(-10,-14,6,8,8,7,0x2c9564);box(2,-12,6,7,6,7,0xcf3551);
        for(int x:new int[]{-7,6}) box(x,-20,-76,1,1,61,DARK);
        for(int i=0;i<4;i++){
            int x=(i%2==0?-13:13), z=(i<2?-42:-73);
            box(x-5,-13,z-9,10,9,18,BROWN);box(x-4,-15,z-8,8,3,15,LIGHT);
            box(x-3,-24,z-12,6,14,6,BROWN);box(x-4,-28,z-19,8,7,10,LIGHT);
            box(x-3,-24,z-21,6,4,5,BROWN);box(x-2,-24,z-22,4,3,2,i==2?0xdd263c:DARK);
            box(x-5,-31,z-11,3,5,3,BROWN);box(x+2,-31,z-11,3,5,3,BROWN);
            for(int side:new int[]{-1,1}){int a=x+side*3;box(a,-37,z-13,2,10,2,LIGHT);box(a,-35,z-16,2,2,5,LIGHT);box(a,-38,z-10,2,5,2,LIGHT);}
            box(x-4,-19,z-13,8,3,2,RED);box(x-1,-17,z-14,2,2,2,GOLD);box(x-2,-13,z+8,4,4,5,LIGHT);
            for(int j=0;j<4;j++){
                int lx=x+(j%2==0?-4:2), lz=z+(j<2?-7:6);
                leg(lx,-6,lz,3,9,3,BROWN,i,j,0);
                leg(lx,-6,lz,3,3,4,HOOF,i,j,8);
            }
        }
    }
    private void box(int x,int y,int z,int w,int h,int d,int color){leg(x,y,z,w,h,d,color,-1,-1,0);}
    private void leg(int x,int y,int z,int w,int h,int d,int color,int deer,int limb,int offset){
        var data=new ModelData();data.getRoot().addChild("piece",ModelPartBuilder.create().uv(0,0).cuboid(0,offset,0,w,h,d),ModelTransform.pivot(x,y,z));
        pieces.add(new Piece(TexturedModelData.of(data,128,128).createModel().getChild("piece"),0xff000000|color,deer,limb));
    }
    void render(MatrixStack matrices,VertexConsumer vertex,float time){
        for(Piece p:pieces){if(p.deer>=0)p.mesh.pitch=(float)Math.sin(time*.68+p.deer*.72+(p.limb==0||p.limb==3?0:Math.PI))*.72f;
            p.mesh.render(matrices,vertex,0x00f000f0,OverlayTexture.DEFAULT_UV,p.color);}
    }
}
