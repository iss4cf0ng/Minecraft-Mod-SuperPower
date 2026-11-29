package com.superpower.item;

import com.superpower.entity.SuperArrow;
import com.superpower.entity.SuperArrowConfig;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class EdenShardItem extends Item {
    private static final int ARROW_COUNT = 20;
    private static final int COOLDOWN_TICKS = 12; // 0.6 sec
    private static final float ARROW_SPEED = 3.2f;
    private static final float SPREAD_INACCURACY = 14.0f;
    private static final float KNOCKBACK_POWER = 0.2f;

    private static final SuperArrowConfig EDEN_SHARD_ARROW_CONFIG = SuperArrowConfig.builder()
            .damage(30.0f)
            .discardOnHitBlock(true)
            .bypassDamageCooldown(true)
            .knockback(KNOCKBACK_POWER)
            .effects(() -> List.of(
                    new MobEffectInstance(MobEffects.SLOWNESS, 100, 1),
                    new MobEffectInstance(MobEffects.BLINDNESS, 100, 0)
            ))
            .build();

    public EdenShardItem(Properties properties) {
        super(properties.stacksTo(1));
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

        player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);

        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.ARROW_SHOOT,
                SoundSource.PLAYERS,
                1.0f,
                1.1f
        );

        if (!level.isClientSide()) {
            Vec3 look = player.getLookAngle();

            for (int i = 0; i < ARROW_COUNT; i++) {
                SuperArrow arrow = new SuperArrow(
                        level,
                        player,
                        new ItemStack(Items.ARROW),
                        stack,
                        EDEN_SHARD_ARROW_CONFIG
                );

                arrow.setPos(
                        player.getX() + look.x * 0.8,
                        player.getEyeY() - 0.15 + look.y * 0.8,
                        player.getZ() + look.z * 0.8
                );
                arrow.setSpawnOrigin(player.position());
                arrow.shoot(look.x, look.y, look.z, ARROW_SPEED, SPREAD_INACCURACY);
                arrow.pickup = AbstractArrow.Pickup.DISALLOWED;

                level.addFreshEntity(arrow);
            }
        }

        return InteractionResult.SUCCESS;
    }
}