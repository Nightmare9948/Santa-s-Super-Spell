package com.christmasraid.client;

import java.util.ArrayList;
import java.util.List;
import static java.lang.Math.*;

/** Pixel coordinates relative to the centre of the bottom face. Front is +Z. */
final class ItemMeshBuilder {
    static final int SATIN=0, CORK=1, SEAL=2, GLASS=3, LIQUID=4;
    static final double LIQ_X=3.70, LIQ_Z=2.90, LIQ_R=.30, LIQ_Y0=1.95, LIQ_H0=7.05;
    private static final double LIQ_HIGHLIGHT=7.20;
    private static final int GOLD=0xffffba31, LIGHT=0xffffeb91, BRONZE=0xffb95b13,
            RED=0xffea193a, RUBY=0xff9c102c, WHITE=0xffffffff;
    record V(double x,double y,double z,double nx,double ny,double nz,double u,double v,int color) {}
    record Face(int material,V[] corners) {}
    private final List<Face> faces=new ArrayList<>();
    private final int n,small;
    private final boolean full;
    ItemMeshBuilder(boolean full,boolean bottle){
        this.full=full; n=full?24:12; small=full?8:6;
        if(bottle)bottle();else bell();
    }
    List<Face> faces(){return faces;}
    private void join(int mat,V[] a,V[] b){
        if(a==null)return;
        for(int i=0;i<a.length-1;i++) faces.add(new Face(mat,new V[]{a[i],b[i],b[i+1],a[i+1]}));
    }
    private record Row(double y,double r,int tint) {}
    private static Row at(double y,double radius,int tint){return new Row(y,max(.001,radius),tint);}

