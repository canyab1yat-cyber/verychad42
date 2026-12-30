package com.example.orbital;

import com.example.orbital.server.StrikeManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class ZeusPistolItem extends Item {
    public static final int COOLDOWN = 20 * 60;

    public ZeusPistolItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient || !(user instanceof ServerPlayerEntity player)) {
            return TypedActionResult.success(stack, false);
        }
        Vec3d target = DesignatorItem.findTarget(world, player);
        if (target == null) {
            player.sendMessage(Text.translatable("message.orbital_designator.no_target")
                    .formatted(Formatting.RED), true);
            return TypedActionResult.fail(stack);
        }
        if (!StrikeManager.start(player, target, Weapon.ZEUS)) {
            player.sendMessage(Text.translatable("message.orbital_designator.busy")
                    .formatted(Formatting.YELLOW), true);
            return TypedActionResult.fail(stack);
        }
        player.getItemCooldownManager().set(this, COOLDOWN);
        return TypedActionResult.success(stack, false);
    }
}
