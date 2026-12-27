package com.christmasraid.client;

import com.christmasraid.config.RaidConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Client-only feedback, scoped to the owner and physical hand of an item draw. */
public final class ItemMotion {
    static final int BELL=0, BOTTLE=1;
    private static final float DEG=(float)(Math.PI/180), MAX_TILT=12*DEG, V_MAX=4;
    private static final float SIGN_PITCH=1, SIGN_ROLL=1, BELL_LEVER_SIGN=-1;
    private static final float WOBBLE_MIN=.45f*DEG, WOBBLE_MAX=.75f*DEG;
    private static final long WOBBLE_MIN_T=150_000_000L, WOBBLE_MAX_T=350_000_000L;
    private static final float DY_MAX=.06f, DY_VREF=1.2f, PIVOT_BELL=13.13f/16, PIVOT_BOTTLE=1.5f/16;
    private static final float BELL_OMEGA=11, BELL_DAMPING=.55f, BOTTLE_OMEGA=14, BOTTLE_DAMPING=.65f;
    private static final float WOBBLE_OMEGA=16, WOBBLE_DAMPING=.95f, DY_OMEGA=10, DY_DAMPING=.60f;
    private static final float DEAD_ZONE=.04f, IDLE_SPEED=.05f, SHELL_FADE_START=.12f, SHELL_FADE_END=.32f;
    private static final float ANGLE_EPS=.03f*DEG, ANGLE_SPEED_EPS=.001f, DY_EPS=.0002f, DY_SPEED_EPS=.0005f;
    private static final float MAX_DT=.05f, MAX_STEP=.0125f, MIN_DETERMINANT=1e-8f;
    private static final float LIQ_X=(float)ItemMeshBuilder.LIQ_X, LIQ_Z=(float)ItemMeshBuilder.LIQ_Z,
            LIQ_Y0=(float)ItemMeshBuilder.LIQ_Y0, LIQ_H0=(float)ItemMeshBuilder.LIQ_H0;
    private static final float SIGN_LIQ_X=1, SIGN_LIQ_Z=1, V_MAX_LIQ=4, MAX_RISE=1.4f;
    private static final float SLOPE_OMEGA=13, SLOPE_DAMPING=.32f, SLOPE_EPS=.002f, SLOPE_SPEED_EPS=.004f;
    private static final float SLOPE_FADE_START=.25f, SLOPE_FADE_END=.50f;
    private static final float LIQ_BOTTOM_LIMIT=1.90f, LIQ_TOP_LIMIT=9.40f, MIN_THICKNESS=.60f;
    private static final float FALL_VY=-.15f, FALL_DISTANCE=.60f, LIFT_PIXELS=1.70f, LIFT_OMEGA=16, LIFT_DAMPING=.90f;
    private static final float BOTTOM_CURVE=.28f, TOP_CURVE=.35f, LIFT_EPS=.002f, LIFT_SPEED_EPS=.007f;
    private static final float LAND_SPEED=1.5f, LAND_SPEED_REF=8, IMPULSE=30, MAX_BOUNCE=.90f;
    private static final float BOUNCE_OMEGA=14, BOUNCE_DAMPING=.35f, BOUNCE_EPS=.002f, BOUNCE_SPEED_EPS=.004f;
    private static final float BOUNCE_FADE_START=.34f, BOUNCE_FADE_END=.52f;
    private static final float UV_INSET=.015f, UV_SCALE=.97f;
    private static final float[][] LIQUID_OUTLINE=ItemMeshBuilder.liquidRing();
    private static final LiquidMesh SIMPLE_MESH=new LiquidMesh(1), FULL_MESH=new LiquidMesh(2);
    private static final long RESET_AFTER=300_000_000L, REUSE_FOR=500_000L, EXPIRE_AFTER=2_500_000_000L,
            PRUNE_EVERY=2_000_000_000L;
    private static final ThreadLocal<Context> CONTEXT=ThreadLocal.withInitial(Context::new);

    private ItemMotion(){}

    private record Key(UUID owner,boolean leftHanded,int kind){}

    private static final class Scope {
        ModelTransformationMode mode;
        LivingEntity owner;
        boolean leftHanded;
        State bottleState;
        LiquidBuffer liquid;
    }

