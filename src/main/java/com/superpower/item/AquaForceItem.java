package com.superpower.item;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

public class AquaForceItem extends Item {
    private static final int COOLDOWN_TICKS = 12;
    private static final float VORTEX_DAMAGE = 20.0F;
    private static final double PULL_RADIUS = 12.0;

    private static final List<TrackedWaterBomb> ACTIVE_BOMBS = new ArrayList<>();
    private static boolean tickHookRegistered = false;

    private static final class TrackedWaterBomb {
        private final ServerLevel level;
        private final ThrownSplashPotion potion;
        private final UUID casterId;
        private Vec3 lastPos;

        private TrackedWaterBomb(ServerLevel level, ThrownSplashPotion potion, UUID casterId) {
            this.level = level;
            this.potion = potion;
            this.casterId = casterId;
            this.lastPos = potion.position();
        }
    }

    public AquaForceItem(Properties properties) {
        super(properties.stacksTo(1));
        ensureTickHookRegistered();
    }

    private static void ensureTickHookRegistered() {
        if (tickHookRegistered) {
            return;
        }
        tickHookRegistered = true;
        ServerTickEvents.END_SERVER_TICK.register(AquaForceItem::onServerTick);
    }

    private static void onServerTick(MinecraftServer server) {
        if (ACTIVE_BOMBS.isEmpty()) {
            return;
        }

        Iterator<TrackedWaterBomb> it = ACTIVE_BOMBS.iterator();
        while (it.hasNext()) {
            TrackedWaterBomb bomb = it.next();
            ServerLevel level = bomb.level;

            if (bomb.potion.isAlive() && !bomb.potion.isRemoved()) {
                bomb.lastPos = bomb.potion.position();
                level.sendParticles(
                        ParticleTypes.SPLASH,
                        bomb.lastPos.x,
                        bomb.lastPos.y,
                        bomb.lastPos.z,
                        4,
                        0.1,
                        0.1,
                        0.1,
                        0.05
                );
                level.sendParticles(
                        ParticleTypes.NAUTILUS,
                        bomb.lastPos.x,
                        bomb.lastPos.y,
                        bomb.lastPos.z,
                        2,
                        0.1,
                        0.1,
                        0.1,
                        0.02
                );
            } else {
                detonateWaterBomb(server, bomb);
                it.remove();
            }
        }
    }

    private static void detonateWaterBomb(MinecraftServer server, TrackedWaterBomb bomb) {
        ServerLevel level = bomb.level;
        Vec3 center = bomb.lastPos;
        BlockPos soundPos = BlockPos.containing(center.x, center.y, center.z);

        level.playSound(null, soundPos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.8F, 0.85F);
        level.playSound(null, soundPos, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.2F, 1.4F);

        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.5, center.z, 3, 1.2, 0.5, 1.2, 0.0);
        level.sendParticles(ParticleTypes.SPLASH, center.x, center.y + 1.0, center.z, 80, 2.5, 1.5, 2.5, 0.3);
        level.sendParticles(ParticleTypes.NAUTILUS, center.x, center.y + 1.0, center.z, 50, 2.0, 1.5, 2.0, 0.2);

        ServerPlayer caster = server.getPlayerList().getPlayer(bomb.casterId);
        DamageSource vortexDamageSource = caster != null
                ? level.damageSources().playerAttack(caster)
                : level.damageSources().magic();

        AABB vortexBox = new AABB(
                center.x - PULL_RADIUS, center.y - 6.0, center.z - PULL_RADIUS,
                center.x + PULL_RADIUS, center.y + 6.0, center.z + PULL_RADIUS
        );

        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, vortexBox)) {
            if (!victim.isAlive() || victim.isRemoved()) {
                continue;
            }

            double dist = victim.position().distanceTo(center);
            if (dist > PULL_RADIUS) {
                continue;
            }

            if (!victim.getUUID().equals(bomb.casterId)) {
                victim.hurtServer(level, vortexDamageSource, VORTEX_DAMAGE);
            } else {
                victim.fallDistance = 0.0F;
            }

            Vec3 pullVector = center.add(0, 0.8, 0).subtract(victim.position());
            double pullStrength = Math.min(3.5, 1.25 + (dist * 0.22));
            Vec3 pullVelocity = pullVector.normalize().scale(pullStrength);

            victim.setDeltaMovement(pullVelocity.x, Math.max(0.55, pullVelocity.y + 0.45), pullVelocity.z);
            victim.hurtMarked = true;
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

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            Vec3 look = player.getLookAngle();
            double spawnX = player.getX() + look.x * 1.5;
            double spawnY = player.getEyeY() + look.y * 1.5;
            double spawnZ = player.getZ() + look.z * 1.5;

            ItemStack blueBottle = new ItemStack(Items.SPLASH_POTION);
            ThrownSplashPotion potionEntity = new ThrownSplashPotion(serverLevel, player, blueBottle);
            potionEntity.setPos(spawnX, spawnY, spawnZ);
            potionEntity.shootFromRotation(player, player.getXRot(), player.getYRot(), -5.0F, 2.4F, 0.5F);
            serverLevel.addFreshEntity(potionEntity);

            ACTIVE_BOMBS.add(new TrackedWaterBomb(serverLevel, potionEntity, player.getUUID()));

            serverLevel.playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.SPLASH_POTION_THROW,
                    SoundSource.PLAYERS,
                    1.0F,
                    0.8F
            );
        }

        return InteractionResult.SUCCESS;
    }
}