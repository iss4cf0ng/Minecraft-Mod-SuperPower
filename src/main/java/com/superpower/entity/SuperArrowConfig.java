package com.superpower.entity;

import net.minecraft.world.effect.MobEffectInstance;

import java.util.List;
import java.util.function.Supplier;

public record SuperArrowConfig(
        float damage,
        boolean discardOnHitBlock,
        boolean explodeOnHit,
        float explosionRadius,
        boolean explosionFire,
        double knockbackStrength,
        boolean bypassDamageCooldown,
        Supplier<List<MobEffectInstance>> effectsSupplier
) {
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private float damage = 10.0f;
        private boolean discardOnHitBlock = false;
        private boolean explodeOnHit = false;
        private float explosionRadius = 2.0f;
        private boolean explosionFire = false;
        private double knockbackStrength = 0.0;
        private boolean bypassDamageCooldown = false;
        private Supplier<List<MobEffectInstance>> effectsSupplier = List::of;

        public Builder damage(float damage) {
            this.damage = damage;
            return this;
        }

        public Builder discardOnHitBlock(boolean discardOnHitBlock) {
            this.discardOnHitBlock = discardOnHitBlock;
            return this;
        }

        public Builder explosion(float radius, boolean fire) {
            this.explodeOnHit = true;
            this.explosionRadius = radius;
            this.explosionFire = fire;
            return this;
        }

        public Builder knockback(double strength) {
            this.knockbackStrength = strength;
            return this;
        }

        public Builder bypassDamageCooldown(boolean bypass) {
            this.bypassDamageCooldown = bypass;
            return this;
        }

        public Builder effects(Supplier<List<MobEffectInstance>> effectsSupplier) {
            this.effectsSupplier = effectsSupplier;
            return this;
        }

        public SuperArrowConfig build() {
            return new SuperArrowConfig(
                    damage,
                    discardOnHitBlock,
                    explodeOnHit,
                    explosionRadius,
                    explosionFire,
                    knockbackStrength,
                    bypassDamageCooldown,
                    effectsSupplier
            );
        }
    }
}