    private static final class Context {
        final ArrayList<LivingEntity> owners=new ArrayList<>();
        final ArrayList<Scope> scopes=new ArrayList<>();
        final Map<Key,State> states=new HashMap<>();
        int ownerDepth,modeDepth;
        long nextPrune;
        WeakReference<ClientWorld> world=new WeakReference<>(null);
    }

    private static final class Spring {
        float value,velocity;
        void reset(){value=velocity=0;}
        void step(float target,float omega,float damping,float dt,int steps){
            for(int i=0;i<steps;i++){
                velocity+=((target-value)*omega*omega-2*damping*omega*velocity)*dt;
                value+=velocity*dt;
            }
        }
        void snap(float distance,float speed){
            if(Math.abs(value)<distance&&Math.abs(velocity)<speed)reset();
        }
    }

    private static final class Wobble {
        final Spring spring=new Spring();
        float target;
        long nextTurn;
        void reset(){spring.reset();target=0;nextTurn=0;}
        void step(long now,float strength,float dt,int steps){
            if(strength==0){target=0;nextTurn=0;}
            else if(nextTurn==0||now-nextTurn>=0){
                var random=ThreadLocalRandom.current();
                float sign=target==0?(random.nextBoolean()?1:-1):-Math.signum(target);
                target=sign*random.nextFloat(WOBBLE_MIN,WOBBLE_MAX);
                nextTurn=now+random.nextLong(WOBBLE_MIN_T,WOBBLE_MAX_T);
            }
            spring.step(target*strength,WOBBLE_OMEGA,WOBBLE_DAMPING,dt,steps);
            if(strength==0)spring.snap(ANGLE_EPS,ANGLE_SPEED_EPS);
        }
    }

    private static final class State {
        final Spring pitch=new Spring(),roll=new Spring(),height=new Spring();
        final Spring slopeX=new Spring(),slopeZ=new Spring(),lift=new Spring(),bounce=new Spring();
        final Wobble wobbleX=new Wobble(),wobbleZ=new Wobble();
        final Matrix4f adjustment=new Matrix4f();
        final Matrix3f normalRotation=new Matrix3f();
        final Quaternionf rotation=new Quaternionf(),yawFrame=new Quaternionf();
        final Vector3f pivot=new Vector3f();
        long lastUpdate,lastSeen;
        BakedModel carrier;
        boolean initialized;
        float idleSeconds,rx,rz,dy;
        float levelSeconds,sx,sz;
        float w,b,bounceSeconds,lastVy;
        boolean lastOnGround=true,fellFar;

        void resetShell(){
            pitch.reset();roll.reset();height.reset();wobbleX.reset();wobbleZ.reset();
            idleSeconds=rx=rz=dy=0;
        }

        void resetSlope(){
            slopeX.reset();slopeZ.reset();
            levelSeconds=sx=sz=0;
        }

        void reset(){
            resetShell();resetSlope();lift.reset();bounce.reset();
            w=b=bounceSeconds=lastVy=0;
            lastOnGround=true;fellFar=false;
        }
    }

    public static void beginOwner(LivingEntity entity,boolean leftHanded){
        Context c=CONTEXT.get();
        if(c.ownerDepth==c.owners.size())c.owners.add(entity);
        else c.owners.set(c.ownerDepth,entity);
        c.ownerDepth++;
    }

    public static void endOwner(){
        Context c=CONTEXT.get();
        if(c.ownerDepth>0)c.owners.set(--c.ownerDepth,null);
    }

    public static void setMode(ModelTransformationMode mode,boolean leftHanded){
        Context c=CONTEXT.get();
        if(c.modeDepth==c.scopes.size())c.scopes.add(new Scope());
        Scope scope=c.scopes.get(c.modeDepth++);
        scope.mode=mode;
        scope.leftHanded=leftHanded;
        scope.owner=c.ownerDepth==0?null:c.owners.get(c.ownerDepth-1);
        long now=System.nanoTime();
        if(!enabled(RaidConfig.client))c.states.clear();
        else if(!c.states.isEmpty()&&now-c.nextPrune>=0){
            c.states.values().removeIf(s->now-s.lastSeen>EXPIRE_AFTER);
            c.nextPrune=now+PRUNE_EVERY;
        }
    }

