package com.superpower.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class BlazeWandItem extends Item {
    public BlazeWandItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public void castFireball(Player player, ItemStack stack) {
        /*
        if (player.getCooldowns().isOnCooldown(stack)) {
            return;
        }

        player.getCooldowns().addCooldown(stack, 20);
         */

        double speedMultiplier = 2.5;
        Vec3 look = player.getLookAngle();
        Vec3 velocity = look.scale(speedMultiplier);

        player.playSound(SoundEvents.BLAZE_SHOOT, 1.0f, 1.0f);

        LargeFireball fireball = new LargeFireball(player.level(), player, velocity, 2);
        fireball.setPos(
                player.getX() + look.x * 1.5,
                player.getEyeY() - 0.1 + look.y * 1.5,
                player.getZ() + look.z * 1.5
        );
        fireball.setDeltaMovement(velocity);

        player.level().addFreshEntity(fireball);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        HitResult hit = player.pick(64, 0.0f, false);
        if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult blockHit) {
            var pos = blockHit.getBlockPos();
            PrimedTnt tnt = new PrimedTnt(
                    level,
                    pos.getX() + 0.5,
                    pos.getY() + 1.0,
                    pos.getZ() + 0.5,
                    (LivingEntity) player
            );

            level.addFreshEntity(tnt);

            return InteractionResult.CONSUME;
        }

        return InteractionResult.PASS;
    }
}
