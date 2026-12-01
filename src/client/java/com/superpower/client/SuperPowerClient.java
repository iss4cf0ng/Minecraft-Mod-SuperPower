package com.superpower.client;

import com.superpower.SuperPower;
import com.superpower.item.BlazeWandItem;
import com.superpower.item.DestroyerWandItem;
import com.superpower.network.Griefer;
import com.superpower.network.LeftClickSwordWavePayload;
import com.superpower.network.LeftClickWitherStarPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class SuperPowerClient implements ClientModInitializer {
	private boolean wasAttackDown = false;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null || client.level == null) {
				wasAttackDown = false;
				return;
			}

			boolean attackDown = client.options.keyAttack.isDown();
			if (attackDown && !wasAttackDown) {
				ItemStack mainHand = client.player.getMainHandItem();
				Item heldItem = mainHand.getItem();

				if (heldItem instanceof BlazeWandItem || heldItem instanceof DestroyerWandItem) {
					ClientPlayNetworking.send(new Griefer());
				} else if (mainHand.is(SuperPower.SWORD_WAVE) && !client.player.getCooldowns().isOnCooldown(mainHand)) {
					ClientPlayNetworking.send(new LeftClickSwordWavePayload());
				} else if (mainHand.is(SuperPower.WITHER_STAR) && !client.player.getCooldowns().isOnCooldown(mainHand)) {
					ClientPlayNetworking.send(new LeftClickWitherStarPayload());
				}
			}
			wasAttackDown = attackDown;
		});
	}
}