    public static void clearMode(){
        Context c=CONTEXT.get();
        if(c.modeDepth>0){
            Scope scope=c.scopes.get(--c.modeDepth);
            scope.mode=null;
            scope.owner=null;
            scope.bottleState=null;
        }
    }

    private static boolean enabled(RaidConfig.Client config){
        return config.item_motion_feedback&&config.client_fidelity!=RaidConfig.Fidelity.OFF;
    }

    private static boolean isHand(ModelTransformationMode mode){
        return mode!=null&&(mode.isFirstPerson()||mode==ModelTransformationMode.THIRD_PERSON_RIGHT_HAND
                ||mode==ModelTransformationMode.THIRD_PERSON_LEFT_HAND);
    }

    private static float speed(double delta){
        float value=(float)(delta*20);
        return !Float.isFinite(value)||Math.abs(value)<DEAD_ZONE?0:value;
    }

    private static float viewYaw(MinecraftClient mc,LivingEntity owner){
        var camera=mc.gameRenderer==null?null:mc.gameRenderer.getCamera();
        float yaw=camera!=null&&camera.isReady()?camera.getYaw():Float.NaN;
        if(!Float.isFinite(yaw))yaw=mc.player!=null?mc.player.getYaw():owner.getYaw();
        return Float.isFinite(yaw)?yaw*DEG:0;
    }

    static boolean pushShell(MatrixStack matrices,int kind,BakedModel carrier){
        Context c=CONTEXT.get();
        if(!enabled(RaidConfig.client)){c.states.clear();return false;}
        if(c.modeDepth==0)return false;
        Scope scope=c.scopes.get(c.modeDepth-1);
        if(!isHand(scope.mode))return false;
        boolean first=scope.mode.isFirstPerson();
        MinecraftClient mc=MinecraftClient.getInstance();
        if(mc==null||mc.world==null)return false;
        if(c.world.get()!=mc.world){c.states.clear();c.world=new WeakReference<>(mc.world);}
        LivingEntity owner=scope.owner==null&&first?mc.player:scope.owner;
        if(owner==null||owner.isRemoved()||owner.getWorld()!=mc.world)return false;
        Matrix4f pose=matrices.peek().getPositionMatrix();
        float determinant=pose.determinant3x3();
        if(!pose.isFinite()||!Float.isFinite(determinant)||Math.abs(determinant)<MIN_DETERMINANT)return false;

        long now=System.nanoTime();
        Key key=new Key(owner.getUuid(),scope.leftHanded,kind);
        State state=c.states.computeIfAbsent(key,k->new State());
        state.lastSeen=now;
        float yaw=viewYaw(mc,owner);
        long gap=now-state.lastUpdate;
        boolean reset=!state.initialized||state.carrier!=carrier||gap<0||gap>RESET_AFTER;
        if(reset||gap>=REUSE_FOR){
            if(reset)state.reset();
            state.carrier=carrier;
            state.initialized=true;
            state.lastUpdate=now;
            float elapsed=reset?0:gap*1e-9f;
            float vx=speed(owner.getX()-owner.prevX),vy=speed(owner.getY()-owner.prevY),vz=speed(owner.getZ()-owner.prevZ);
            float sin=(float)Math.sin(yaw),cos=(float)Math.cos(yaw);
            float camX=-vx*cos-vz*sin,camZ=vx*sin-vz*cos;
            advanceShell(state,kind,now,elapsed,camX,vy,camZ);
            if(kind==BOTTLE){
                advanceSlope(state,pose,elapsed,first?camX:vx,first?camZ:vz,vy);
                advanceVerticalLiquid(state,elapsed,vy,owner.isOnGround(),owner.fallDistance);
            }
        }
        if(kind==BOTTLE)scope.bottleState=state;
        if(state.rx==0&&state.rz==0&&state.dy==0)return false;

        // First-person matrices already use camera axes. WorldRenderer applies the
        // camera to third-person items later, through the global model-view matrix.
        state.rotation.rotationXYZ(state.rx,0,state.rz);
        if(!first){
            state.yawFrame.rotationY(-yaw-(float)Math.PI);
            state.rotation.premul(state.yawFrame).mul(state.yawFrame.conjugate());
        }
        pose.transformPosition(state.pivot.set(.5f,kind==BELL?PIVOT_BELL:PIVOT_BOTTLE,.5f));
        Vector3f p=state.pivot;
        state.adjustment.identity().translate(0,state.dy,0).translate(p).rotate(state.rotation).translate(-p.x,-p.y,-p.z);
        matrices.push();
        MatrixStack.Entry entry=matrices.peek();
        state.adjustment.mul(pose,entry.getPositionMatrix());
        // A rigid rotation pre-multiplies the normals too; translation doesn't affect them.
        Matrix3f normals=entry.getNormalMatrix();
        state.normalRotation.rotation(state.rotation).mul(normals,normals);
        return true;
    }

