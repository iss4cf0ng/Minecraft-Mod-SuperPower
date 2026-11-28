package com.superpower.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;

import java.util.Properties;

public class PercentageBladeItem extends Item {
    private static final float MAX_HEALTH_PERCENT = 0.2f;

    public PercentageBladeItem(Properties properties) {
        super(properties.sword(ToolMaterial.NETHERITE, 3.0f, -2.4f));
    }

    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.postHurtEnemy(stack, target, attacker);

        if (!(attacker.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        if (!target.isAlive()) {
            return;
        }

        float bonusDamage = target.getMaxHealth() * MAX_HEALTH_PERCENT;
        if (bonusDamage <= 0.0f) {
            return;
        }

        target.invulnerableTime = 0;
        target.hurtTime = 0;

        if (attacker instanceof Player player) {
            target.hurtServer(serverLevel, target.damageSources().playerAttack(player), bonusDamage);
        } else {
            target.hurtServer(serverLevel, target.damageSources().mobAttack(attacker), bonusDamage);
        }
    }
}
