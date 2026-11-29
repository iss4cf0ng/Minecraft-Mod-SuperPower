package com.superpower.item;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class SwordWaveItem extends Item {
    public enum WavePattern {
        HORIZONTAL,
        X_SLASH
    }

    private static final int COOLDOWN_TICKS = 10;
    private static final int WAVE_MAX_TICKS = 8;
    private static final double WAVE_SPEED_PER_TICK = 1.65;
    private static final double ARC_RADIUS = 2.6;
    private static final double ARC_HALF_ANGLE_RAD = Math.toRadians(55.0);

    private static final float NORMAL_DAMAGE = 16.0F;
    private static final float SHIFT_DAMAGE = 32.0F;
    private static final double KNOCKBACK_STRENGTH = 0.75;
    private static final double BLOCK_BREAK_RADIUS = 0.85;

    private static final DustParticleOptions HORIZONTAL_DUST = new DustParticleOptions(0x7CE8FF, 1.5F);
    private static final DustParticleOptions X_SLASH_DUST = new DustParticleOptions(0xFF5E8E, 1.6F);
    private static final DustParticleOptions SHIFT_DUST = new DustParticleOptions(0xFFD24C, 1.8F);

    private static final List<ActiveWave> ACTIVE_WAVES = new ArrayList<>();
    private static boolean tickHookRegistered = false;

    private static final class ActiveWave {
        private final ServerLevel level;
        private final UUID casterId;
        private final Vec3 origin;
        private final Vec3 forward;
        private final Vec3 axisA;
        private final Vec3 axisB;
        private final float damage;
        private final boolean breakBlocks;
        private final DustParticleOptions dustOption;
        private final Set<UUID> alreadyHit = new HashSet<>();
        private int ageTicks = 0;

        private ActiveWave(
                ServerLevel level,
                UUID casterId,
                Vec3 origin,
                Vec3 forward,
                double rollAngleRad,
                float damage,
                boolean breakBlocks,
                DustParticleOptions dustOption
        ) {
            this.level = level;
            this.casterId = casterId;
            this.origin = origin;
            this.forward = forward.normalize();
            this.damage = damage;
            this.breakBlocks = breakBlocks;
            this.dustOption = dustOption;

            Vec3 worldUp = Math.abs(this.forward.y) > 0.99 ? new Vec3(0.0, 0.0, 1.0) : new Vec3(0.0, 1.0, 0.0);
            Vec3 baseRight = this.forward.cross(worldUp).normalize();
            Vec3 baseUp = baseRight.cross(this.forward).normalize();

            double cos = Math.cos(rollAngleRad);
            double sin = Math.sin(rollAngleRad);
            this.axisA = baseRight.scale(cos).add(baseUp.scale(sin)).normalize();
            this.axisB = baseRight.scale(-sin).add(baseUp.scale(cos)).normalize();
        }
    }

    public SwordWaveItem(Properties properties) {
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
        ServerTickEvents.END_SERVER_TICK.register(SwordWaveItem::onServerTick);
    }

    public static void triggerWave(ServerPlayer player, WavePattern pattern) {
        ServerLevel level = player.level();
        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 startOrigin = eyePos.add(look.scale(1.0)).add(0.0, -0.25, 0.0);

        boolean isShift = player.isShiftKeyDown();
        float damage = isShift ? SHIFT_DAMAGE : NORMAL_DAMAGE;
        boolean breakBlocks = isShift;

        level.playSound(
                null,
                player.blockPosition(),
                isShift ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS,
                1.25F,
                pattern == WavePattern.X_SLASH ? 1.15F : 0.9F
        );

        if (pattern == WavePattern.HORIZONTAL) {
            DustParticleOptions dust = isShift ? SHIFT_DUST : HORIZONTAL_DUST;
            ACTIVE_WAVES.add(new ActiveWave(
                    level,
                    player.getUUID(),
                    startOrigin,
                    look,
                    0.0,
                    damage,
                    breakBlocks,
                    dust
            ));
        } else {
            DustParticleOptions dust = isShift ? SHIFT_DUST : X_SLASH_DUST;
            ACTIVE_WAVES.add(new ActiveWave(
                    level,
                    player.getUUID(),
                    startOrigin,
                    look,
                    Math.toRadians(45.0),
                    damage,
                    breakBlocks,
                    dust
            ));
            ACTIVE_WAVES.add(new ActiveWave(
                    level,
                    player.getUUID(),
                    startOrigin,
                    look,
                    Math.toRadians(-45.0),
                    damage,
                    breakBlocks,
                    dust
            ));
        }
    }

    private static void onServerTick(MinecraftServer server) {
        if (ACTIVE_WAVES.isEmpty()) {
            return;
        }

        Iterator<ActiveWave> it = ACTIVE_WAVES.iterator();
        while (it.hasNext()) {
            ActiveWave wave = it.next();
            wave.ageTicks++;

            if (wave.ageTicks > WAVE_MAX_TICKS) {
                it.remove();
                continue;
            }

            stepWave(server, wave);
        }
    }

    private static void stepWave(MinecraftServer server, ActiveWave wave) {
        ServerLevel level = wave.level;
        double dist = wave.ageTicks * WAVE_SPEED_PER_TICK;
        Vec3 center = wave.origin.add(wave.forward.scale(dist));

        ServerPlayer caster = server.getPlayerList().getPlayer(wave.casterId);
        DamageSource damageSource = caster != null
                ? level.damageSources().playerAttack(caster)
                : level.damageSources().generic();

        Set<BlockPos> blocksToBreak = wave.breakBlocks ? new HashSet<>() : null;

        int samples = 18;
        for (int i = 0; i <= samples; i++) {
            double t = (double) i / samples;
            double angle = -ARC_HALF_ANGLE_RAD + (2.0 * ARC_HALF_ANGLE_RAD * t);

            Vec3 radial = wave.axisA.scale(Math.sin(angle) * ARC_RADIUS)
                    .add(wave.axisB.scale(Math.cos(angle) * 0.35 - 0.15));
            Vec3 point = center.add(radial);

            level.sendParticles(
                    wave.dustOption,
                    point.x,
                    point.y,
                    point.z,
                    2,
                    0.04,
                    0.04,
                    0.04,
                    0.0
            );

            if (i % 3 == 0) {
                level.sendParticles(
                        wave.breakBlocks ? ParticleTypes.CRIT : ParticleTypes.SWEEP_ATTACK,
                        point.x,
                        point.y,
                        point.z,
                        1,
                        0.0,
                        0.0,
                        0.0,
                        0.0
                );
            }

            if (wave.breakBlocks) {
                collectBreakableBlocks(level, point, BLOCK_BREAK_RADIUS, blocksToBreak);
            }

            AABB hitBox = new AABB(
                    point.x - 0.65, point.y - 0.85, point.z - 0.65,
                    point.x + 0.65, point.y + 0.85, point.z + 0.65
            );

            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, hitBox)) {
                if (!target.isAlive() || target.isRemoved()) {
                    continue;
                }
                if (target.getUUID().equals(wave.casterId)) {
                    continue;
                }
                if (wave.alreadyHit.contains(target.getUUID())) {
                    continue;
                }

                wave.alreadyHit.add(target.getUUID());
                target.hurtServer(level, damageSource, wave.damage);
                target.knockback(KNOCKBACK_STRENGTH, -wave.forward.x, -wave.forward.z);
                target.hurtMarked = true;

                level.sendParticles(
                        ParticleTypes.CRIT,
                        target.getX(),
                        target.getEyeY(),
                        target.getZ(),
                        wave.breakBlocks ? 18 : 10,
                        0.3,
                        0.3,
                        0.3,
                        0.15
                );
            }
        }

        if (wave.breakBlocks && blocksToBreak != null) {
            for (BlockPos pos : blocksToBreak) {
                BlockState state = level.getBlockState(pos);
                if (state.isAir() || state.getDestroySpeed(level, pos) < 0.0F) {
                    continue;
                }
                level.destroyBlock(pos, true, caster);
            }
        }
    }

    private static void collectBreakableBlocks(
            ServerLevel level,
            Vec3 center,
            double radius,
            Set<BlockPos> outBlocks
    ) {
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

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }

        player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
        player.swing(hand);

        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            triggerWave(serverPlayer, WavePattern.X_SLASH);
        }

        return InteractionResult.SUCCESS;
    }
}