    private static void advanceShell(State s,int kind,long now,float elapsed,float camX,float vy,float camZ){
        float speed=(float)Math.hypot(camX,camZ);
        boolean moving=speed>=IDLE_SPEED;
        boolean idle=!moving&&vy==0;
        s.idleSeconds=idle?s.idleSeconds+elapsed:0;
        float omega=kind==BELL?BELL_OMEGA:BOTTLE_OMEGA,damping=kind==BELL?BELL_DAMPING:BOTTLE_DAMPING;
        float lever=kind==BELL?BELL_LEVER_SIGN:1; // Bell hangs below its pivot; the bottle rises above it.
        float dt=Math.min(elapsed,MAX_DT);
        int steps=Math.max(1,(int)Math.ceil(dt/MAX_STEP));
        dt/=steps;
        s.pitch.step(moving?lever*SIGN_PITCH*MAX_TILT*clamp(-camZ/V_MAX):0,omega,damping,dt,steps);
        s.roll.step(moving?lever*SIGN_ROLL*MAX_TILT*clamp(camX/V_MAX):0,omega,damping,dt,steps);
        s.height.step(-DY_MAX*clamp(vy/DY_VREF),DY_OMEGA,DY_DAMPING,dt,steps);
        float strength=moving?Math.min(1,speed/1.5f):0;
        s.wobbleX.step(now,strength,dt,steps);
        s.wobbleZ.step(now,strength,dt,steps);
        if(!moving){s.pitch.snap(ANGLE_EPS,ANGLE_SPEED_EPS);s.roll.snap(ANGLE_EPS,ANGLE_SPEED_EPS);}
        if(vy==0)s.height.snap(DY_EPS,DY_SPEED_EPS);
        float keep=fade(s.idleSeconds,SHELL_FADE_START,SHELL_FADE_END);
        if(keep==0){s.resetShell();s.idleSeconds=SHELL_FADE_END;return;}
        s.rx=(s.pitch.value+s.wobbleX.spring.value)*keep;
        s.rz=(s.roll.value+s.wobbleZ.spring.value)*keep;
        s.dy=s.height.value*keep;
    }

    private static void advanceSlope(State s,Matrix4f pose,float elapsed,float parentX,float parentZ,float vy){
        if(vy>0){s.resetSlope();return;}
        boolean moving=Math.hypot(parentX,parentZ)>=IDLE_SPEED;
        s.levelSeconds=moving?0:s.levelSeconds+elapsed;
        float targetX=0,targetZ=0;
        if(moving){
            // In JOML m<column><row>; each normalized column is a model basis in parent space.
            targetX=-SIGN_LIQ_X*project(parentX,parentZ,pose.m00(),pose.m01(),pose.m02())/V_MAX_LIQ;
            targetZ=-SIGN_LIQ_Z*project(parentX,parentZ,pose.m20(),pose.m21(),pose.m22())/V_MAX_LIQ;
            float magnitude=(float)Math.max(1,Math.hypot(targetX,targetZ));
            targetX=targetX/magnitude*MAX_RISE/LIQ_X;
            targetZ=targetZ/magnitude*MAX_RISE/LIQ_Z;
        }
        float dt=Math.min(elapsed,MAX_DT);
        int steps=Math.max(1,(int)Math.ceil(dt/MAX_STEP));
        s.slopeX.step(targetX,SLOPE_OMEGA,SLOPE_DAMPING,dt/steps,steps);
        s.slopeZ.step(targetZ,SLOPE_OMEGA,SLOPE_DAMPING,dt/steps,steps);
        if(!moving){s.slopeX.snap(SLOPE_EPS,SLOPE_SPEED_EPS);s.slopeZ.snap(SLOPE_EPS,SLOPE_SPEED_EPS);}
        float keep=fade(s.levelSeconds,SLOPE_FADE_START,SLOPE_FADE_END);
        if(keep==0){s.resetSlope();s.levelSeconds=SLOPE_FADE_END;return;}
        // Limit the sum of both slopes at the actual bevelled corners, including overshoot.
        float edge=MAX_RISE;
        for(float[] point:LIQUID_OUTLINE)edge=Math.max(edge,Math.abs(s.slopeX.value*point[0]+s.slopeZ.value*point[1]));
        keep*=MAX_RISE/edge;
        s.sx=s.slopeX.value*keep;
        s.sz=s.slopeZ.value*keep;
    }

