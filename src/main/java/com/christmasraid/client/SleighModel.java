package com.christmasraid.client;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import static net.minecraft.util.math.MathHelper.*;

/** Model coordinates are pixels, down is +Y and the team runs toward -Z. */
final class SleighModel {
    private static final int RED=0xe82137, GOLD=0xffbf35, DARK=0x381520, WHITE=0xfff9ed,
            BROWN=0xad502b, LIGHT=0xfbb86a, GREEN=0x069d5e, SKIN=0xffb385;
    private final SmoothMesh sled=new SmoothMesh(),runner=new SmoothMesh(),santa=new SmoothMesh(),
            arm=new SmoothMesh(),beard=new SmoothMesh(),pom=new SmoothMesh(),bag=new SmoothMesh(),
            neck=new SmoothMesh(),body=new SmoothMesh(),leg=new SmoothMesh(),head=new SmoothMesh(),
            horn=new SmoothMesh(),nose=new SmoothMesh(),lead=new SmoothMesh();
    SleighModel(){
        sled.lathe(RED,20,0,0,0,-14,14,19,0,-10,14,18,0,-4,12,16,0,0,8,12,0,1,.01f,.01f,0);
        sled.lathe(DARK,20,0,0,0,-15,13,18,0,-14,15,20,0,-11,14,19,0);
        sled.lathe(GOLD,20,0,0,0,-15,1,1,0,-15,14,19,0,-14,15.3f,20.4f,0,-12,14.9f,20,0);
        for(int s=-1;s<=1;s+=2){
            for(int z=-10;z<=10;z+=20)sled.tube(DARK,1.6f,s*10,-5,z,s*10,6,z);
            sled.ball(GOLD,s*14,-8,0,1.4f,2.8f,3);
            sled.ball(DARK,s*6,-16,-10,3.7f,4,4);
        }
        for(int c:new int[]{DARK,GOLD}){
            float y=c==DARK?0:-1.25f;
            runner.tube(c,c==DARK?2:1.35f,0,2+y,21,0,y,17,0,y,-17,0,-1+y,-21,0,-4+y,-24,0,-8+y,-25,0,-11+y,-23,0,-11+y,-20);
        }
        runner.ball(GOLD,0,-11,-20,2,2,2);
        santa.ball(RED,0,-23,-3,10,11,9);
        santa.lathe(DARK,16,0,-19,-3,-2,10,9,0,1,10,9,0);
        santa.ball(GOLD,0,-19,-12,3.5f,2.6f,1.2f);
        santa.ball(SKIN,0,-37,-4,8,8,7);
        santa.lathe(RED,16,0,-42,-4,-10,1,1,7,-8,3,3,4,-5,5,5,2,0,8,7,0);
        santa.ball(DARK,0,-42,-4,9.3f,2.8f,8.3f);
        santa.ball(WHITE,0,-43,-4,9.5f,2.6f,8.5f);
        pom.ball(WHITE,0,0,0,3.3f,3.3f,3.3f);
        for(int s=-1;s<=1;s+=2){
            santa.ball(DARK,s*3,-37,-10.4f,1,1.7f,.8f);
            santa.ball(WHITE,s*3,-37.6f,-11,.36f,.45f,.35f);
            santa.ball(WHITE,s*3,-39.5f,-10,2.2f,.8f,.9f);
            beard.ball(WHITE,s*3,0,-1,4,2.2f,2.4f);
            beard.ball(WHITE,s*5,4,1,3.2f,5,3.8f);
        }
        santa.ball(0xff7254,0,-35,-12,2.3f,1.95f,2.2f);
        beard.ball(WHITE,0,4,1,7,5,4);
        beard.ball(0xe2edf9,0,8,1,4.2f,3.2f,3);
        arm.ball(RED,0,0,-4,3.5f,3.5f,7);
        arm.ball(WHITE,0,0,-9,3.8f,3.8f,2);
        arm.ball(DARK,0,0,-12,3,3.3f,3.5f);
        bag.lathe(GREEN,16,0,0,0,-11,4,4,0,-8,8,7,0,-3,10,9,0,3,10,9,0,9,6,6,0,10,.01f,.01f,0);
        neck.ball(DARK,0,0,0,5,2,5);neck.ball(GOLD,0,-1,0,5,1.6f,5);
        neck.lathe(GREEN,12,0,0,0,-6,7,6,0,-4,6,5,0,0,3,3,0);
        neck.ball(RED,0,-6,0,4.5f,3,4);neck.ball(GOLD,0,-8,0,1,2,4);
        body.ball(BROWN,0,0,0,6,5.8f,11);
        body.ball(LIGHT,0,-1,10,2.1f,2,4);
        body.ball(BROWN,0,-5,-7,4.5f,8,4.5f);
        body.ball(WHITE,0,0,-8,4.8f,5.6f,4.5f);
        body.ball(RED,0,-6,-8,5,2.2f,5.2f);
        body.ball(GOLD,0,-4,-13,1.7f,2,1.7f);
        leg.ball(BROWN,0,4,0,1.65f,6,1.65f);
        leg.ball(LIGHT,0,8,0,1.7f,2,1.7f);
        leg.ball(DARK,0,10,0,1.95f,2,2.4f);
        head.ball(BROWN,0,0,-2,5.5f,5,6);
        head.ball(LIGHT,0,1,-7,4,3,4.5f);
        nose.ball(DARK,0,0,0,2.6f,1.9f,2.1f);
        for(int s=-1;s<=1;s+=2){
            head.ball(BROWN,s*5,-2,0,3.3f,1.9f,2);
            head.ball(LIGHT,s*6,-2,-1.4f,2,1,1);
            head.ball(DARK,s*3.6f,-1,-6,1.2f,1.7f,1);
            head.ball(WHITE,s*3.6f,-1.5f,-6.9f,.48f,.48f,.48f);
            for(int c:new int[]{DARK,LIGHT}){
                float r=c==DARK?1.25f:.88f;
                float offset=c==DARK?0:.65f;
                horn.tube(c,r,s*(2+offset),0,0,s*(4+offset),-4,1,s*(5+offset),-8,3,s*(6+offset),-11,3);
                horn.tube(c,r,s*(4+offset),-4,1,s*(5+offset),-6,-2,s*(5+offset),-9,-3);
                horn.tube(c,r,s*(5+offset),-8,3,s*(8+offset),-9,5);
            }
        }
        lead.tube(DARK,.55f,0,0,0,0,1.5f,-8,0,0,-16);
    }
    private static void draw(MatrixStack m,VertexConsumer v,SmoothMesh mesh,float x,float y,float z,float pitch){
        m.push();m.translate(x,y,z);if(pitch!=0)m.multiply(RotationAxis.POSITIVE_X.rotation(pitch));mesh.draw(m,v);m.pop();
    }
    private static float pitch(float phase){return -cos(phase)*.05f;}
    private static float bladePitch(float phase,int side){return .008f*sin(phase*3+side);}
    // Local tip after the runner's own pivot and the moving sled frame, in pixels.
    static net.minecraft.util.math.Vec3d runnerTip(float time,int side){
        float phase=time*.7f,blade=bladePitch(phase,side),body=pitch(phase);
        double y=6-9.25*cos(blade)+25*sin(blade),z=-9.25*sin(blade)-25*cos(blade);
        return new net.minecraft.util.math.Vec3d(side*10,sin(phase)*.25+y*cos(body)-z*sin(body),y*sin(body)+z*cos(body));
    }
    void render(MatrixStack m,VertexConsumer v,float time,float pulse){
        float phase=time*.7f,bob=sin(phase)*.25f;
        m.scale(1/16f,1/16f,1/16f);
        m.push();m.translate(0,bob,0);m.multiply(RotationAxis.POSITIVE_X.rotation(pitch(phase)));
        sled.draw(m,v);
        for(int s=-1;s<=1;s+=2){
            draw(m,v,runner,s*10,6,0,bladePitch(phase,s));
            draw(m,v,arm,s*9,-26,-3,s==1?-1.1f+.48f*sin(time*.18f):.22f);
        }
        santa.draw(m,v);
        draw(m,v,beard,0,-33,-10,.08f*sin(phase-.6f));
        draw(m,v,pom,.8f*sin(phase-.8f),-52,3,0);
        m.push();m.translate(0,-21,10);float breath=1+.04f*sin(time*.2f);
        m.scale(breath,breath,breath);bag.draw(m,v);m.translate(0,-10,0);
        m.scale(1+pulse,1-pulse,1+pulse);neck.draw(m,v);m.pop();m.pop();
        for(int i=0;i<4;i++){
            int x=i%2==0?-13:13,z=i<2?-42:-73;
            float t=phase+i*.72f;
            m.push();m.translate(x,-9+bob,z);body.draw(m,v);
            for(int j=0;j<4;j++)draw(m,v,leg,j%2==0?-3:3,3,j<2?-6:6,sin(t+(j==0||j==3?0:PI))*.72f);
            m.translate(0,-12,-9);m.multiply(RotationAxis.POSITIVE_X.rotation(sin(t+.4f)*.12f));
            head.draw(m,v);draw(m,v,horn,0,-4,-1,sin(t-.5f)*.06f);
            if(i==2)headlight(m,v);else draw(m,v,nose,0,1,-11,0);
            m.pop();
        }
        for(int s=-1;s<=1;s+=2)for(int j=0;j<3;j++){
            float from=j==0?-9:j==1?-32:-56, to=j==0?-32:j==1?-56:-81;
            float y0=j==0?-23:-16+1.28f*sin(phase+j);
            float y1=-16+1.28f*sin(phase+j+1);
            float dx=j==0?s*4:0, length=from-to;
            m.push();m.translate(s*(j==0?9:13),y0+bob,from);
            m.multiply(RotationAxis.POSITIVE_Y.rotation((float)Math.atan2(-dx,length)));
            float horizontal=(float)Math.hypot(dx,length);
            m.multiply(RotationAxis.POSITIVE_X.rotation((float)Math.atan2(y1-y0,horizontal)));
            m.scale(1,1,(float)Math.hypot(horizontal,y1-y0)/16);lead.draw(m,v);m.pop();
        }
    }
    private final SmoothMesh redNose=new SmoothMesh();
    {redNose.ball(RED,0,1,-11,2.7f,2,2.2f);redNose.ball(WHITE,0,.4f,-13,.5f,.5f,.5f);}
    private void headlight(MatrixStack m,VertexConsumer v){redNose.draw(m,v);}
}
