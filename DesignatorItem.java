package com.example.orbital;

import com.example.orbital.server.StrikeManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

public class DesignatorItem extends Item {
    public static final double RANGE = 150.0;
    private static final int COOLDOWN = 20 * 45;

    public DesignatorItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient || !(user instanceof ServerPlayerEntity player)) {
            return TypedActionResult.success(stack, true);
        }

        Vec3d target = findTarget(world, player);
        if (target == null) {
            player.sendMessage(Text.translatable("message.orbital_designator.no_target")
                    .formatted(Formatting.RED), true);
            return TypedActionResult.fail(stack);
        }
        if (!StrikeManager.start(player, target, Weapon.ORBITAL)) {
            player.sendMessage(Text.translatable("message.orbital_designator.busy")
                    .formatted(Formatting.YELLOW), true);
            return TypedActionResult.fail(stack);
        }
        player.getItemCooldownManager().set(this, COOLDOWN);
        return TypedActionResult.success(stack, false);
    }

    /** Блок или существо под прицелом, null — промах. */
    static Vec3d findTarget(World world, ServerPlayerEntity player) {
        Vec3d eye = player.getEyePos();
        Vec3d end = eye.add(player.getRotationVec(1.0f).multiply(RANGE));

        HitResult block = world.raycast(new RaycastContext(eye, end,
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.ANY, player));
        Vec3d target = null;
        Vec3d limit = end;
        if (block.getType() != HitResult.Type.MISS) {
            target = block.getPos();
            limit = block.getPos();
        }

        Box box = player.getBoundingBox().stretch(limit.subtract(eye)).expand(1.0);
        EntityHitResult entity = ProjectileUtil.raycast(player, eye, limit, box,
                e -> !e.isSpectator() && e.canHit(), eye.squaredDistanceTo(limit));
        if (entity != null) {
            target = entity.getEntity().getPos();
        }

        return target;
    }
}
