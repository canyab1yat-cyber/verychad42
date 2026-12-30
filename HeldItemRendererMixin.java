package com.example.orbital.mixin;

import com.example.orbital.OrbitalMod;
import com.example.orbital.ZeusPistolItem;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Анимации пистолета в руке: покачивание, отдача, перегрев и перезарядка. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void orbital$begin(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                               float swing, ItemStack item, float equip, MatrixStack matrices,
                               VertexConsumerProvider consumers, int light, CallbackInfo ci) {
        matrices.push();
        if (!item.isOf(OrbitalMod.ZEUS_PISTOL)) return;

        float time = player.age + tickDelta;
        float cooldown = player.getItemCooldownManager()
                .getCooldownProgress(OrbitalMod.ZEUS_PISTOL, tickDelta);
        matrices.translate(0, MathHelper.sin(time * 0.09f) * 0.012f, 0);
        if (cooldown <= 0) return;

        float passed = (1 - cooldown) * ZeusPistolItem.COOLDOWN;
        if (passed < 10) { // отдача
            float kick = MathHelper.sin(passed / 10 * MathHelper.PI);
            matrices.translate(0, kick * 0.12f, kick * 0.25f);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(kick * 25));
        } else if (cooldown > 0.12f) { // перегрев: опущен и дрожит
            float heat = (cooldown - 0.12f) / 0.88f;
            matrices.translate(MathHelper.sin(time * 2.9f) * 0.012f * heat, -0.14f * heat, 0);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(14 * heat));
        } else { // перезарядка: прокрутка
            float p = 1 - cooldown / 0.12f;
            float turn = p * p * (3 - 2 * p);
            matrices.translate(0.45f, -0.3f, -0.7f);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-360 * turn));
            matrices.translate(-0.45f, 0.3f, 0.7f);
        }
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void orbital$end(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                             float swing, ItemStack item, float equip, MatrixStack matrices,
                             VertexConsumerProvider consumers, int light, CallbackInfo ci) {
        matrices.pop();
    }
}
