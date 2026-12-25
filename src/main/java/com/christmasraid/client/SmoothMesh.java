package com.christmasraid.client;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;
import java.util.ArrayList;

/** Cached quad strips in model pixels. A profile consists of (height, radius, depth, offset Z). */
final class SmoothMesh {
    private record Vertex(float x,float y,float z,float nx,float ny,float nz,int color) {
        void draw(MatrixStack.Entry m,VertexConsumer v){
            v.vertex(m,x,y,z).color(color).texture(.004f,.004f).overlay(OverlayTexture.DEFAULT_UV)
                    .light(0xf000f0).normal(m,nx,ny,nz);
        }
    }
    private final ArrayList<Vertex> vertices=new ArrayList<>();
    void draw(MatrixStack m,VertexConsumer v){
        var entry=m.peek();
        for(int i=0;i<vertices.size();i++)vertices.get(i).draw(entry,v);
    }
    private void join(Vertex[] a,Vertex[] b){
        for(int j=0;j<a.length;j++){
            int k=(j+1)%a.length;
            vertices.add(a[j]);vertices.add(b[j]);vertices.add(b[k]);vertices.add(a[k]);
        }
    }
    void lathe(int color,int n,float x,float y,float z,float... profile){
        Vertex[] previous=null;
        for(int i=0;i<profile.length;i+=4){
            float r=profile[i+1],d=profile[i+2];
            int a=Math.max(0,i-4),b=Math.min(profile.length-4,i+4);
            float dy=profile[b]-profile[a],dr=profile[b+1]-profile[a],dd=profile[b+2]-profile[a],dz=profile[b+3]-profile[a+3];
            Vertex[] row=new Vertex[n];
            for(int j=0;j<n;j++){
                double angle=j*Math.TAU/n;
                float c=(float)Math.cos(angle),s=(float)Math.sin(angle);
                var normal=new Vector3f(d*dy*c,-d*dr*c*c-r*s*(dd*s+dz),r*dy*s).normalize();
                row[j]=new Vertex(x+r*c,y+profile[i],z+profile[i+3]+d*s,normal.x,normal.y,normal.z,0xff000000|color);
            }
            if(previous!=null)join(previous,row);
            previous=row;
        }
    }
    void ball(int color,float x,float y,float z,float w,float h,float d){
        int steps=Math.max(w,Math.max(h,d))>4?6:4;
        float[] profile=new float[4*(steps+1)];
        for(int j=0;j<=steps;j++){
            double a=Math.PI*j/steps;
            float r=Math.max(.001f,(float)Math.sin(a));
            profile[4*j]=-h*(float)Math.cos(a);profile[4*j+1]=r*w;profile[4*j+2]=r*d;
        }
        lathe(color,steps==6?12:8,x,y,z,profile);
    }
    void tube(int color,float radius,float... points){
        Vertex[] previous=null;
        var axis=new Vector3f();
        for(int i=0;i<points.length;i+=3){
            int a=Math.max(0,i-3),b=Math.min(points.length-3,i+3);
            var dir=new Vector3f(points[b]-points[a],points[b+1]-points[a+1],points[b+2]-points[a+2]).normalize();
            if(i==0)axis.set(Math.abs(dir.x)>.9f?0:1,Math.abs(dir.x)>.9f?1:0,0);
            axis.fma(-axis.dot(dir),dir).normalize();
            var side=axis.cross(dir,new Vector3f());
            Vertex[] row=new Vertex[6];
            for(int j=0;j<6;j++){
                double angle=j*Math.TAU/6;
                var normal=new Vector3f(axis).mul((float)Math.cos(angle)).fma((float)Math.sin(angle),side);
                row[j]=new Vertex(points[i]+normal.x*radius,points[i+1]+normal.y*radius,points[i+2]+normal.z*radius,normal.x,normal.y,normal.z,0xff000000|color);
            }
            if(previous!=null)join(previous,row);
            previous=row;
        }
    }
}
