package com.superpower.item;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class LightningWandItem extends Item {
    private static final double MAX_RANGE = 64.0;
    private static final int COOLDOWN_TICKS = 10;

    public LightningWandItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }

        BlockHitResult hitResult = raycastBlock(level, player, MAX_RANGE);
        if (hitResult.getType() != HitResult.Type.BLOCK) {
            return InteractionResult.PASS;
        }

        player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            BlockPos targetPos = hitResult.getBlockPos();
            Vec3 strikePos = Vec3.atBottomCenterOf(targetPos.above());

            LightningBolt lightning = EntityType.LIGHTNING_BOLT.create(serverLevel, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            if (lightning != null) {
                lightning.setPos(strikePos.x, strikePos.y, strikePos.z);
                lightning.setCause(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer ? serverPlayer : null);
                serverLevel.addFreshEntity(lightning);
            }
        }

        return InteractionResult.SUCCESS;
    }

    private static BlockHitResult raycastBlock(Level level, Player player, double maxDistance) {
        Vec3 eyePos = player.getEyePosition();
        Vec3 lookVec = player.getLookAngle();
        Vec3 endPos = eyePos.add(lookVec.scale(maxDistance));

        ClipContext context = new ClipContext(
                eyePos,
                endPos,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                player
        );
        return level.clip(context);
    }
}