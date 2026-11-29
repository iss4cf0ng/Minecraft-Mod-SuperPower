package com.superpower.item;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class CurseRoarItem extends Item {
    private static final int BURST_COUNT = 5;
    private static final int BURST_INTERVAL_TICKS = 3;
    private static final int GLOBAL_COOLDOWN_TICKS = 25;
    private static final int DELAYED_EXPLOSION_FUSE_TICKS = 40;
    private static final float BEAM_DAMAGE = 2.0F;
    private static final float EXPLOSION_DAMAGE = 30.0F;
    private static final int MAX_EXPLOSIONS_PER_SHOT = 2;

    private static final List<ActiveBurst> ACTIVE_BURSTS = new ArrayList<>();
    private static final List<DelayedExplosion> PENDING_EXPLOSIONS = new ArrayList<>();
    private static boolean tickHookRegistered = false;

    private static final class ActiveBurst {
        private final UUID casterId;
        private int shotsRemaining;
        private int intervalTicks;

        private ActiveBurst(UUID casterId, int shotsRemaining, int intervalTicks) {
            this.casterId = casterId;
            this.shotsRemaining = shotsRemaining;
            this.intervalTicks = intervalTicks;
        }
    }

    private static final class DelayedExplosion {
        private final ServerLevel level;
        private final LivingEntity target;
        private final UUID casterId;
        private Vec3 lastKnownPos;
        private int fuseTicks;

        private DelayedExplosion(ServerLevel level, LivingEntity target, UUID casterId) {
            this.level = level;
            this.target = target;
            this.casterId = casterId;
            this.lastKnownPos = target.position();
            this.fuseTicks = DELAYED_EXPLOSION_FUSE_TICKS;
        }
    }

    public CurseRoarItem(Properties properties) {
        super(properties.stacksTo(1));
        ensureTickHookRegistered();
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    private static void ensureTickHookRegistered() {
        if (tickHookRegistered) {
            return;
        }
        tickHookRegistered = true;
        ServerTickEvents.END_SERVER_TICK.register(CurseRoarItem::onServerTick);
    }

    private static void onServerTick(MinecraftServer server) {
        tickBursts(server);
        tickDelayedExplosions(server);
    }

    private static void tickBursts(MinecraftServer server) {
        if (ACTIVE_BURSTS.isEmpty()) {
            return;
        }

        Iterator<ActiveBurst> it = ACTIVE_BURSTS.iterator();
        while (it.hasNext()) {
            ActiveBurst burst = it.next();
            if (burst.intervalTicks > 0) {
                burst.intervalTicks--;
                continue;
            }

            ServerPlayer caster = server.getPlayerList().getPlayer(burst.casterId);
            if (caster == null || !caster.isAlive() || caster.isRemoved()) {
                it.remove();
                continue;
            }

            fireSingleRoarShot(caster);
            burst.shotsRemaining--;
            burst.intervalTicks = BURST_INTERVAL_TICKS;

            if (burst.shotsRemaining <= 0) {
                it.remove();
            }
        }
    }

    private static void fireSingleRoarShot(ServerPlayer caster) {
        ServerLevel level = caster.level();
        Vec3 eyePos = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();

        level.playSound(null, caster.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.8F, 1.4F);

        Set<LivingEntity> hitEntities = new LinkedHashSet<>();
        int explosionsAddedThisShot = 0;
        DamageSource beamDamageSource = level.damageSources().playerAttack(caster);

        for (int step = 2; step < 122; step++) {
            double dist = step * 0.5;
            Vec3 point = eyePos.add(look.scale(dist));
            double coneRadius = 0.8 + (dist * 0.30);

            if (step % 6 == 0) {
                level.sendParticles(ParticleTypes.SONIC_BOOM, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
            level.sendParticles(
                    PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0F),
                    point.x,
                    point.y,
                    point.z,
                    Math.max(2, (int) (coneRadius * 2)),
                    coneRadius * 0.5,
                    coneRadius * 0.3,
                    coneRadius * 0.5,
                    0.01
            );

            AABB coneBox = new AABB(
                    point.x - coneRadius, point.y - coneRadius * 0.7, point.z - coneRadius,
                    point.x + coneRadius, point.y + coneRadius * 0.7, point.z + coneRadius
            );

            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, coneBox)) {
                if (target == caster || !target.isAlive() || target.isRemoved()) {
                    continue;
                }
                if (hitEntities.contains(target)) {
                    continue;
                }

                hitEntities.add(target);

                target.hurtServer(level, beamDamageSource, BEAM_DAMAGE);
                target.knockback(0.4, -look.x, -look.z);
                target.hurtMarked = true;

                if (explosionsAddedThisShot < MAX_EXPLOSIONS_PER_SHOT) {
                    PENDING_EXPLOSIONS.add(new DelayedExplosion(level, target, caster.getUUID()));
                    explosionsAddedThisShot++;
                }
            }
        }
    }

    private static void tickDelayedExplosions(MinecraftServer server) {
        if (PENDING_EXPLOSIONS.isEmpty()) {
            return;
        }

        Iterator<DelayedExplosion> it = PENDING_EXPLOSIONS.iterator();
        while (it.hasNext()) {
            DelayedExplosion exp = it.next();
            exp.fuseTicks--;

            if (exp.target != null && exp.target.isAlive() && !exp.target.isRemoved()) {
                exp.lastKnownPos = exp.target.position();
            }

            if (exp.fuseTicks % 4 == 0) {
                exp.level.sendParticles(
                        PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0F),
                        exp.lastKnownPos.x,
                        exp.lastKnownPos.y + 1.0,
                        exp.lastKnownPos.z,
                        6,
                        0.3,
                        0.4,
                        0.3,
                        0.02
                );
            }

            if (exp.fuseTicks <= 0) {
                detonateDelayedExplosion(server, exp);
                it.remove();
            }
        }
    }

    private static void detonateDelayedExplosion(MinecraftServer server, DelayedExplosion exp) {
        ServerLevel level = exp.level;
        Vec3 pos = exp.lastKnownPos;
        BlockPos soundPos = BlockPos.containing(pos.x, pos.y, pos.z);

        level.playSound(null, soundPos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.5F, 1.0F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 0.5, pos.z, 1, 0.0, 0.0, 0.0, 0.0);

        ServerPlayer caster = server.getPlayerList().getPlayer(exp.casterId);
        DamageSource explosionDamageSource = caster != null
                ? level.damageSources().playerAttack(caster)
                : level.damageSources().generic();

        AABB blastBox = new AABB(
                pos.x - 4.0, pos.y - 3.0, pos.z - 4.0,
                pos.x + 4.0, pos.y + 3.0, pos.z + 4.0
        );

        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, blastBox)) {
            if (!victim.isAlive() || victim.isRemoved()) {
                continue;
            }
            if (victim.getUUID().equals(exp.casterId)) {
                continue;
            }

            victim.hurtServer(level, explosionDamageSource, EXPLOSION_DAMAGE);

            if (victim == exp.target) {
                victim.push(0.0, 0.65, 0.0);
            } else {
                Vec3 pushDir = victim.position().subtract(pos).normalize();
                victim.push(pushDir.x * 0.8, 0.45, pushDir.z * 0.8);
            }
            victim.hurtMarked = true;
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }

        player.getCooldowns().addCooldown(stack, GLOBAL_COOLDOWN_TICKS);
        player.swing(hand);

        if (!level.isClientSide() && level instanceof ServerLevel) {
            ACTIVE_BURSTS.add(new ActiveBurst(player.getUUID(), BURST_COUNT, 0));
        }

        return InteractionResult.SUCCESS;
    }
}