    // Traverse upwards outside and downwards inside. The profile derivative gives
    // a shared smooth normal even at the seam and on the inside of the bell.
    private void lathe(int mat,int sides,double x,double z,double depth,Row... profile){
        V[] prev=null;
        for(int j=0;j<profile.length;j++){
            Row p=profile[j],a=profile[max(0,j-1)],b=profile[min(profile.length-1,j+1)];
            double dy=b.y-a.y,dr=b.r-a.r;
            V[] row=new V[sides+1];
            for(int i=0;i<=sides;i++){
                double u=(double)i/sides,c=cos(TAU*u),s=sin(TAU*u);
                double nx=dy*c,ny=-dr,nz=dy*s/depth,len=sqrt(nx*nx+ny*ny+nz*nz);
                row[i]=new V(x+c*p.r,p.y,z+s*p.r*depth,nx/len,ny/len,nz/len,u,1-j/(profile.length-1.0),p.tint);
            }
            join(mat,prev,row);prev=row;
        }
    }
    private void ball(int tint,double x,double y,double z,double w,double h,double d){
        Row[] rows=new Row[5];
        for(int j=0;j<rows.length;j++)rows[j]=at(y-h*cos(PI*j/4),w*sin(PI*j/4),tint);
        lathe(SATIN,small,x,z,d/w,rows);
    }
    // Sweep elliptical sections along a path. Narrow, flat sections form ribbons.
    private record Knot(double x,double y,double z,double width,double depth) {}
    private static Knot k(double x,double y,double z,double w,double d){return new Knot(x,y,z,w,d);}
    private void tube(int tint,Knot... path){
        V[] prev=null;
        int sides=full?6:4;
        for(int j=0;j<path.length;j++){
            Knot p=path[j],a=path[max(0,j-1)],b=path[min(path.length-1,j+1)];
            double angle=atan2(b.y-a.y,b.x-a.x),dx=sin(angle),dy=-cos(angle);
            V[] row=new V[sides+1];
            for(int i=0;i<=sides;i++){
                double u=(double)i/sides,c=cos(TAU*u),s=sin(TAU*u);
                double len=hypot(c/p.width,s/p.depth);
                row[i]=new V(p.x+dx*c*p.width,p.y+dy*c*p.width,p.z+s*p.depth,
                        dx*c/p.width/len,dy*c/p.width/len,s/p.depth/len,u,j/(path.length-1.0),tint);
            }
            join(SATIN,prev,row);prev=row;
        }
    }
    // The decal follows the shell, with a small normal offset to avoid coplanar faces.
    private void seal(double depth,double angle,Row... rows){
        seal(depth,angle,.095,rows);
    }
    private void seal(double depth,double angle,double offset,Row... rows){
        V[] prev=null;
        for(Row p:rows){
            V[] row=new V[7];
            for(int i=0;i<=6;i++){
                double u=i/6.0,t=PI/2+(u-.5)*angle,c=cos(t),s=sin(t),r=p.r+offset;
                row[i]=new V(c*r,p.y,s*r*depth,c,0,s,u,1-(p.y-rows[0].y)/(rows[rows.length-1].y-rows[0].y),p.tint);
            }
            join(SEAL,prev,row);prev=row;
        }
    }
    private void bow(double y,double z,double size){
        bow(y,z,size,0);
    }
    private void bow(double y,double z,double size,double tailForward){
        for(int s=-1;s<=1;s+=2){
            double x=s*size;
            tube(RED,k(0,y,z,.32*size,.33*size),k(1.2*x,y+.38*size,z,.85*size,.56*size),
                    k(2.18*x,y+.68*size,z-.13*size,1.08*size,.64*size),k(2.74*x,y+.81*size,z-.22*size,.88*size,.49*size),
                    k(3*x,y+.88*size,z-.35*size,.06,.06));
            tube(s<0?RUBY:RED,k(.2*x,y,z-.2,.26*size,.13),k(x,y-.8*size,z+.15+.25*tailForward,.52*size,.16),
                    k(1.8*x,y-1.5*size,z+.25+.65*tailForward,.6*size,.16),k(2.2*x,y-2.75*size,z+.55+tailForward,.71*size,.1),
                    k(2.34*x,y-2.93*size,z+.5+tailForward,.04,.04));
        }
        ball(RUBY,0,y,z+.2,.76*size,.84*size,.72*size);
    }
    private static final int ICE=0x65bba6ff, EDGE=0x7edeedff;
    private record Stop(double y,int color) {}
    private static final Stop[] FLUID={
            new Stop(1.52,0xff590416),new Stop(1.58,0xff6d061c),new Stop(2.11,0xff7d081f),
            new Stop(3.32,0xff8b0c24),new Stop(4.82,0xff98112d),new Stop(6.2,0xffa31734),
            new Stop(7.18,0xffad1e3b),new Stop(7.23,0xffb22641)};
    private static int mix(int from,int to,double t){
        int rgb=0xff000000;
        for(int shift=0;shift<24;shift+=8){
            int a=from>>>shift&255,b=to>>>shift&255;
            rgb|=(int)round(a*(1-t)+b*t)<<shift;
        }
        return rgb;
    }
    private static int fluidAt(double y){
        if(y<=FLUID[0].y)return FLUID[0].color;
        for(int i=1;i<FLUID.length;i++){
            Stop a=FLUID[i-1],b=FLUID[i];
            if(y<=b.y)return mix(a.color,b.color,(y-a.y)/(b.y-a.y));
        }
        return FLUID[FLUID.length-1].color;
    }
    static int fluidColor(double y){return fluidAt(y);}
    static int fluidTopColor(){return mix(fluidAt(7.23),WHITE,.12);}
    static float[][] liquidRing(){
        double[][] outline=ring(rect(0,LIQ_X,LIQ_Z,LIQ_R,WHITE));
        float[][] points=new float[outline.length][2];
        for(int i=0;i<outline.length;i++){
            points[i][0]=(float)outline[i][0];
            points[i][1]=(float)outline[i][1];
        }
        return points;
    }
    // Only used to bake the opaque compatibility model, never the transparent shell.
    static int fallbackGlass(double y,boolean edge){
        int glass=edge?EDGE:ICE;
        return y<=7.20?mix(fluidAt(y),glass,(glass>>>24)/255.0):(edge?0xffeff6ff:0xffd6daff);
    }
    private record Rect(double y,double x,double z,double r,int tint) {}
    private static Rect rect(double y,double x,double z,double r,int tint){return new Rect(y,x,z,r,tint);}
    // Four broad panels alternating with four narrow, planar bevels, wound outwards.
    private static double[][] ring(Rect p){
        double x=p.x,z=p.z,r=p.r;
        return new double[][]{{x,-z+r},{x,z-r},{x-r,z},{-x+r,z},
                {-x,z-r},{-x,-z+r},{-x+r,-z},{x-r,-z}};
    }
    private static V rectVertex(Rect p,double[] xz,double nx,double ny,double nz,double u,double v){
        return new V(xz[0],p.y,xz[1],nx,ny,nz,u,v,p.tint);
    }
    private void loftRect(int mat,boolean caps,Rect... rows){
        for(int j=1;j<rows.length;j++){
            Rect a=rows[j-1],b=rows[j];
            double[][] lo=ring(a),hi=ring(b);
            for(int i=0;i<8;i++){
                int k=(i+1)%8;
                double dx=lo[k][0]-lo[i][0],dz=lo[k][1]-lo[i][1];
                double dy=b.y-a.y,sx=hi[i][0]-lo[i][0],sz=hi[i][1]-lo[i][1];
                double nx=dy*dz,ny=sz*dx-sx*dz,nz=-dy*dx;
                double len=sqrt(nx*nx+ny*ny+nz*nz);
                // Continuous vertical UV on the main wall; sample the frosted texture edge on bevels.
                boolean bevel=(i&1)!=0,wall=mat==GLASS&&a.y>=1.40&&b.y<=9.80;
                double u0=bevel?.01:0,u1=bevel?.07:1;
                double v0=wall?(9.80-a.y)/8.40:1,v1=wall?(9.80-b.y)/8.40:0;
                if(mat==GLASS&&!wall){v0=.07;v1=.01;}
                faces.add(new Face(mat,new V[]{rectVertex(a,lo[i],nx/len,ny/len,nz/len,u0,v0),
                        rectVertex(b,hi[i],nx/len,ny/len,nz/len,u0,v1),
                        rectVertex(b,hi[k],nx/len,ny/len,nz/len,u1,v1),
                        rectVertex(a,lo[k],nx/len,ny/len,nz/len,u1,v0)}));
            }
        }
        rectCap(mat,rows[0],false);
        if(caps)rectCap(mat,rows[rows.length-1],true);
    }
    private void rectCap(int mat,Rect p,boolean top){
        double[][] perimeter=ring(p);
        V center=rectVertex(p,new double[]{0,0},0,top?1:-1,0,.5,.5);
        for(int i=0;i<8;i++){
            int k=(i+1)%8;
            double[] a=perimeter[i],b=perimeter[k];
            double ny=top?1:-1;
            V va=rectVertex(p,a,0,ny,0,.5+a[0]/(2*p.x),.5+a[1]/(2*p.z));
            V vb=rectVertex(p,b,0,ny,0,.5+b[0]/(2*p.x),.5+b[1]/(2*p.z));
            faces.add(new Face(mat,top?new V[]{center,vb,va,va}:new V[]{center,va,vb,vb}));
        }
    }
    private void bottleSeal(){
        double z=4.62;
        faces.add(new Face(SEAL,new V[]{new V(-2.25,3.10,z,0,0,1,0,1,WHITE),
                new V(2.25,3.10,z,0,0,1,1,1,WHITE),new V(2.25,7.60,z,0,0,1,1,0,WHITE),
                new V(-2.25,7.60,z,0,0,1,0,0,WHITE)}));
    }
    private void bottle(){
        lathe(CORK,n,0,0,1,at(13.2,0,WHITE),at(13.2,1.5,WHITE),at(13.92,1.65,WHITE),
                at(14.18,2.04,WHITE),at(15.2,2.12,WHITE),at(15.5,1.91,WHITE),at(15.54,0,WHITE));
        lathe(SATIN,n,0,0,1,at(11.61,1.84,BRONZE),at(11.8,2.17,GOLD),at(12.1,2.19,LIGHT),at(12.3,1.74,GOLD));
        lathe(SATIN,n,0,0,1,at(12.16,1.81,RUBY),at(12.33,2,RED),at(12.78,2,RED),at(12.91,1.8,RUBY));
        bow(12.35,2.03,.72,1.8);
        tube(RED,k(-1.1,14.1,1.49,.46,.2),k(-1.46,13.48,1.7,.42,.27),k(-1.6,12.72,1.4,.19,.16));
        ball(RED,-1.6,12.7,1.42,.26,.43,.26);
        tube(GOLD,k(.2,12.1,2.43,.09,.09),k(.98,11.57,2.85,.1,.1),k(1.2,10.75,4.96,.08,.08));
        lathe(SATIN,small,1.2,4.96,1,at(9.64,0,BRONZE),at(9.65,.82,BRONZE),at(9.86,.83,LIGHT),
                at(10.19,.57,GOLD),at(10.68,.44,LIGHT),at(10.82,0,GOLD));
        if(full)ball(GOLD,1.2,9.61,4.96,.25,.23,.25);
        // One glass exterior, with a flat bottom and a lip that ends at the cork.
        List<Rect> shellRows=new ArrayList<>();
        shellRows.add(rect(1.10,4.65,3.85,.55,WHITE));
        shellRows.add(rect(1.40,5,4.20,.65,WHITE));
        // Subdivision preserves the same vertical wall and UVs, including in the opaque fallback.
        for(double y:new double[]{1.95,2.11,3.32,4.82,6.20,7.05,7.20,7.25,9.80})
            shellRows.add(rect(y,5,4.20,.65,WHITE));
        shellRows.addAll(List.of(rect(10.70,4.30,3.60,.60,WHITE),rect(11.45,1.95,1.85,.60,WHITE),
                rect(11.66,1.83,1.75,.86,WHITE),rect(12.92,1.75,1.70,.85,WHITE),
                rect(13.03,2.25,2.05,.95,WHITE),rect(13.61,2.25,2.05,.95,WHITE),
                rect(13.86,1.46,1.40,.72,WHITE)));
        loftRect(GLASS,false,shellRows.toArray(Rect[]::new));

        // Independent solid liquid block. Remap the existing gradient to the new fill height.
        List<Rect> liquid=new ArrayList<>();
        for(Stop stop:FLUID){
            if(stop.y>=7.18)break;
            double y=LIQ_Y0+(stop.y-1.52)*(LIQ_H0-LIQ_Y0)/(7.18-1.52);
            liquid.add(rect(y,LIQ_X,LIQ_Z,LIQ_R,fluidColor(stop.y)));
        }
        liquid.add(rect(LIQ_H0,LIQ_X,LIQ_Z,LIQ_R,fluidColor(7.18)));
        liquid.add(rect(LIQ_HIGHLIGHT,LIQ_X,LIQ_Z,LIQ_R,fluidTopColor()));
        loftRect(LIQUID,true,liquid.toArray(Rect[]::new));
        bottleSeal();
    }
    private void bell(){
        lathe(SATIN,n,0,0,1,at(10.72,0,0xff50202a),at(9.4,2.55,0xff602327),at(6,3.06,0xff733120),
                at(4.46,3.64,0xff8a3e13),at(2.78,4.98,BRONZE),at(2.48,5.36,GOLD),at(2.58,5.78,LIGHT),
                at(2.96,5.85,GOLD),at(3.3,5.56,BRONZE),at(3.43,5.12,GOLD),at(4.39,4.36,0xffffd359),
                at(5,4.09,BRONZE),at(5.18,4.25,GOLD),at(5.47,4.2,LIGHT),at(5.62,3.91,GOLD),at(7,3.66,0xffefa122),
                at(8.6,3.52,0xffffc94d),at(9.9,3.27,0xffffdc72),at(11,2.61,GOLD),at(11.73,1.54,LIGHT),at(11.92,0,GOLD));
        tube(BRONZE,k(0,2,0,.23,.23),k(0,11,0,.3,.3));
        ball(0xffd7831d,0,2.15,0,1.19,1.18,1.19);
        Knot[] ring=new Knot[full?19:11];
        for(int i=0;i<ring.length;i++){
            double a=TAU*i/(ring.length-1);
            ring[i]=k(1.63*sin(a),13.13-1.82*cos(a),0,.42,.42);
        }
        tube(GOLD,ring);
        seal(1,1.08,at(5.62,3.91,LIGHT),at(7,3.66,LIGHT),at(8.6,3.52,LIGHT),at(9.46,3.36,LIGHT));
        bow(11.81,2.89,1.12);
        for(int s=-1;s<=1;s+=2){
            tube(0xff11865b,k(.15*s,11.4,3.52,.16,.1),k(1.34*s,11.58,3.51,.68,.28),
                    k(1.79*s,11.75,3.44,.41,.24),k(2.48*s,11.99,3.38,.68,.22),k(3.48*s,12.38,3.1,.015,.02));
            ball(RED,.54*s,11.5,3.94,.53,.54,.52);
        }
        ball(0xffff4351,0,10.83,4.04,.54,.56,.53);
    }
}
