package com.christmasraid.mixin;
import com.christmasraid.client.Show;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import net.minecraft.util.math.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow private boolean thirdPerson;
    @Shadow protected abstract void setPos(Vec3d p);
    @Shadow protected abstract void setRotation(float yaw,float pitch);
    @Shadow public abstract Vec3d getPos();
    @Shadow public abstract float getYaw();
    @Shadow public abstract float getPitch();
    @Inject(method="update",at=@At("TAIL"))
    private void raid$view(BlockView area,Entity entity,boolean thirdPerson,boolean inverse,float delta,CallbackInfo ci){
        var view=Show.view(delta);if(view==null)return;
        Vec3d base=getPos();
        Vec3d position=base.lerp(view.pos(),view.weight());
        setPos(position);
        setRotation(getYaw()+MathHelper.wrapDegrees(view.yaw()-getYaw())*view.weight(),MathHelper.lerp(view.weight(),getPitch(),view.pitch()));
        // Let vanilla draw the local player, but not while the blend is still inside their head.
        // Only Camera's render flag changes; the player remains the origin of actions and targeting.
        if(position.squaredDistanceTo(base)>=.36) this.thirdPerson=true;
    }
}
