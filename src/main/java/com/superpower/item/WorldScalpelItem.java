package com.superpower.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class WorldScalpelItem extends Item {
    private static final int COOLDOWN_TICKS = 2;

    public WorldScalpelItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            Vec3 eyePos = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();
            double reach = player.blockInteractionRange();
            Vec3 endPos = eyePos.add(look.scale(reach));

            BlockHitResult hit = serverLevel.clip(new ClipContext(
                    eyePos,
                    endPos,
                    ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.ANY,
                    player
            ));

            if (hit.getType() == HitResult.Type.BLOCK) {
                BlockPos targetPos = hit.getBlockPos();
                if (serverLevel.isInWorldBounds(targetPos)) {
                    scalpelBlock(serverLevel, player, stack, targetPos);
                }
            }
        }

        player.swing(hand);
        player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
        return InteractionResult.SUCCESS;
    }

    private static void scalpelBlock(ServerLevel level, Player player, ItemStack toolStack, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        ItemStack preservedEntityStack = createPreservedBlockEntityStack(level, state, blockEntity);

        List<ItemStack> drops = preservedEntityStack.isEmpty()
                ? Block.getDrops(state, level, pos, blockEntity, player, toolStack)
                : List.of(preservedEntityStack);

        level.removeBlockEntity(pos);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

        if (!drops.isEmpty()) {
            for (ItemStack drop : drops) {
                if (!drop.isEmpty()) {
                    Block.popResource(level, pos, drop);
                }
            }
        } else {
            ItemStack fallback = resolveFallbackItem(state);
            if (!fallback.isEmpty()) {
                Block.popResource(level, pos, fallback);
            }
        }

        level.playSound(
                null,
                pos,
                SoundEvents.UI_STONECUTTER_TAKE_RESULT,
                SoundSource.PLAYERS,
                0.9F,
                1.3F
        );
    }

    @SuppressWarnings("unchecked")
    private static ItemStack createPreservedBlockEntityStack(ServerLevel level, BlockState state, BlockEntity blockEntity) {
        if (blockEntity == null) {
            return ItemStack.EMPTY;
        }

        Item asItem = state.getBlock().asItem();
        if (asItem == null || asItem == Items.AIR) {
            return ItemStack.EMPTY;
        }

        CompoundTag tag = blockEntity.saveWithoutMetadata(level.registryAccess());
        tag.remove("x");
        tag.remove("y");
        tag.remove("z");

        ItemStack stack = new ItemStack(asItem);
        @SuppressWarnings("rawtypes")
        TypedEntityData typedData = TypedEntityData.of(blockEntity.getType(), tag);
        stack.set(DataComponents.BLOCK_ENTITY_DATA, typedData);
        return stack;
    }

    private static ItemStack resolveFallbackItem(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.WATER) {
            return new ItemStack(Items.WATER_BUCKET);
        }
        if (block == Blocks.LAVA) {
            return new ItemStack(Items.LAVA_BUCKET);
        }

        Item asItem = block.asItem();
        if (asItem != null && asItem != Items.AIR) {
            return new ItemStack(asItem);
        }

        return ItemStack.EMPTY;
    }
}
