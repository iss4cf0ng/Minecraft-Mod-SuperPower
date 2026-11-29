package com.superpower.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

public class FlamethrowerItem extends Item {
    private static final int MAX_USE_DURATION_TICKS = 72000;
    private static final int RELEASE_COOLDOWN_TICKS = 8;
    private static final int DAMAGE_TICK_INTERVAL = 4;
    private static final int SOUND_TICK_INTERVAL = 5;

    private static final double MAX_RANGE = 18.0;
    private static final double STEP_SIZE = 0.45;
    private static final float TICK_DAMAGE = 5.0F;
    private static final int BURN_SECONDS = 4;

    private static final Map<UUID, Map<LivingEntity, Integer>> TARGET_HIT_COOLDOWNS = new WeakHashMap<>();

    public FlamethrowerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return MAX_USE_DURATION_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }

        player.startUsingItem(hand);
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            fireFlameTick(serverLevel, player, 0);
        }

        return InteractionResult.CONSUME;
    }

    @Override
    public void onUseTick(Level level, LivingEntity livingEntity, ItemStack stack, int remainingUseDuration) {
        if (!(livingEntity instanceof Player player)) {
            return;
        }

        int elapsedTicks = MAX_USE_DURATION_TICKS - remainingUseDuration;
        if (elapsedTicks <= 0) {
            return;
        }

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            fireFlameTick(serverLevel, player, elapsedTicks);
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int timeLeft) {
        if (livingEntity instanceof Player player) {
            player.getCooldowns().addCooldown(stack, RELEASE_COOLDOWN_TICKS);
            if (!level.isClientSide()) {
                TARGET_HIT_COOLDOWNS.remove(player.getUUID());
            }
        }
        return true;
    }

    private static void fireFlameTick(ServerLevel serverLevel, Player player, int elapsedTicks) {
        UUID casterId = player.getUUID();
        Map<LivingEntity, Integer> cooldowns =
                TARGET_HIT_COOLDOWNS.computeIfAbsent(casterId, id -> new WeakHashMap<>());

        Iterator<LivingEntity> it = cooldowns.keySet().iterator();
        while (it.hasNext()) {
            LivingEntity entity = it.next();
            Integer cd = cooldowns.get(entity);
            if (entity == null || !entity.isAlive() || entity.isRemoved() || cd == null || cd <= 1) {
                it.remove();
            } else {
                cooldowns.put(entity, cd - 1);
            }
        }

        Vec3 start = player.getEyePosition().add(player.getLookAngle().scale(0.6));
        Vec3 look = player.getLookAngle().normalize();
        Vec3 maxEnd = start.add(look.scale(MAX_RANGE));

        BlockHitResult blockHit = serverLevel.clip(new ClipContext(
                start,
                maxEnd,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                player
        ));

        Vec3 end = blockHit.getType() == HitResult.Type.BLOCK
                ? blockHit.getLocation()
                : maxEnd;

        double totalDistance = start.distanceTo(end);

        if (elapsedTicks % SOUND_TICK_INTERVAL == 0) {
            serverLevel.playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.FIRECHARGE_USE,
                    SoundSource.PLAYERS,
                    0.95F,
                    0.85F + (serverLevel.random.nextFloat() * 0.25F)
            );
        }

        Set<LivingEntity> hitEntities = new LinkedHashSet<>();

        for (double dist = 0.5; dist <= totalDistance; dist += STEP_SIZE) {
            double progress = dist / MAX_RANGE;
            double spreadRadius = 0.25 + progress * 1.45;
            Vec3 centerPoint = start.add(look.scale(dist));

            serverLevel.sendParticles(
                    ParticleTypes.FLAME,
                    centerPoint.x,
                    centerPoint.y,
                    centerPoint.z,
                    4 + (int) (progress * 5),
                    spreadRadius * 0.45,
                    spreadRadius * 0.45,
                    spreadRadius * 0.45,
                    0.04
            );

            if (dist % 1.35 < STEP_SIZE) {
                serverLevel.sendParticles(
                        ParticleTypes.SMOKE,
                        centerPoint.x,
                        centerPoint.y,
                        centerPoint.z,
                        2,
                        spreadRadius * 0.35,
                        spreadRadius * 0.35,
                        spreadRadius * 0.35,
                        0.02
                );
            }

            AABB hitBox = new AABB(
                    centerPoint.x - spreadRadius,
                    centerPoint.y - spreadRadius,
                    centerPoint.z - spreadRadius,
                    centerPoint.x + spreadRadius,
                    centerPoint.y + spreadRadius,
                    centerPoint.z + spreadRadius
            );

            for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, hitBox)) {
                if (target == player || !target.isAlive() || target.isRemoved()) {
                    continue;
                }
                hitEntities.add(target);
            }
        }

        if (blockHit.getType() == HitResult.Type.BLOCK) {
            igniteHitBlock(serverLevel, blockHit);
        }

        DamageSource damageSource = serverLevel.damageSources().playerAttack(player);
        for (LivingEntity target : hitEntities) {
            if (!target.isAlive() || target.isRemoved()) {
                continue;
            }

            target.igniteForSeconds(BURN_SECONDS);

            Integer currentCd = cooldowns.get(target);
            if (currentCd != null && currentCd > 0) {
                continue;
            }

            target.invulnerableTime = 0;
            target.hurtTime = 0;
            target.hurtServer(serverLevel, damageSource, TICK_DAMAGE);
            target.invulnerableTime = 0;

            cooldowns.put(target, DAMAGE_TICK_INTERVAL);
        }
    }

    private static void igniteHitBlock(ServerLevel level, BlockHitResult blockHit) {
        BlockPos hitPos = blockHit.getBlockPos();
        Direction face = blockHit.getDirection();
        BlockPos firePos = hitPos.relative(face);

        if (!level.isInWorldBounds(firePos)) {
            return;
        }

        BlockState targetFireState = level.getBlockState(firePos);
        if (targetFireState.isAir() && Blocks.FIRE.defaultBlockState().canSurvive(level, firePos)) {
            level.setBlock(firePos, Blocks.FIRE.defaultBlockState(), 3);
            level.sendParticles(
                    ParticleTypes.FLAME,
                    firePos.getX() + 0.5,
                    firePos.getY() + 0.3,
                    firePos.getZ() + 0.5,
                    8,
                    0.25,
                    0.2,
                    0.25,
                    0.03
            );
        }
    }
}