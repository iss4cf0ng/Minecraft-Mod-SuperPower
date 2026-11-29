package com.superpower.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

public class LaserBeamItem extends Item {
    private static final int MAX_USE_DURATION_TICKS = 72000;
    private static final int REFIRE_COOLDOWN_TICKS = 8;
    private static final int DAMAGE_TICK_INTERVAL = 3;
    private static final int SOUND_TICK_INTERVAL = 5;

    private static final double MAX_RANGE = 56.0;
    private static final double STEP_SIZE = 0.30;
    private static final double BEAM_RADIUS = 1.15;
    private static final double BREAK_RADIUS = 1.10;
    private static final float TICK_DAMAGE = 18.0F;
    private static final double KNOCKBACK_STRENGTH = 0.45;

    private static final DustParticleOptions OUTER_BEAM_DUST = new DustParticleOptions(0xFF1E42, 2.2F);
    private static final DustParticleOptions CORE_BEAM_DUST = new DustParticleOptions(0xFF9EB3, 1.5F);

    private static final Map<UUID, Map<LivingEntity, Integer>> TARGET_HIT_COOLDOWNS = new WeakHashMap<>();

    public LaserBeamItem(Properties properties) {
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
            fireHeavyLaserTick(serverLevel, player, 0);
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
            fireHeavyLaserTick(serverLevel, player, elapsedTicks);
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int timeLeft) {
        if (livingEntity instanceof Player player) {
            player.getCooldowns().addCooldown(stack, REFIRE_COOLDOWN_TICKS);
            if (!level.isClientSide()) {
                TARGET_HIT_COOLDOWNS.remove(player.getUUID());
            }
        }

        return true;
    }

    private static void fireHeavyLaserTick(ServerLevel serverLevel, Player player, int elapsedTicks) {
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

        Vec3 start = player.getEyePosition();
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
                    SoundEvents.GUARDIAN_ATTACK,
                    SoundSource.PLAYERS,
                    1.1F,
                    1.05F
            );
            serverLevel.playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.GENERIC_EXPLODE.value(),
                    SoundSource.PLAYERS,
                    0.55F,
                    1.5F
            );
        }

        Set<LivingEntity> hitEntities = new LinkedHashSet<>();
        Set<BlockPos> blocksToBreak = new HashSet<>();

        for (double dist = 1.0; dist <= totalDistance; dist += STEP_SIZE) {
            Vec3 point = start.add(look.scale(dist));

            serverLevel.sendParticles(
                    OUTER_BEAM_DUST,
                    point.x,
                    point.y,
                    point.z,
                    6,
                    BEAM_RADIUS * 0.45,
                    BEAM_RADIUS * 0.45,
                    BEAM_RADIUS * 0.45,
                    0.0
            );
            serverLevel.sendParticles(
                    CORE_BEAM_DUST,
                    point.x,
                    point.y,
                    point.z,
                    3,
                    BEAM_RADIUS * 0.15,
                    BEAM_RADIUS * 0.15,
                    BEAM_RADIUS * 0.15,
                    0.0
            );

            if (dist % 0.9 < STEP_SIZE) {
                serverLevel.sendParticles(
                        ParticleTypes.END_ROD,
                        point.x,
                        point.y,
                        point.z,
                        2,
                        BEAM_RADIUS * 0.3,
                        BEAM_RADIUS * 0.3,
                        BEAM_RADIUS * 0.3,
                        0.01
                );
            }

            AABB hitBox = new AABB(
                    point.x - BEAM_RADIUS, point.y - BEAM_RADIUS, point.z - BEAM_RADIUS,
                    point.x + BEAM_RADIUS, point.y + BEAM_RADIUS, point.z + BEAM_RADIUS
            );
            for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, hitBox)) {
                if (target == player || !target.isAlive() || target.isRemoved()) {
                    continue;
                }
                hitEntities.add(target);
            }

            collectBreakableBlocks(serverLevel, point, BREAK_RADIUS, blocksToBreak);
        }

        if (blockHit.getType() == HitResult.Type.BLOCK) {
            collectBreakableBlocks(serverLevel, end, BREAK_RADIUS, blocksToBreak);
            serverLevel.sendParticles(
                    ParticleTypes.EXPLOSION,
                    end.x,
                    end.y,
                    end.z,
                    2,
                    0.4,
                    0.4,
                    0.4,
                    0.0
            );
            serverLevel.sendParticles(
                    ParticleTypes.ELECTRIC_SPARK,
                    end.x,
                    end.y,
                    end.z,
                    18,
                    0.5,
                    0.5,
                    0.5,
                    0.12
            );
        }

        for (BlockPos pos : blocksToBreak) {
            BlockState state = serverLevel.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            float destroySpeed = state.getDestroySpeed(serverLevel, pos);
            if (destroySpeed < 0.0F) {
                continue;
            }
            serverLevel.destroyBlock(pos, true, player);
        }

        DamageSource damageSource = serverLevel.damageSources().playerAttack(player);
        for (LivingEntity target : hitEntities) {
            if (!target.isAlive() || target.isRemoved()) {
                continue;
            }

            serverLevel.sendParticles(
                    ParticleTypes.ELECTRIC_SPARK,
                    target.getX(),
                    target.getEyeY(),
                    target.getZ(),
                    8,
                    0.4,
                    0.4,
                    0.4,
                    0.08
            );

            Integer currentCd = cooldowns.get(target);
            if (currentCd != null && currentCd > 0) {
                continue;
            }

            target.invulnerableTime = 0;
            target.hurtTime = 0;
            target.hurtServer(serverLevel, damageSource, TICK_DAMAGE);
            target.invulnerableTime = 0;

            target.knockback(KNOCKBACK_STRENGTH, -look.x, -look.z);
            target.hurtMarked = true;

            cooldowns.put(target, DAMAGE_TICK_INTERVAL);
        }
    }

    private static void collectBreakableBlocks(ServerLevel level, Vec3 center, double radius, Set<BlockPos> outBlocks) {
        int minX = (int) Math.floor(center.x - radius);
        int maxX = (int) Math.floor(center.x + radius);
        int minY = (int) Math.floor(center.y - radius);
        int maxY = (int) Math.floor(center.y + radius);
        int minZ = (int) Math.floor(center.z - radius);
        int maxZ = (int) Math.floor(center.z + radius);

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cursor.set(x, y, z);
                    if (level.isInWorldBounds(cursor) && !level.getBlockState(cursor).isAir()) {
                        outBlocks.add(cursor.immutable());
                    }
                }
            }
        }
    }
}