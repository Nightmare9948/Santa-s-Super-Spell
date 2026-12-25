package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.model.*;
import net.minecraft.client.render.model.json.*;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;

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
        if(CACHE[slot]==null||CACHE[slot].carrier!=model)CACHE[slot]=new Smooth(model,bake(full,id==BOTTLE));
        return CACHE[slot];
    }
    private record Smooth(BakedModel carrier,List<BakedQuad> faces) implements BakedModel {
        public List<BakedQuad> getQuads(BlockState state,Direction direction,Random random){return direction==null?faces:List.of();}
        public Sprite getParticleSprite(){return carrier.getParticleSprite();}
        public ModelTransformation getTransformation(){return carrier.getTransformation();}
        public ModelOverrideList getOverrides(){return carrier.getOverrides();}
        public boolean hasDepth(){return true;}
        public boolean useAmbientOcclusion(){return carrier.useAmbientOcclusion();}
        public boolean isSideLit(){return carrier.isSideLit();}
        public boolean isBuiltin(){return false;}
    }
    private static List<BakedQuad> bake(boolean full,boolean bottle){
        var atlas=MinecraftClient.getInstance().getSpriteAtlas(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        Sprite[] sprites={atlas.apply(Identifier.ofVanilla("block/quartz_block_top")),atlas.apply(Raid.id("item/bottle_cork")),atlas.apply(Raid.id("item/frost_seal"))};
        return new ItemMeshBuilder(full,bottle).faces().stream().map(face->{
            Sprite sprite=sprites[face.material()];
            int[] data=new int[32];
            float nx=0,ny=0,nz=0;
            for(int j=0;j<4;j++){
                var v=face.corners()[j];int i=j*8;
                data[i]=floatToRawIntBits((float)((v.x()+8)/16));
                data[i+1]=floatToRawIntBits((float)(v.y()/16));
                data[i+2]=floatToRawIntBits((float)((v.z()+8)/16));
                int c=v.color();
                data[i+3]=(c&0xff00ff00)|((c&255)<<16)|((c>>16)&255);
                data[i+4]=floatToRawIntBits(sprite.getFrameU(.015f+.97f*(float)v.u()));
                data[i+5]=floatToRawIntBits(sprite.getFrameV(.015f+.97f*(float)v.v()));
                data[i+7]=pack(v.nx())|pack(v.ny())<<8|pack(v.nz())<<16;
                nx+=v.nx();ny+=v.ny();nz+=v.nz();
            }
            return new BakedQuad(data,-1,Direction.getFacing(nx,ny,nz),sprite,true);
        }).toList();
    }
    private static int pack(double n){return (int)Math.round(n*127)&255;}

    // Vanilla's item quad overload replaces vertex colour and normal with a single
    // tint and face direction. Keep its transforms, buffer, glint and world light.
    public static boolean draw(BakedModel model,MatrixStack matrices,VertexConsumer out,int light,int overlay){
        if(!(model instanceof Smooth smooth))return false;
        var entry=matrices.peek();
        for(var face:smooth.faces){
            int[] q=face.getVertexData();
            for(int i=0;i<32;i+=8){
                int c=q[i+3],n=q[i+7];
                out.vertex(entry,intBitsToFloat(q[i]),intBitsToFloat(q[i+1]),intBitsToFloat(q[i+2]))
                        .color(c&255,c>>>8&255,c>>>16&255,c>>>24)
                        .texture(intBitsToFloat(q[i+4]),intBitsToFloat(q[i+5])).overlay(overlay).light(light)
                        .normal(entry,(byte)n/127f,(byte)(n>>8)/127f,(byte)(n>>16)/127f);
            }
        }
        return true;
    }
}
