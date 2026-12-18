package com.christmasraid.game;

import net.minecraft.entity.*;
import net.minecraft.entity.data.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class GiftBomb extends Entity {
    private static final TrackedData<Integer> FUSE = DataTracker.registerData(GiftBomb.class,TrackedDataHandlerRegistry.INTEGER);
    private static final double GLIDE_GRAVITY=.030, GLIDE_DRAG=.98, MAX_GLIDE_SPEED=3;
    private static final int GLIDE_TICKS_MIN=12, GLIDE_TICKS_MAX=120;
    Strikes.Strike strike;
    private double trackedX, trackedY, trackedZ;
    private int interpolationTicks;
    private Vec3d glideTarget;
    private double glideStartX,glideStartZ;
    private int glideTicks,glideAge;

    void beginGlide(Vec3d target) {
        glideTarget=target;
        glideStartX=getX(); glideStartZ=getZ(); glideAge=0;
        glideTicks=estimateGlideTicks(Math.max(0,getY()-target.y));
        double dx=target.x-glideStartX,dz=target.z-glideStartZ,d=Math.hypot(dx,dz);
        double speed=d>1e-4 ? Math.min(MAX_GLIDE_SPEED,d/glideTicks)/d : 0;
        setVelocity(dx*speed,0,dz*speed);
    }
    private static int estimateGlideTicks(double height) {
        double vy=0,dropped=0;
        for(int n=1;n<=GLIDE_TICKS_MAX;n++) {
            vy-=GLIDE_GRAVITY;
            dropped-=vy;
            vy*=GLIDE_DRAG;
            if(dropped>=height) return Math.max(GLIDE_TICKS_MIN,n);
        }
        return GLIDE_TICKS_MAX;
    }
    private void moveFalling() {
        Vec3d previous=getVelocity();
        if(glideTarget==null) {
            setVelocity(previous.add(0,-.055,0));
        } else {
            double u=Math.min(1,++glideAge/(double)glideTicks);
            double vx=MathHelper.lerp(u,glideStartX,glideTarget.x)-getX();
            double vz=MathHelper.lerp(u,glideStartZ,glideTarget.z)-getZ();
            double scale=MAX_GLIDE_SPEED/Math.max(MAX_GLIDE_SPEED,Math.hypot(vx,vz));
            setVelocity(vx*scale,previous.y-GLIDE_GRAVITY,vz*scale);
        }
        move(MovementType.SELF,getVelocity());
        setVelocity(getVelocity().multiply(GLIDE_DRAG));
    }
    @Override public void updateTrackedPositionAndAngles(double x,double y,double z,float yaw,float pitch,int ticks) {
        trackedX=x; trackedY=y; trackedZ=z; interpolationTicks=Math.max(1,ticks); setYaw(yaw); setPitch(pitch);
    }
    public GiftBomb(EntityType<? extends GiftBomb> type,World world) { super(type,world); }
    public int fuse() { return dataTracker.get(FUSE); }
    @Override protected void initDataTracker(DataTracker.Builder builder) { builder.add(FUSE,-1); }
    @Override public void tick() {
        super.tick();
        if (!(getWorld() instanceof ServerWorld world)) {
            if(interpolationTicks>0) {
                setPosition(getX()+(trackedX-getX())/interpolationTicks,getY()+(trackedY-getY())/interpolationTicks,getZ()+(trackedZ-getZ())/interpolationTicks);
                interpolationTicks--;
            }
            return;
        }
        if (strike==null || getY()<world.getBottomY()-32 || age>4000) { discard(); return; }
        if(fuse()<0) {
            moveFalling();
            if(isOnGround() || (glideTarget!=null && horizontalCollision) || (getY()<=world.getTopY() && !world.getBlockState(getBlockPos()).getCollisionShape(world,getBlockPos()).isEmpty())) {
                dataTracker.set(FUSE,strike.rules.gift_fuse_ticks);
                setVelocity(Vec3d.ZERO);
                world.spawnParticles(net.minecraft.particle.ParticleTypes.POOF,getX(),getY(),getZ(),4,.12,.05,.12,.02);
            }
        } else if (fuse()>0) dataTracker.set(FUSE,fuse()-1);
        if(fuse()==0) { Blast.explode(world,this,strike); discard(); }
    }
    @Override public boolean damage(net.minecraft.entity.damage.DamageSource source,float amount) { return false; }
    @Override protected void readCustomDataFromNbt(NbtCompound nbt) {}
    @Override protected void writeCustomDataToNbt(NbtCompound nbt) {}
}