    private static float project(float x,float z,float bx,float by,float bz){
        float length=(float)Math.sqrt(bx*bx+by*by+bz*bz);
        return length>0&&Float.isFinite(length)?(x*bx+z*bz)/length:0;
    }

    private static void advanceVerticalLiquid(State s,float elapsed,float vy,boolean onGround,float fallDistance){
        float dt=Math.min(elapsed,MAX_DT);
        int steps=Math.max(1,(int)Math.ceil(dt/MAX_STEP));
        dt/=steps;
        boolean falling=!onGround&&vy<=0&&(vy<FALL_VY||fallDistance>FALL_DISTANCE);
        if(vy>0){
            s.lift.reset();s.bounce.reset();s.w=s.b=0;
            s.lastVy=0;s.fellFar=false;
        }else{
            // Ground transition, not ground contact itself, delivers one downward impulse.
            boolean landed=onGround&&!s.lastOnGround&&(s.lastVy<-LAND_SPEED||s.fellFar);
            if(landed){
                float strength=Math.clamp(-s.lastVy/LAND_SPEED_REF,.25f,1f);
                s.bounce.velocity=Math.max(-IMPULSE,s.bounce.velocity-IMPULSE*strength);
                s.bounceSeconds=0;
            }else s.bounceSeconds=Math.min(BOUNCE_FADE_END,s.bounceSeconds+elapsed);
            s.lift.step(falling?1:0,LIFT_OMEGA,LIFT_DAMPING,dt,steps);
            s.lift.value=Math.clamp(s.lift.value,0f,1f);
            if(s.lift.value==0&&s.lift.velocity<0||s.lift.value==1&&s.lift.velocity>0)s.lift.velocity=0;
            if(!falling)s.lift.snap(LIFT_EPS,LIFT_SPEED_EPS);
            s.w=s.lift.value;
            s.bounce.step(0,BOUNCE_OMEGA,BOUNCE_DAMPING,dt,steps);
            s.bounce.snap(BOUNCE_EPS,BOUNCE_SPEED_EPS);
            float keep=fade(s.bounceSeconds,BOUNCE_FADE_START,BOUNCE_FADE_END);
            if(keep==0)s.bounce.reset();
            s.b=Math.clamp(s.bounce.value,-MAX_BOUNCE,MAX_BOUNCE)*keep;
            // Zero deltas between remote entity updates must not erase the last descent sample.
            if(onGround){s.fellFar=false;s.lastVy=0;}
            else{
                if(vy<0)s.lastVy=vy;
                s.fellFar|=fallDistance>FALL_DISTANCE;
            }
        }
        s.lastOnGround=onGround;
    }

    static boolean drawLiquid(HolidayItemModels.Smooth model,MatrixStack matrices,VertexConsumer out,int light,int overlay){
        Context c=CONTEXT.get();
        RaidConfig.Client config=RaidConfig.client;
        if(!enabled(config)){c.states.clear();return false;}
        if(c.modeDepth==0||model.liquidSprite()==null)return false;
        Scope scope=c.scopes.get(c.modeDepth-1);
        State s=scope.bottleState;
        // Reuse the original bake when level: same highlight, gradient, UVs and geometry as before.
        if(s==null||(s.sx==0&&s.sz==0&&s.w==0&&s.b==0))return false;
        LiquidMesh mesh=config.client_fidelity==RaidConfig.Fidelity.FULL?FULL_MESH:SIMPLE_MESH;
        if(scope.liquid==null)scope.liquid=new LiquidBuffer();
        scope.liquid.draw(mesh,s,matrices.peek(),model.liquidSprite(),out,light,overlay);
        return true;
    }

