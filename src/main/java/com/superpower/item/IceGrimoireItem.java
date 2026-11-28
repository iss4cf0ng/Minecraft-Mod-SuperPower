package com.superpower.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.Set;

public class IceGrimoireItem extends Item {
    private static final int COOLDOWN_TICKS = 10;
    private static final float FREEZE_DAMAGE = 10.0F;
    private static final double KNOCKBACK_STRENGTH = 1.2;
    private static final int EFFECT_DURATION_TICKS = 100;

    public IceGrimoireItem(Properties properties) {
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
        player.swing(hand);

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            Vec3 eyePos = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();

            serverLevel.playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.WITHER_SHOOT,
                    SoundSource.PLAYERS,
                    1.0F,
                    1.0F
            );

            Set<LivingEntity> hitEntities = new LinkedHashSet<>();

            for (int step = 2; step < 76; step++) {
                double dist = step * 0.4;
                Vec3 point = eyePos.add(look.scale(dist));

                double coneRadius = 0.8 + (dist * 0.30);

                int particleCount = Math.max(3, (int) (coneRadius * 4));
                serverLevel.sendParticles(
                        ParticleTypes.SNOWFLAKE,
                        point.x,
                        point.y,
                        point.z,
                        particleCount,
                        coneRadius * 0.55,
                        coneRadius * 0.35,
                        coneRadius * 0.55,
                        0.02
                );

                AABB coneBox = new AABB(
                        point.x - coneRadius, point.y - coneRadius * 0.7, point.z - coneRadius,
                        point.x + coneRadius, point.y + coneRadius * 0.7, point.z + coneRadius
                );

                for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, coneBox)) {
                    if (target == player || !target.isAlive() || target.isRemoved()) {
                        continue;
                    }
                    hitEntities.add(target);
                }
            }

            DamageSource damageSource = serverLevel.damageSources().playerAttack(player);

            for (LivingEntity target : hitEntities) {
                if (!target.isAlive() || target.isRemoved()) {
                    continue;
                }

                target.hurtServer(serverLevel, damageSource, FREEZE_DAMAGE);

                target.knockback(KNOCKBACK_STRENGTH, -look.x, -look.z);
                target.hurtMarked = true;

                target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, EFFECT_DURATION_TICKS, 0));
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, EFFECT_DURATION_TICKS, 4));

                serverLevel.sendParticles(
                        ParticleTypes.SNOWFLAKE,
                        target.getX(),
                        target.getEyeY(),
                        target.getZ(),
                        20,
                        0.4,
                        0.5,
                        0.4,
                        0.08
                );
                serverLevel.playSound(
                        null,
                        target.blockPosition(),
                        SoundEvents.GLASS_BREAK,
                        SoundSource.PLAYERS,
                        1.0F,
                        1.8F
                );
            }
        }

        return InteractionResult.SUCCESS;
    }
}