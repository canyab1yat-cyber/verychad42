package com.example.orbital.mixin;

import com.example.orbital.Weapon;
import com.example.orbital.client.CameraDirector;
import com.example.orbital.client.ClientStrike;
import com.example.orbital.client.OrbitalClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean thirdPerson;
    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void orbital$cutscene(BlockView area, Entity focused, boolean third, boolean inverse,
                                  float tickDelta, CallbackInfo ci) {
        ClientStrike strike = OrbitalClient.cutscene();
        // Первые полсекунды Пистолета Зевса камера в глазах: видна отдача.
        if (strike == null || strike.weapon == Weapon.ZEUS && strike.age < 10) return;

        float t = strike.age + tickDelta;
        Vec3d eye = focused.getCameraPosVec(tickDelta);
        Vec3d look = focused.getRotationVec(tickDelta);
        CameraDirector.Shot shot = CameraDirector.shot(strike, t, eye, look);

        float shake = CameraDirector.shake(strike, t);
        float a = (float) Math.sin(t * 2.7), b = (float) Math.cos(t * 3.9);
        this.setRotation(shot.yaw() + a * shake, shot.pitch() + b * shake);
        this.setPos(shot.pos().add(a * shake * 0.3, b * shake * 0.3, 0));
        this.thirdPerson = true; // чтобы тело игрока было видно со стороны
    }
}