    // Static radial topology and UVs. Top: centre/1⁄3/2⁄3/rim; bottom skips the 1⁄3 ring.
    // Six quads per edge (384 vertices in FULL), with a repeated centre on the inner quads.
    private static final class LiquidMesh {
        final int count;
        final float[] x,z,u,v,wallU,wallNx,wallNz;
        LiquidMesh(int segments){
            count=LIQUID_OUTLINE.length*segments;
            x=new float[1+3*count];z=x.clone();u=x.clone();v=x.clone();
            wallU=new float[count+1];wallNx=new float[count];wallNz=new float[count];
            u[0]=v[0]=.5f;
            for(int i=0;i<count;i++){
                float[] a=LIQUID_OUTLINE[i/segments],b=LIQUID_OUTLINE[(i/segments+1)%LIQUID_OUTLINE.length];
                float t=(i%segments)/(float)segments;
                float px=a[0]+(b[0]-a[0])*t,pz=a[1]+(b[1]-a[1])*t;
                for(int ring=1;ring<=3;ring++){
                    int j=index(ring,i);
                    float scale=ring/3f;
                    x[j]=px*scale;z[j]=pz*scale;
                    u[j]=.5f+x[j]/(2*LIQ_X);v[j]=.5f+z[j]/(2*LIQ_Z);
                }
            }
            for(int i=0;i<count;i++){
                int a=index(3,i),b=index(3,(i+1)%count);
                float dx=x[b]-x[a],dz=z[b]-z[a],length=(float)Math.hypot(dx,dz);
                wallNx[i]=dz/length;wallNz[i]=-dx/length;
                wallU[i+1]=wallU[i]+length;
            }
            for(int i=0;i<=count;i++)wallU[i]/=wallU[count];
        }

        int index(int ring,int edge){return ring==0?0:1+(ring-1)*count+edge;}
    }

    private static final class Surface {
        final float[] y=new float[FULL_MESH.x.length],nx=y.clone(),ny=y.clone(),nz=y.clone();
        final int[] tint=new int[y.length];

        void set(int i,float height,float dx,float dz,boolean top,int color){
            y[i]=height;tint[i]=color;
            ny[i]=(top?1:-1)/(float)Math.sqrt(1+dx*dx+dz*dz);
            nx[i]=-dx*ny[i];nz[i]=-dz*ny[i];
        }
    }

    private static final class LiquidBuffer {
        final Surface top=new Surface(),bottom=new Surface();

        void solve(LiquidMesh mesh,State s){
            int topColor=ItemMeshBuilder.fluidTopColor();
            float lift=LIFT_PIXELS*s.w;
            float bottomCurve=mesh==FULL_MESH?BOTTOM_CURVE*s.w:0;
            float topCurve=mesh==FULL_MESH?TOP_CURVE*s.w:0;
            for(int i=0;i<mesh.x.length;i++){
                float x=mesh.x[i],z=mesh.z[i];
                float rho2=x*x/(LIQ_X*LIQ_X)+z*z/(LIQ_Z*LIQ_Z);
                float dome=Math.max(0,1-rho2);
                float domeDx=rho2<1?-2*x/(LIQ_X*LIQ_X):0,domeDz=rho2<1?-2*z/(LIQ_Z*LIQ_Z):0;
                float yb=Math.max(LIQ_BOTTOM_LIMIT,LIQ_Y0+lift+bottomCurve*dome);
                float ytRaw=LIQ_H0+lift+topCurve*dome+s.sx*x+s.sz*z+s.b;
                float yt=Math.clamp(ytRaw,yb+MIN_THICKNESS,LIQ_TOP_LIMIT);
                float bx=bottomCurve*domeDx,bz=bottomCurve*domeDz;
                float tx=s.sx+topCurve*domeDx,tz=s.sz+topCurve*domeDz;
                if(ytRaw>=LIQ_TOP_LIMIT)tx=tz=0;
                else if(ytRaw<=yb+MIN_THICKNESS){tx=bx;tz=bz;}
                yb=Math.clamp(yb,LIQ_BOTTOM_LIMIT,yt-MIN_THICKNESS);
                top.set(i,yt,tx,tz,true,topColor);
                bottom.set(i,yb,bx,bz,false,ItemMeshBuilder.fluidColor(yb));
            }
        }

