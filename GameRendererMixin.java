package com.example.orbital.mixin;

import com.example.orbital.Weapon;
import com.example.orbital.client.ClientStrike;
import com.example.orbital.client.OrbitalClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void orbital$hideHand(Camera camera, float tickDelta, Matrix4f matrix, CallbackInfo ci) {
        ClientStrike s = OrbitalClient.cutscene();
        if (s != null && !(s.weapon == Weapon.ZEUS && s.age < 10)) ci.cancel();
    }
}
