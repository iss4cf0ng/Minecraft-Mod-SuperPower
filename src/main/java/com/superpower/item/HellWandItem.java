package com.superpower.item;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Overwrite;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class HellWandItem extends Item {
    private static final int MAX_USE_DURATION_TICKS = 72000;
    private static final int RELEASE_COOLDOWN_TICKS = 10;
    private static final int ATTACK_INTERVAL_TICKS = 2;

    private static final double MAX_LOCK_RANGE = 24.0;
    private static final double MIN_AIM_DOT = 0.94;

    private static final float BASE_DAMAGE = 1.0F;
    private static final float DAMAGE_RAMP_PER_HIT = 0.65F;
    private static final float MAX_HP_PERCENT_CAP = 0.50F;

    private static final DustParticleOptions HELLFIRE_DUST = new DustParticleOptions(0xff3b00, 1.45F);
    private static final DustParticleOptions EMBER_CORE_DUST = new DustParticleOptions(0x8a0b00, 1.1F);

    private record LockState(UUID targetId, int hitCount) {}
    private static final Map<UUID, LockState> LOCK_STATES = new ConcurrentHashMap<>();

    public HellWandItem(Properties properties) {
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
            LOCK_STATES.remove(player.getUUID());
            tickHellWand(serverLevel, player, 0);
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
            tickHellWand(serverLevel, player, elapsedTicks);
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int timeLeft) {
        if (livingEntity instanceof Player player) {
            LOCK_STATES.remove(player.getUUID());
            player.getCooldowns().addCooldown(stack, RELEASE_COOLDOWN_TICKS);
        }

        return true;
    }

    private static void tickHellWand(ServerLevel level, Player player, int elapsedTicks) {
        if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof HellWandItem)) {
            LOCK_STATES.remove(player.getUUID());
            return;
        }

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();

        BlockHitResult blockHit = level.clip(new ClipContext(
                eyePos,
                eyePos.add(look.scale(MAX_LOCK_RANGE)),
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                player
        ));
        double maxEffectiveDist = blockHit.getType() == HitResult.Type.BLOCK
                ? Math.min(MAX_LOCK_RANGE, eyePos.distanceTo(blockHit.getLocation()))
                : MAX_LOCK_RANGE;

        LivingEntity target = findBestTarget(level, player, eyePos, look, maxEffectiveDist);

        Vec3 beamEnd = target != null ? target.position().add(0.0, target.getBbHeight() * 0.5, 0.0) : eyePos.add(look.scale(maxEffectiveDist));
        spawnBeamParticles(level, eyePos.add(look.scale(0.5)), beamEnd, target != null);

        if (target == null) {
            LOCK_STATES.remove(player.getUUID());
            return;
        }

        LockState prev = LOCK_STATES.get(player.getUUID());
        int nextHits = (prev != null && prev.targetId().equals(target.getUUID())) ? prev.hitCount() + 1 : 1;
        LOCK_STATES.put(player.getUUID(), new LockState(target.getUUID(), nextHits));

        if (elapsedTicks % ATTACK_INTERVAL_TICKS != 0) {
            return;
        }

        float rampedDamage = BASE_DAMAGE + (nextHits - 1) * DAMAGE_RAMP_PER_HIT;
        float maxAllowedDamage = BASE_DAMAGE + target.getMaxHealth() * MAX_HP_PERCENT_CAP;
        float finalDamage = Math.min(rampedDamage, maxAllowedDamage);

        DamageSource source = level.damageSources().playerAttack(player);
        target.invulnerableTime = 0;
        target.hurtTime = 0;
        target.hurtServer(level, source, finalDamage);
        target.invulnerableTime = 0;

        level.playSound(
                null,
                target.blockPosition(),
                SoundEvents.BLAZE_HURT,
                SoundSource.PLAYERS,
                0.75F,
                0.85F + Math.min(0.65F, nextHits * 0.02F)
        );

        level.sendParticles(
                ParticleTypes.FLAME,
                target.getX(),
                target.getY() + target.getBbHeight() * 0.5,
                target.getZ(),
                4,
                0.2,
                0.25,
                0.2,
                0.04
        );
    }

    private static LivingEntity findBestTarget(ServerLevel level, Player player, Vec3 eyePos, Vec3 look, double maxDist) {
        AABB box = player.getBoundingBox().inflate(maxDist);
        List<LivingEntity> candidates = level.getEntitiesOfClass(
                LivingEntity.class,
                box,
                entity -> entity != player
                        && entity.isAlive()
                        && !entity.isRemoved()
                        && (entity instanceof Mob || entity instanceof Player)
        );

        LivingEntity best = null;
        double bestScore = -1.0;

        for (LivingEntity entity : candidates) {
            Vec3 targetCenter = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
            Vec3 toTarget = targetCenter.subtract(eyePos);
            double dist = toTarget.length();
            if (dist < 0.01 || dist > maxDist) {
                continue;
            }

            Vec3 dir = toTarget.scale(1.0 / dist);
            double dot = look.dot(dir);
            if (dot < MIN_AIM_DOT) {
                continue;
            }

            double score = dot - (dist / maxDist) * 0.05;
            if (score > bestScore) {
                bestScore = score;
                best = entity;
            }
        }

        return best;
    }

    private static void spawnBeamParticles(ServerLevel level, Vec3 start, Vec3 end, boolean locked) {
        double dist = start.distanceTo(end);
        int steps = Math.max(4, Math.min(48, (int) (dist * 2.0)));
        Vec3 delta = end.subtract(start);

        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 p = start.add(delta.scale(t));
            level.sendParticles(
                    HELLFIRE_DUST,
                    p.x, p.y, p.z,
                    1,
                    0.02, 0.02, 0.02,
                    0.0
            );
            if (locked && i % 3 == 0) {
                level.sendParticles(
                        EMBER_CORE_DUST,
                        p.x, p.y, p.z,
                        1,
                        0.03, 0.03, 0.03,
                        0.0
                );
            }
        }
    }
}