        void draw(LiquidMesh m,State s,MatrixStack.Entry entry,Sprite sprite,VertexConsumer out,int light,int overlay){
            solve(m,s);
            for(int i=0;i<m.count;i++){
                int next=(i+1)%m.count;
                for(int ring=1;ring<=3;ring++){
                    int a=m.index(ring-1,i),b=m.index(ring-1,next),c=m.index(ring,next),d=m.index(ring,i);
                    capVertex(m,top,a,entry,sprite,out,light,overlay);
                    capVertex(m,top,b,entry,sprite,out,light,overlay);
                    capVertex(m,top,c,entry,sprite,out,light,overlay);
                    capVertex(m,top,d,entry,sprite,out,light,overlay);
                }
                for(int ring=2;ring<=3;ring++){
                    int a=m.index(ring==2?0:2,i),b=m.index(ring,i),c=m.index(ring,next),d=m.index(ring==2?0:2,next);
                    capVertex(m,bottom,a,entry,sprite,out,light,overlay);
                    capVertex(m,bottom,b,entry,sprite,out,light,overlay);
                    capVertex(m,bottom,c,entry,sprite,out,light,overlay);
                    capVertex(m,bottom,d,entry,sprite,out,light,overlay);
                }
                int a=m.index(3,i),b=m.index(3,next);
                float wallX=m.wallNx[i],wallZ=m.wallNz[i];
                wallVertex(m,a,i,bottom.y[a],bottom.tint[a],wallX,wallZ,entry,sprite,out,light,overlay);
                wallVertex(m,a,i,top.y[a],top.tint[a],wallX,wallZ,entry,sprite,out,light,overlay);
                wallVertex(m,b,i+1,top.y[b],top.tint[b],wallX,wallZ,entry,sprite,out,light,overlay);
                wallVertex(m,b,i+1,bottom.y[b],bottom.tint[b],wallX,wallZ,entry,sprite,out,light,overlay);
            }
        }
    }

    private static void capVertex(LiquidMesh m,Surface surface,int i,MatrixStack.Entry entry,Sprite sprite,
                                  VertexConsumer out,int light,int overlay){
        vertex(entry,sprite,out,light,overlay,m.x[i],surface.y[i],m.z[i],m.u[i],m.v[i],surface.tint[i],
                surface.nx[i],surface.ny[i],surface.nz[i]);
    }

    private static void wallVertex(LiquidMesh m,int i,int edge,float y,int color,float nx,float nz,
                                   MatrixStack.Entry entry,Sprite sprite,VertexConsumer out,int light,int overlay){
        float v=(y-LIQ_Y0)/(LIQ_TOP_LIMIT-LIQ_Y0);
        vertex(entry,sprite,out,light,overlay,m.x[i],y,m.z[i],m.wallU[edge],Math.clamp(v,0f,1f),color,nx,0,nz);
    }

    private static void vertex(MatrixStack.Entry entry,Sprite sprite,VertexConsumer out,int light,int overlay,
                               float x,float y,float z,float u,float v,int color,float nx,float ny,float nz){
        out.vertex(entry,(x+8)/16,y/16,(z+8)/16)
                .color(color>>>16&255,color>>>8&255,color&255,color>>>24)
                .texture(sprite.getFrameU(UV_INSET+UV_SCALE*u),sprite.getFrameV(UV_INSET+UV_SCALE*v))
                .overlay(overlay).light(light).normal(entry,nx,ny,nz);
    }

    private static float clamp(float value){return Math.clamp(value,-1f,1f);}

    private static float fade(float value,float start,float end){
        float t=Math.clamp((value-start)/(end-start),0f,1f);
        return 1-t*t*(3-2*t);
    }
}
