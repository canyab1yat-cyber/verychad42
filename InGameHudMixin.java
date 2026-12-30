package com.example.orbital.mixin;

import com.example.orbital.Timeline;
import com.example.orbital.Weapon;
import com.example.orbital.client.ClientStrike;
import com.example.orbital.client.OrbitalClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Во время катсцены вместо HUD рисуются киношные полосы и вспышки. */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void orbital$overlay(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
        ClientStrike strike = OrbitalClient.cutscene();
        if (strike == null) return;
        ci.cancel();

        float t = strike.age + counter.getTickDelta(false);
        int w = context.getScaledWindowWidth();
        int h = context.getScaledWindowHeight();

        float flash = 0;
        int impact = strike.weapon.impact;
        boolean zeus = strike.weapon == Weapon.ZEUS;
        if (!zeus && t >= 2 && t < 14) flash = 0.7f * (1 - Math.abs(t - 6) / 8);
        if (t >= impact && t < impact + 14) flash = 1 - (t - impact) / 14;
        int alpha = MathHelper.clamp((int) (flash * 255), 0, 255);
        if (alpha > 3) context.fill(0, 0, w, h, alpha << 24 | 0xFFFFFF);

        if (zeus) {
            // Затемнения на склейках между сценами.
            float dark = 0;
            for (int cut : new int[]{Timeline.Z_ROOM, Timeline.Z_FLIGHT, Timeline.Z_ORBIT, Timeline.Z_SURFACE}) {
                dark = Math.max(dark, 1 - Math.abs(t - cut) / 6);
            }
            int a = MathHelper.clamp((int) (dark * 255), 0, 255);
            if (a > 3) context.fill(0, 0, w, h, a << 24);
        }

        float bars = Math.min(MathHelper.clamp(t / 15, 0, 1), MathHelper.clamp((strike.weapon.end - t) / 15, 0, 1));
        int bar = (int) (h * 0.11f * bars);
        context.fill(0, 0, w, bar, 0xFF000000);
        context.fill(0, h - bar, w, h, 0xFF000000);
        if (bar > 12) {
            context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer,
                    Text.translatable("hud.orbital_designator.skip"), w / 2, h - bar / 2 - 4, 0x888888);
        }
    }
}
