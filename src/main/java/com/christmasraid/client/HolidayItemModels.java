package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayer.MultiPhaseParameters;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.model.*;
import net.minecraft.client.render.model.json.*;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import static java.lang.Float.floatToRawIntBits;
import static java.lang.Float.intBitsToFloat;

public final class HolidayItemModels {
    private static final Identifier BELL=Raid.id("item/christmas_bell_3d");
    private static final Identifier BOTTLE=Raid.id("item/spell_bottle_3d");
    private static final Smooth[] CACHE=new Smooth[4];

    public static void register(){ModelLoadingPlugin.register(context->context.addModels(BELL,BOTTLE));}

    public static BakedModel select(ItemStack stack,ModelTransformationMode mode,BakedModel original){
        if(mode==ModelTransformationMode.GUI||mode==ModelTransformationMode.HEAD||mode==ModelTransformationMode.NONE)return original;
        Identifier id=stack.isOf(Raid.BELL)?BELL:stack.isOf(Raid.SPELL)?BOTTLE:null;
        if(id==null)return original;
        var manager=MinecraftClient.getInstance().getBakedModelManager();
        BakedModel model=manager.getModel(id);
        if(model==null||model==manager.getMissingModel())return original;
        boolean full=RaidConfig.client.client_fidelity==RaidConfig.Fidelity.FULL;
        int slot=(id==BOTTLE?2:0)+(full?1:0);
        // A resource reload supplies a new carrier and a new atlas, invalidating its UVs.
        if(CACHE[slot]==null||CACHE[slot].carrier!=model)CACHE[slot]=bake(model,full,id==BOTTLE);
        return CACHE[slot];
    }
    record Smooth(BakedModel carrier,List<BakedQuad> opaqueFaces,List<BakedQuad> liquidFaces,
                  List<BakedQuad> glassFaces,List<BakedQuad> fallbackFaces,Sprite liquidSprite) implements BakedModel {
        public List<BakedQuad> getQuads(BlockState state,Direction direction,Random random){return direction==null?fallbackFaces:List.of();}
        public Sprite getParticleSprite(){return carrier.getParticleSprite();}
        public ModelTransformation getTransformation(){return carrier.getTransformation();}
        public ModelOverrideList getOverrides(){return carrier.getOverrides();}
        public boolean hasDepth(){return true;}
        public boolean useAmbientOcclusion(){return carrier.useAmbientOcclusion();}
        public boolean isSideLit(){return carrier.isSideLit();}
        public boolean isBuiltin(){return false;}
    }
    private static Smooth bake(BakedModel carrier,boolean full,boolean bottle){
        var atlas=MinecraftClient.getInstance().getSpriteAtlas(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        Sprite[] sprites={atlas.apply(Identifier.ofVanilla("block/quartz_block_top")),atlas.apply(Raid.id("item/bottle_cork")),
                atlas.apply(Raid.id("item/frost_seal")),atlas.apply(Raid.id("item/bottle_glass"))};
        List<BakedQuad> opaqueFaces=new ArrayList<>(),liquidFaces=new ArrayList<>(),
                glassFaces=new ArrayList<>(),fallbackFaces=new ArrayList<>();
        Sprite liquidSprite=sprites[ItemMeshBuilder.SATIN];
        for(var face:new ItemMeshBuilder(full,bottle).faces()){
            if(face.material()==ItemMeshBuilder.GLASS){
                glassFaces.add(bakeFace(face,sprites[ItemMeshBuilder.GLASS],false));
                fallbackFaces.add(bakeFace(face,sprites[ItemMeshBuilder.SATIN],true));
            }else if(face.material()==ItemMeshBuilder.LIQUID){
                var quad=bakeFace(face,liquidSprite,false);
                liquidFaces.add(quad);
                fallbackFaces.add(quad);
            }else{
                var quad=bakeFace(face,sprites[face.material()],false);
                opaqueFaces.add(quad);
                fallbackFaces.add(quad);
            }
        }
        return new Smooth(carrier,List.copyOf(opaqueFaces),List.copyOf(liquidFaces),List.copyOf(glassFaces),
                List.copyOf(fallbackFaces),liquidSprite);
    }
    private static BakedQuad bakeFace(ItemMeshBuilder.Face face,Sprite sprite,boolean fallback){
            int[] data=new int[32];
            float nx=0,ny=0,nz=0;
            for(int j=0;j<4;j++){
                var v=face.corners()[j];int i=j*8;
                data[i]=floatToRawIntBits((float)((v.x()+8)/16));
                data[i+1]=floatToRawIntBits((float)(v.y()/16));
                data[i+2]=floatToRawIntBits((float)((v.z()+8)/16));
                int c=fallback?ItemMeshBuilder.fallbackGlass(v.y(),Math.abs(v.ny())>.05||
                        (Math.abs(v.nx())>.05&&Math.abs(v.nz())>.05)):v.color();
                data[i+3]=(c&0xff00ff00)|((c&255)<<16)|((c>>16)&255);
                data[i+4]=floatToRawIntBits(sprite.getFrameU(.015f+.97f*(float)v.u()));
                data[i+5]=floatToRawIntBits(sprite.getFrameV(.015f+.97f*(float)v.v()));
                data[i+7]=pack(v.nx())|pack(v.ny())<<8|pack(v.nz())<<16;
                nx+=v.nx();ny+=v.ny();nz+=v.nz();
            }
            return new BakedQuad(data,-1,Direction.getFacing(nx,ny,nz),sprite,true);
    }
    private static int pack(double n){return (int)Math.round(n*127)&255;}

    public static boolean isBottle(BakedModel model){
        return model instanceof Smooth smooth&&!smooth.glassFaces.isEmpty();
    }

    private static final class BottleGlassLayer {
        static final RenderLayer LAYER=RenderLayer.of("christmas_raid_bottle_glass",
                VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,VertexFormat.DrawMode.QUADS,1536,false,true,
                MultiPhaseParameters.builder().program(RenderPhase.ENTITY_TRANSLUCENT_CULL_PROGRAM)
                        .texture(RenderPhase.BLOCK_ATLAS_TEXTURE).transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                        .depthTest(RenderPhase.LEQUAL_DEPTH_TEST).cull(RenderPhase.ENABLE_CULLING)
                        .lightmap(RenderPhase.ENABLE_LIGHTMAP).overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                        .target(RenderPhase.MAIN_TARGET).writeMaskState(RenderPhase.COLOR_MASK).build(false));
    }

    public static boolean drawBottle(BakedModel model,ItemStack stack,MatrixStack matrices,
                                     VertexConsumer out,VertexConsumerProvider consumers,int light,int overlay){
        if(!(model instanceof Smooth smooth)||smooth.glassFaces.isEmpty())return false;
        boolean pushed=ItemMotion.pushShell(matrices,ItemMotion.BOTTLE,smooth.carrier);
        try{
            drawFaces(smooth.opaqueFaces,matrices,out,light,overlay);
            if(!ItemMotion.drawLiquid(smooth,matrices,out,light,overlay))
                drawFaces(smooth.liquidFaces,matrices,out,light,overlay);
            drawFaces(smooth.glassFaces,matrices,consumers.getBuffer(BottleGlassLayer.LAYER),light,overlay);
        }finally{
            if(pushed)matrices.pop();
        }
        return true;
    }

    // Vanilla's item quad overload replaces vertex colour and normal with a single
    // tint and face direction. Keep its transforms, buffer, glint and world light.
    public static boolean draw(BakedModel model,MatrixStack matrices,VertexConsumer out,int light,int overlay){
        if(!(model instanceof Smooth smooth))return false;
        boolean pushed=smooth.glassFaces.isEmpty()&&ItemMotion.pushShell(matrices,ItemMotion.BELL,smooth.carrier);
        try{
            drawFaces(smooth.fallbackFaces,matrices,out,light,overlay);
        }finally{
            if(pushed)matrices.pop();
        }
        return true;
    }
    private static void drawFaces(List<BakedQuad> faces,MatrixStack matrices,VertexConsumer out,int light,int overlay){
        var entry=matrices.peek();
        for(var face:faces){
            int[] q=face.getVertexData();
            for(int i=0;i<32;i+=8){
                int c=q[i+3],n=q[i+7];
                out.vertex(entry,intBitsToFloat(q[i]),intBitsToFloat(q[i+1]),intBitsToFloat(q[i+2]))
                        .color(c&255,c>>>8&255,c>>>16&255,c>>>24)
                        .texture(intBitsToFloat(q[i+4]),intBitsToFloat(q[i+5])).overlay(overlay).light(light)
                        .normal(entry,(byte)n/127f,(byte)(n>>8)/127f,(byte)(n>>16)/127f);
            }
        }
    }
}
