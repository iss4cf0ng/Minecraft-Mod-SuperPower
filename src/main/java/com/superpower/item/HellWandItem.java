package com.superpower.item;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Overwrite;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class HellWandItem extends Item {
    private static final int MAX_USE_DURATION_TICKS = 72000;
    private static final int RELEASE_COOLDOWN_TICKS = 10;
    private static final int ATTACK_INTERVAL_TICKS = 2;

    private static final double MAX_LOCK_RANGE = 24.0;
    private static final double MIN_AIM_DOT = 0.94;

    private static final float BASE_DAMAGE = 1.0f;
    private static final float DAMAGE_RAMP_PER_HIT = 0.65f;
    private static final float MAX_HP_PERCENT_CAP = 0.2f;

    private static final DustParticleOptions HELLFIRE_DUST = new DustParticleOptions(0xff3b00, 1.45f);
    private static final DustParticleOptions EMBER_CORE_DUST = new DustParticleOptions(0x8a0b00, 1.1f);

    private record LockState(UUID targetId, int hitCount) {}
    private static final Map<UUID, LockState> LOCK_STATES = new ConcurrentHashMap<>();

    public HellWandItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Overwrite
    public boolean IsFoil(ItemStack stack) {
        return true;
    }
}
