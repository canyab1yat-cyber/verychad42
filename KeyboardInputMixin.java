package com.example.orbital.mixin;

import com.example.orbital.client.OrbitalClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void orbital$freeze(boolean slowDown, float factor, CallbackInfo ci) {
        if (OrbitalClient.cutscene() == null) return;
        movementForward = 0;
        movementSideways = 0;
        pressingForward = pressingBack = pressingLeft = pressingRight = false;
        jumping = false;
        sneaking = false;
    }
}
