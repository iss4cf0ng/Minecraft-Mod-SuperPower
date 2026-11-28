package com.superpower.client;

import com.superpower.item.BlazeWandItem;
import com.superpower.item.DestroyerWandItem;
import com.superpower.network.Griefer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.item.Item;

public class SuperPowerClient implements ClientModInitializer {
	private boolean wasAttackDown = false;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null) {
				wasAttackDown = false;
				return;
			}

			boolean attackDown = client.options.keyAttack.isDown();
			if (attackDown && !wasAttackDown) {
				Item heldItem = client.player.getMainHandItem().getItem();
				if (heldItem instanceof BlazeWandItem || heldItem instanceof DestroyerWandItem) {
					ClientPlayNetworking.send(new Griefer());
				}
			}
			wasAttackDown = attackDown;
		});
	}
}