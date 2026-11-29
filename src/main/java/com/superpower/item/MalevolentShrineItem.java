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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class MalevolentShrineItem extends Item {
    private static final int MAX_USE_DURATION_TICKS = 72000;
    private static final int RELEASE_COOLDOWN_TICKS = 15;
    private static final int SLASH_INTERVAL_TICKS = 3;
    private static final int SLASHES_PER_WAVE = 40;

    private static final double DOMAIN_RADIUS = 50.0;
    private static final double DOMAIN_HEIGHT_UP = 50.0;
    private static final double DOMAIN_HEIGHT_DOWN = 10.0;

    private static final float BASE_SLASH_DAMAGE = 4.0F;
    private static final float MAX_HP_PERCENT_DAMAGE = 0.03F;
    private static final int SLOWNESS_DURATION_TICKS = 30;
    private static final int SLOWNESS_AMPLIFIER = 1;

    private static final int MAX_BLOCKS_FLATTENED_PER_TICK = 360;

    private static final DustParticleOptions CRIMSON_SLASH_DUST = new DustParticleOptions(0xC81D25, 1.6F);
    private static final DustParticleOptions DARK_EDGE_DUST = new DustParticleOptions(0x2B090C, 1.4F);

    private static final Map<UUID, Integer> ACTIVE_DOMAIN_TICKS = new ConcurrentHashMap<>();

    public MalevolentShrineItem(Properties properties) {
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
            ACTIVE_DOMAIN_TICKS.put(player.getUUID(), 0);
            runDomainTick(serverLevel, player, 0);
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
            ACTIVE_DOMAIN_TICKS.put(player.getUUID(), elapsedTicks);
            runDomainTick(serverLevel, player, elapsedTicks);
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int timeLeft) {
        if (livingEntity instanceof Player player) {
            ACTIVE_DOMAIN_TICKS.remove(player.getUUID());
            player.getCooldowns().addCooldown(stack, RELEASE_COOLDOWN_TICKS);
        }

        return true;
    }

    private static void runDomainTick(ServerLevel serverLevel, Player player, int elapsedTicks) {
        if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof MalevolentShrineItem)) {
            ACTIVE_DOMAIN_TICKS.remove(player.getUUID());
            return;
        }

        Vec3 center = player.position();

        flattenBlocksInDomain(serverLevel, player, center);

        if (elapsedTicks % SLASH_INTERVAL_TICKS != 0) {
            return;
        }

        serverLevel.playSound(
                null,
                player.blockPosition(),
                SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS,
                1.35F,
                0.75F + (serverLevel.random.nextFloat() * 0.35F)
        );

        for (int s = 0; s < SLASHES_PER_WAVE; s++) {
            spawnMultiDirectionalSlash(serverLevel, center);
        }

        AABB domainBox = new AABB(
                center.x - DOMAIN_RADIUS,
                center.y - DOMAIN_HEIGHT_DOWN,
                center.z - DOMAIN_RADIUS,
                center.x + DOMAIN_RADIUS,
                center.y + DOMAIN_HEIGHT_UP,
                center.z + DOMAIN_RADIUS
        );

        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                domainBox,
                entity -> entity != player
                        && entity.isAlive()
                        && !entity.isRemoved()
                        && (entity instanceof Mob || entity instanceof Player)
        );

        if (targets.isEmpty()) {
            return;
        }

        DamageSource damageSource = serverLevel.damageSources().playerAttack(player);
        double maxRadiusSq = DOMAIN_RADIUS * DOMAIN_RADIUS;

        for (LivingEntity target : targets) {
            double dx = target.getX() - center.x;
            double dz = target.getZ() - center.z;
            if ((dx * dx + dz * dz) > maxRadiusSq) {
                continue;
            }

            float maxHpBonus = target.getMaxHealth() * MAX_HP_PERCENT_DAMAGE;
            float totalDamage = BASE_SLASH_DAMAGE + maxHpBonus;

            target.invulnerableTime = 0;
            target.hurtTime = 0;
            target.hurtServer(serverLevel, damageSource, totalDamage);
            target.invulnerableTime = 0;

            target.addEffect(new MobEffectInstance(
                    MobEffects.SLOWNESS,
                    SLOWNESS_DURATION_TICKS,
                    SLOWNESS_AMPLIFIER,
                    false,
                    true,
                    true
            ));

            serverLevel.sendParticles(
                    ParticleTypes.SWEEP_ATTACK,
                    target.getX(),
                    target.getY() + target.getBbHeight() * 0.5,
                    target.getZ(),
                    2,
                    0.35,
                    0.35,
                    0.35,
                    0.0
            );
            serverLevel.sendParticles(
                    ParticleTypes.CRIT,
                    target.getX(),
                    target.getY() + target.getBbHeight() * 0.5,
                    target.getZ(),
                    6,
                    0.25,
                    0.25,
                    0.25,
                    0.12
            );
        }
    }

    private static void spawnMultiDirectionalSlash(ServerLevel level, Vec3 center) {
        double r = DOMAIN_RADIUS * Math.sqrt(level.random.nextDouble());
        double theta = level.random.nextDouble() * Math.PI * 2.0;
        double yOffset = 0.5 + level.random.nextDouble() * DOMAIN_HEIGHT_UP;

        Vec3 slashCenter = new Vec3(
                center.x + Math.cos(theta) * r,
                center.y + yOffset,
                center.z + Math.sin(theta) * r
        );

        Vec3 dir = new Vec3(
                level.random.nextGaussian(),
                level.random.nextGaussian() * 0.65,
                level.random.nextGaussian()
        );
        if (dir.lengthSqr() < 1.0e-5) {
            dir = new Vec3(1.0, 0.0, 0.0);
        } else {
            dir = dir.normalize();
        }

        Vec3 worldUp = Math.abs(dir.y) > 0.98 ? new Vec3(0.0, 0.0, 1.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 bladeAxis = dir.cross(worldUp).normalize();

        double arcRadius = 1.8 + level.random.nextDouble() * 1.6;
        int steps = 10;

        for (int i = -steps; i <= steps; i++) {
            double frac = (double) i / steps;
            double angle = frac * Math.toRadians(65.0);
            Vec3 offset = bladeAxis.scale(Math.sin(angle) * arcRadius).add(dir.scale(Math.cos(angle) * 0.45));
            Vec3 p = slashCenter.add(offset);

            level.sendParticles(
                    CRIMSON_SLASH_DUST,
                    p.x, p.y, p.z,
                    1,
                    0.02, 0.02, 0.02,
                    0.0
            );
            if (Math.abs(i) % 4 == 0) {
                level.sendParticles(DARK_EDGE_DUST, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
            }
        }
    }

    private static void flattenBlocksInDomain(ServerLevel level, Player player, Vec3 center) {
        int radiusCeil = (int) Math.ceil(DOMAIN_RADIUS);
        int minY = (int) Math.floor(center.y) + 1;
        int maxY = (int) Math.floor(center.y + DOMAIN_HEIGHT_UP);
        int centerX = (int) Math.floor(center.x);
        int centerZ = (int) Math.floor(center.z);

        double maxRadiusSq = DOMAIN_RADIUS * DOMAIN_RADIUS;
        int brokenCount = 0;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int y = maxY; y >= minY; y--) {
            for (int dx = -radiusCeil; dx <= radiusCeil; dx++) {
                for (int dz = -radiusCeil; dz <= radiusCeil; dz++) {
                    if ((dx * dx + dz * dz) > maxRadiusSq) {
                        continue;
                    }

                    cursor.set(centerX + dx, y, centerZ + dz);
                    if (!level.isInWorldBounds(cursor)) {
                        continue;
                    }

                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir()) {
                        continue;
                    }

                    if (state.getDestroySpeed(level, cursor) < 0.0F) {
                        continue;
                    }

                    level.destroyBlock(cursor.immutable(), false, player);
                    brokenCount++;

                    if (brokenCount >= MAX_BLOCKS_FLATTENED_PER_TICK) {
                        return;
                    }
                }
            }
        }
    }
}