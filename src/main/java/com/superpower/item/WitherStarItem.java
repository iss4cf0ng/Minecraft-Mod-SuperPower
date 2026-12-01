package com.superpower.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class WitherStarItem extends Item {
    private static final int COOLDOWN_TICKS = 10;
    private static final double SKULL_SPEED = 2.6;

    public WitherStarItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            shootWitherSkull(serverLevel, player, false);
        }

        player.swing(hand);
        player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
        return InteractionResult.SUCCESS;
    }

    public static void shootWitherSkull(ServerLevel serverLevel, Player player, boolean dangerous) {
        Vec3 look = player.getLookAngle().normalize();
        Vec3 spawnPos = player.getEyePosition().add(look.scale(0.8));

        WitherSkull skull = new WitherSkull(serverLevel, player, look.scale(SKULL_SPEED));
        skull.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        skull.setOwner(player);
        skull.setDangerous(dangerous);
        skull.shoot(look.x, look.y, look.z, (float) SKULL_SPEED, 0.0F);
        skull.setDeltaMovement(look.scale(SKULL_SPEED));

        serverLevel.addFreshEntity(skull);

        serverLevel.playSound(
                null,
                player.blockPosition(),
                SoundEvents.WITHER_SHOOT,
                SoundSource.PLAYERS,
                1.0F,
                dangerous ? 0.85F : 1.05F
        );
    }
}