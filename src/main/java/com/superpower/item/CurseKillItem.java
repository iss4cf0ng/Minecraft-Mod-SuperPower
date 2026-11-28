package com.superpower.item;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.Set;

public class CurseKillItem extends Item {
    private static final int COOLDOWN_TICKS = 10;
    private static final float CURSE_DAMAGE = 20.0F;
    private static final double KNOCKBACK_STRENGTH = 1.5;

    public CurseKillItem(Properties properties) {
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
                    SoundEvents.WITHER_SPAWN,
                    SoundSource.PLAYERS,
                    1.0F,
                    1.0F
            );

            Set<LivingEntity> hitEntities = new LinkedHashSet<>();

            for (int step = 2; step < 122; step++) {
                double dist = step * 0.5;
                Vec3 point = eyePos.add(look.scale(dist));

                double coneRadius = 0.8 + (dist * 0.30);

                int particleCount = Math.max(3, (int) (coneRadius * 3));
                serverLevel.sendParticles(
                        ParticleTypes.WITCH,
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

            ColorParticleOption poisonParticle =
                    ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF4E9331);
            ColorParticleOption regenParticle =
                    ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFFCD5CAB);
            DamageSource damageSource = serverLevel.damageSources().playerAttack(player);

            for (LivingEntity target : hitEntities) {
                if (!target.isAlive() || target.isRemoved()) {
                    continue;
                }

                target.hurtServer(serverLevel, damageSource, CURSE_DAMAGE);

                target.knockback(KNOCKBACK_STRENGTH, -look.x, -look.z);
                target.hurtMarked = true;

                serverLevel.sendParticles(
                        poisonParticle,
                        target.getX(),
                        target.getEyeY(),
                        target.getZ(),
                        25,
                        0.5,
                        0.5,
                        0.5,
                        0.1
                );
                serverLevel.sendParticles(
                        regenParticle,
                        target.getX(),
                        target.getEyeY(),
                        target.getZ(),
                        25,
                        0.5,
                        0.5,
                        0.5,
                        0.1
                );
                serverLevel.playSound(
                        null,
                        target.blockPosition(),
                        SoundEvents.SPLASH_POTION_BREAK,
                        SoundSource.PLAYERS,
                        1.0F,
                        1.0F
                );
            }
        }

        return InteractionResult.SUCCESS;
    }
}