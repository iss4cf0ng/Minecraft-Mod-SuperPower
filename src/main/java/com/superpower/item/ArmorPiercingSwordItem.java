package com.superpower.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.Level;

public class ArmorPiercingSwordItem extends Item {

    public static final ResourceKey<DamageType> ARMOR_PIERCE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("superpower", "armor_pierce_blade"));
    private final float pierceDamage;

    public ArmorPiercingSwordItem(ToolMaterial material, float attackDamage, float attackSpeed, float pierceDamage, Properties properties) {
        super(properties.sword(material, attackDamage, attackSpeed));
        this.pierceDamage = pierceDamage;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        Level level = attacker.level();
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel && attacker instanceof Player player) {
            if (target.isAlive() && !target.isRemoved()) {
                DamageSource source = new DamageSource(serverLevel.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ARMOR_PIERCE_DAMAGE), player);
                target.invulnerableTime = 0;
                target.hurtTime = 0;
                target.hurtServer(serverLevel, source, this.pierceDamage);
                target.invulnerableTime = 0;;
            }
        }
    }
}
