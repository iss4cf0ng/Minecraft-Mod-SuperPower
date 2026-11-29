package com.superpower.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class SuperArrow extends Arrow {
    private SuperArrowConfig config = SuperArrowConfig.builder().build();
    private Vec3 spawnOrigin;

    public SuperArrow(EntityType<? extends Arrow> entityType, Level level) {
        super(entityType, level);
        this.spawnOrigin = this.position();
    }

    public SuperArrow(
            Level level,
            LivingEntity owner,
            ItemStack pickupItemStack,
            @Nullable ItemStack firedFromWeapon,
            SuperArrowConfig config
    ) {
        super(level, owner, pickupItemStack, firedFromWeapon);
        this.config = config;
        this.spawnOrigin = owner.position();
    }

    public void setConfig(SuperArrowConfig config) {
        this.config = config;
    }

    public void setSpawnOrigin(Vec3 origin) {
        this.spawnOrigin = origin;
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);

        if (this.level() instanceof ServerLevel serverLevel && this.config.explodeOnHit()) {
            Vec3 loc = result.getLocation();
            serverLevel.explode(
                    this.getOwner(),
                    loc.x,
                    loc.y,
                    loc.z,
                    this.config.explosionRadius(),
                    this.config.explosionFire(),
                    Level.ExplosionInteraction.MOB
            );
        }

        if (this.config.discardOnHitBlock()) {
            this.discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        Entity owner = this.getOwner();

        if (target == owner) {
            return;
        }

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            this.discard();
            return;
        }

        if (this.config.explodeOnHit()) {
            serverLevel.explode(
                    owner,
                    this.getX(),
                    this.getY(),
                    this.getZ(),
                    this.config.explosionRadius(),
                    this.config.explosionFire(),
                    Level.ExplosionInteraction.MOB
            );
        }

        if (target instanceof LivingEntity livingTarget) {
            if (this.config.bypassDamageCooldown()) {
                livingTarget.invulnerableTime = 0;
                livingTarget.hurtTime = 0;
            }

            DamageSource damageSource = owner instanceof Player player
                    ? serverLevel.damageSources().playerAttack(player)
                    : this.damageSources().arrow(this, owner);

            livingTarget.hurtServer(serverLevel, damageSource, this.config.damage());

            if (this.config.bypassDamageCooldown()) {
                livingTarget.invulnerableTime = 0;
            }

            for (MobEffectInstance effect : this.config.effectsSupplier().get()) {
                livingTarget.addEffect(effect);
            }

            if (this.config.knockbackStrength() > 0) {
                Vec3 dir = this.getDeltaMovement().normalize();
                if (dir.lengthSqr() > 1.0e-6) {
                    livingTarget.push(
                            dir.x * this.config.knockbackStrength(),
                            0.25 * Math.min(this.config.knockbackStrength(), 2.0),
                            dir.z * this.config.knockbackStrength()
                    );
                    livingTarget.hurtMarked = true;
                }
            }
        }

        this.discard();
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }
}