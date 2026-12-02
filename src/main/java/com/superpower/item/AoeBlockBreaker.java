package com.superpower.item;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class AoeBlockBreaker {
    private static final ThreadLocal<Boolean> BREAKING_AOE = ThreadLocal.withInitial(() -> false);

    private AoeBlockBreaker() {}

    public static void breakSameBlock(Level level, ItemStack stack, BlockState originState, BlockPos originPos, LivingEntity miner, boolean consumeDurabilityPerBlock) {
        // 3x3x3
        if (BREAKING_AOE.get() || level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        if (!(miner instanceof Player player)) {
            return;
        }

        if (originState.isAir()) {
            return;
        }

        boolean isCreative = player.isCreative();
        boolean dropItems = !isCreative;

        BREAKING_AOE.set(true);
        try {
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }

                        cursor.set(originPos.getX() + dx, originPos.getY() + dy, originPos.getZ() + dz);
                        if (!serverLevel.isInWorldBounds(cursor)) {
                            continue;
                        }

                        BlockState targetState = serverLevel.getBlockState(cursor);
                        if (!targetState.is(originState.getBlock())) {
                            continue;
                        }

                        float destroySpeed = targetState.getDestroySpeed(serverLevel, cursor);
                        if (destroySpeed < 0.0F) {
                            continue;
                        }

                        BlockPos immutablePos = cursor.immutable();
                        boolean destroyed = serverLevel.destroyBlock(immutablePos, dropItems, player);
                        if (destroyed && !isCreative && consumeDurabilityPerBlock && !stack.isEmpty() && stack.isDamageableItem()) {
                            stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
                            if (stack.isEmpty()) {
                                return;
                            }
                        }
                    }
                }
            }
        } finally {
            BREAKING_AOE.set(false);
        }
    }
}
