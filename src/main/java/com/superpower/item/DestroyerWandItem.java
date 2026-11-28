package com.superpower.item;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.UUID;

public class DestroyerWandItem extends Item {
    private static final int RIGHT_CLICK_COOLDOWN_TICKS = 20;
    private static final int TOTAL_VOLLEY_FIREBALLS = 12;
    private static final int BATCH_SIZE = 2;
    private static final int BATCH_INTERVAL_TICKS = 5;
    private static final double LEFT_CLICK_SPEED = 3.0;
    private static final double RIGHT_CLICK_SPEED = 1.6;
    private static final double SPREAD_AMOUNT = 0.32;

    private static final List<PendingVolley> PENDING_VOLLEYS = new LinkedList<>();
    private static boolean tickHookRegistered = false;

    public DestroyerWandItem(Properties properties) {
        super(properties.stacksTo(1));
        ensureTickHookRegistered();
    }

    private static void ensureTickHookRegistered() {
        if (tickHookRegistered) {
            return;
        }
        tickHookRegistered = true;

        ServerTickEvents.END_SERVER_TICK.register(DestroyerWandItem::onServerTick);
    }

    private static void onServerTick(MinecraftServer server) {
        if (PENDING_VOLLEYS.isEmpty()) {
            return;
        }

        Iterator<PendingVolley> iterator = PENDING_VOLLEYS.iterator();
        while (iterator.hasNext()) {
            PendingVolley volley = iterator.next();
            if (volley.delayTicks > 0) {
                volley.delayTicks--;
                continue;
            }

            ServerLevel level = server.getLevel(volley.dimension);
            Player player = (level != null) ? level.getPlayerByUUID(volley.playerId) : null;

            if (level == null || player == null || !player.isAlive()) {
                iterator.remove();
                continue;
            }

            int countThisBatch = Math.min(BATCH_SIZE, volley.remaining);
            for (int i = 0; i < countThisBatch; i++) {
                Vec3 spreadDir = computeSpreadDirection(player.getLookAngle(), level.getRandom(), SPREAD_AMOUNT);
                spawnFireball(level, player, spreadDir, RIGHT_CLICK_SPEED, 3);
            }

            level.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.BLAZE_SHOOT,
                    SoundSource.PLAYERS,
                    1.0f,
                    0.85f
            );

            volley.remaining -= countThisBatch;
            if (volley.remaining <= 0) {
                iterator.remove();
            } else {
                volley.delayTicks = BATCH_INTERVAL_TICKS;
            }
        }
    }

    public void castMegaFireball(Player player) {
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Vec3 look = player.getLookAngle();
        serverLevel.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.GHAST_SHOOT,
                SoundSource.PLAYERS,
                1.2f,
                0.7f
        );

        spawnFireball(serverLevel, player, look, LEFT_CLICK_SPEED, 20);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }

        player.getCooldowns().addCooldown(stack, RIGHT_CLICK_COOLDOWN_TICKS);

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            PENDING_VOLLEYS.add(new PendingVolley(
                    player.getUUID(),
                    serverLevel.dimension(),
                    TOTAL_VOLLEY_FIREBALLS,
                    0
            ));
        }

        return InteractionResult.SUCCESS;
    }

    private static void spawnFireball(
            ServerLevel level,
            Player player,
            Vec3 direction,
            double speed,
            int explosionPower
    ) {
        Vec3 normDir = direction.normalize();
        Vec3 velocity = normDir.scale(speed);

        LargeFireball fireball = new LargeFireball(level, player, velocity, explosionPower);
        fireball.setPos(
                player.getX() + normDir.x * 1.8,
                player.getEyeY() - 0.1 + normDir.y * 1.8,
                player.getZ() + normDir.z * 1.8
        );
        fireball.setDeltaMovement(velocity);

        level.addFreshEntity(fireball);
    }

    private static Vec3 computeSpreadDirection(Vec3 look, RandomSource random, double spread) {
        double dx = look.x + (random.nextDouble() - 0.5) * 2.0 * spread;
        double dy = look.y + (random.nextDouble() - 0.5) * 2.0 * spread;
        double dz = look.z + (random.nextDouble() - 0.5) * 2.0 * spread;
        return new Vec3(dx, dy, dz).normalize();
    }

    private static final class PendingVolley {
        private final UUID playerId;
        private final net.minecraft.resources.ResourceKey<Level> dimension;
        private int remaining;
        private int delayTicks;

        private PendingVolley(UUID playerId, net.minecraft.resources.ResourceKey<Level> dimension, int remaining, int delayTicks) {
            this.playerId = playerId;
            this.dimension = dimension;
            this.remaining = remaining;
            this.delayTicks = delayTicks;
        }
    }
}