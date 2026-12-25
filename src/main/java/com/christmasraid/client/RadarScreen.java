package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import com.christmasraid.network.RaidNet;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import org.lwjgl.glfw.GLFW;
import java.util.*;

final class RadarScreen extends Screen {
    private static final Identifier CLOUD=Raid.id("textures/gui/clouds.png");
    private static long sequence;
    private final RaidNet.Sync sync;
    private final ClientWorld world;
    private final Map<Long,Tile> tiles=new LinkedHashMap<>();
    private final List<RaidNet.Mark> marks=new ArrayList<>();
    private final ItemStack bottleIcon=new ItemStack(Raid.SPELL);
    private int left,top,size;
    private Text notice=Text.empty();
    private long expires;
    private static final class Tile {
        final Identifier id; long arrived,departed;
        Tile(Identifier id,long time){this.id=id;arrived=time;}
    }
    RadarScreen(RaidNet.Sync sync,ClientWorld world) { super(t("title")); this.sync=sync; this.world=world; }
    private static Text t(String name){ return Text.translatable("christmas_raid.map."+name); }
    @Override protected void init(){size=Math.max(50,Math.min(width-36,height-75));left=(width-size)/2;top=(height-size)/2-1;}
    @Override public boolean shouldPause(){return true;}
    private int sx(double x){return left+(int)Math.floor((x-sync.x()+sync.range())*size/(2*sync.range()));}
    private int sz(double z){return top+(int)Math.floor((z-sync.z()+sync.range())*size/(2*sync.range()));}
    private int wx(double x){return MathHelper.floor(sync.x()-sync.range()+(x-left)*2*sync.range()/size);}
    private int wz(double y){return MathHelper.floor(sync.z()-sync.range()+(y-top)*2*sync.range()/size);}
    private void updateTiles(long now){
        int budget=6;
        for(long key:sync.chunks()){
            ChunkPos pos=new ChunkPos(key); Tile tile=tiles.get(key);
            boolean loaded=world.isChunkLoaded(pos.x,pos.z);
            if(tile!=null){
                if(loaded && tile.departed!=0) { tile.departed=0;tile.arrived=now; }
                else if(!loaded && tile.departed==0) tile.departed=now;
                else if(!loaded && now-tile.departed>=400){client.getTextureManager().destroyTexture(tile.id); tiles.remove(key);}
            } else if(loaded && budget-->0) bake(pos,key,now);
        }
    }
    private void bake(ChunkPos cp,long key,long now){
        NativeImageBackedTexture texture=new NativeImageBackedTexture(16,16,false);
        var chunk=world.getChunk(cp.x,cp.z); BlockPos.Mutable p=new BlockPos.Mutable();
        for(int z=0;z<16;z++) for(int x=0;x<16;x++) {
            int y=chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE,x,z), ox=cp.getStartX()+x, oz=cp.getStartZ()+z;
            p.set(ox,y,oz); var state=world.getBlockState(p);
            int color=state.getMapColor(world,p).color;
            if(color==0) color=0x192d36;
            int near=x>0?chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE,x-1,z):y;
            double shade=Math.clamp(.87+(y-near)*.06,.61,1.12);
            int r=Math.min(255,(int)((color>>16&255)*shade)),g=Math.min(255,(int)((color>>8&255)*shade)),b=Math.min(255,(int)((color&255)*shade));
            texture.getImage().setColor(x,z,0xff000000|(b<<16)|(g<<8)|r);
        }
        Identifier id=Raid.id("radar/"+(sequence++));client.getTextureManager().registerTexture(id,texture);texture.upload();tiles.put(key,new Tile(id,now));
    }
    @Override public void render(DrawContext ctx,int mx,int my,float delta){
        if(client.world!=world){close();return;}
        long now=System.nanoTime()/1_000_000;
        updateTiles(now);
        ctx.fill(0,0,width,height,0xd0101a23);
        ctx.fill(left-5,top-5,left+size+5,top+size+5,0xff345960);
        ctx.fill(left-2,top-2,left+size+2,top+size+2,0xffa5c9c8);
        ctx.enableScissor(left,top,left+size,top+size);
        ctx.fill(left,top,left+size,top+size,0xff25374a);
        if(RaidConfig.client.map_cloud_layer){
            int drift=RaidConfig.client.map_cloud_drift?(int)((now/140)%64):0;
            for(int x=left-drift;x<left+size;x+=64) for(int y=top;y<top+size;y+=64) ctx.drawTexture(CLOUD,x,y,0,0,64,64,64,64);
        }
        RenderSystem.enableBlend();
        for(var entry:tiles.entrySet()){
            ChunkPos cp=new ChunkPos(entry.getKey());Tile tile=entry.getValue();
            int x=sx(cp.getStartX()),z=sz(cp.getStartZ()),w=sx(cp.getStartX()+16)-x,h=sz(cp.getStartZ()+16)-z;
            float a=tile.departed==0?Math.min(1,(now-tile.arrived)/400f):Math.max(0,1-(now-tile.departed)/400f);
            ctx.setShaderColor(1,1,1,a);ctx.drawTexture(tile.id,x,z,w,h,0,0,16,16,16,16);
        }
        ctx.setShaderColor(1,1,1,1);
        for(int i=-3;i<=3;i++){int x=left+size/2+i*size/8,y=top+size/2+i*size/8;ctx.fill(x,top,x+1,top+size,0x360e2931);ctx.fill(left,y,left+size,y+1,0x360e2931);}
        for(int i=0;i<120;i++){
            double a=i*Math.TAU/120; int x=left+size/2+(int)(Math.cos(a)*(size/2-1)),y=top+size/2+(int)(Math.sin(a)*(size/2-1));
            ctx.fill(x,y,x+1,y+1,0xe6edf9e0);
        }
        for(int i=0;i<marks.size();i++){
            RaidNet.Mark m=marks.get(i); int x=sx(m.x()+.5),y=sz(m.z()+.5);
            for(int k=0;k<24;k++){double a=k*Math.TAU/24;int px=x+(int)Math.round(7*Math.cos(a)),py=y+(int)Math.round(7*Math.sin(a));ctx.fill(px,py,px+1,py+1,0xffff4040);}
            ctx.drawCenteredTextWithShadow(textRenderer,Integer.toString(i+1),x,y-4,0xfff6eeee);
        }
        drawCenterStar(ctx,sx(sync.x()),sz(sync.z()));
        if(mx>=left&&my>=top&&mx<left+size&&my<top+size){int color=clickable(wx(mx),wz(my))?0xffaafaeb:0xffeaa391;ctx.fill(mx-5,my,mx+6,my+1,color);ctx.fill(mx,my-5,mx+1,my+6,color);}
        ctx.drawCenteredTextWithShadow(textRenderer,t("north"),left+size/2,top+4,0xffece9d3);
        ctx.disableScissor();
        ctx.drawCenteredTextWithShadow(textRenderer,title,width/2,top-19,0xffd7f9ed);
        Text leftText=now<expires?notice:t("help");
        ctx.drawTextWithShadow(textRenderer,leftText,Math.max(5,left-16),top+size+10,0xfff8ede0);
        Text right=Text.translatable("christmas_raid.map.remaining",Math.max(0,capacity()-marks.size()));
        int textX=width-9-textRenderer.getWidth(right),textY=top+size+23;
        ctx.drawItem(bottleIcon,textX-19,textY-4);
        ctx.drawTextWithShadow(textRenderer,right,textX,textY,0xffe4e0a7);
    }
    private static final String[] STAR={
        ".....+.....", ".....+.....", "....+++....", "+++++*+++++", ".+++***+++.",
        "..++***++..", "...+***+...", "...++.++...", "..++...++..", "..+.....+.."
    };
    private static void drawCenterStar(DrawContext ctx,int cx,int cy){
        for(int row=0;row<STAR.length;row++) for(int col=0;col<STAR[row].length();col++){
            if(STAR[row].charAt(col)=='.')continue;
            int x=cx+col-5,y=cy+row-5;
            ctx.fill(x-1,y-1,x+2,y+2,0xff53351e);
        }
        for(int row=0;row<STAR.length;row++) for(int col=0;col<STAR[row].length();col++){
            char pixel=STAR[row].charAt(col);
            if(pixel=='.')continue;
            int x=cx+col-5,y=cy+row-5;
            ctx.fill(x,y,x+1,y+1,pixel=='*'?0xffffee9a:0xffffbd39);
        }
    }
    private int capacity(){
        if(client.player!=null && client.player.isCreative() && RaidClient.synced.creative_no_consume) return sync.max();
        return Math.min(sync.max(),Math.min(sync.count(),client.player==null?0:com.christmasraid.game.Strikes.bottles(client.player)));
    }
    private boolean clickable(int x,int z){
        double dx=x+.5-sync.x(),dz=z+.5-sync.z(); Tile t=tiles.get(ChunkPos.toLong(x>>4,z>>4));
        return dx*dx+dz*dz<=sync.range()*sync.range() && t!=null && t.departed==0 && world.isChunkLoaded(x>>4,z>>4);
    }
    private void deny(String key){notice=Text.translatable("christmas_raid.notice."+key);expires=System.nanoTime()/1_000_000+1600;RaidClient.uiSound("map_deny",.12f,.82f);}
    @Override public boolean mouseClicked(double x,double y,int button){
        if(x<left||y<top||x>=left+size||y>=top+size)return super.mouseClicked(x,y,button);
        int xx=wx(x),zz=wz(y);
        if(button==1){for(int i=marks.size()-1;i>=0;i--){var m=marks.get(i);if(Math.hypot(x-sx(m.x()+.5),y-sz(m.z()+.5))<=9){marks.remove(i);break;}}return true;}
        if(button!=0)return false;
        if(!clickable(xx,zz)){deny("location");return true;}
        RaidNet.Mark mark=new RaidNet.Mark(xx,zz);if(marks.contains(mark))return true;
        if(marks.size()>=capacity()){deny("used_up");return true;}
        marks.add(mark);RaidClient.uiSound("map_mark_ding",(float)RaidConfig.client.sound_mark_volume,.98f+.005f*marks.size());return true;
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER){
            if(marks.isEmpty()){deny("empty");return true;}
            ClientPlayNetworking.send(new RaidNet.Cast(RaidNet.PROTOCOL,List.copyOf(marks)));close();return true;
        }
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public void removed(){tiles.values().forEach(t->client.getTextureManager().destroyTexture(t.id));tiles.clear();
        if(client.player!=null&&client.getNetworkHandler()!=null&&ClientPlayNetworking.canSend(RaidNet.Close.ID))
            ClientPlayNetworking.send(new RaidNet.Close(RaidNet.PROTOCOL));
    }
}
