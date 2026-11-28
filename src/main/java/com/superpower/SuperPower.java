package com.superpower;

import com.superpower.entity.SuperArrow;
import com.superpower.item.*;
import com.superpower.network.Griefer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class SuperPower implements ModInitializer {
	public static final String MOD_ID = "superpower";

	public static final Identifier BLAZE_WAND_ID = Identifier.fromNamespaceAndPath(MOD_ID, "blaze_wand");
	public static final Item BLAZE_WAND = Registry.register(
			BuiltInRegistries.ITEM,
			BLAZE_WAND_ID,
			new BlazeWandItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, BLAZE_WAND_ID)))
	);

	public static final Identifier EDEN_SHARD_ID = Identifier.fromNamespaceAndPath(MOD_ID, "eden_shard");
	public static final Item EDEN_SHARD = Registry.register(
			BuiltInRegistries.ITEM,
			EDEN_SHARD_ID,
			new EdenShardItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, EDEN_SHARD_ID)))
	);

	public static final Identifier POWER_ARROW_ID = Identifier.fromNamespaceAndPath(MOD_ID, "power_arrow");
	public static final EntityType<SuperArrow> POWER_ARROW = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			POWER_ARROW_ID,
			EntityType.Builder.<SuperArrow>of(SuperArrow::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					.clientTrackingRange(4)
					.updateInterval(20)
					.build(ResourceKey.create(Registries.ENTITY_TYPE, POWER_ARROW_ID))
	);

	public static final Identifier DESTROYER_WAND_ID = Identifier.fromNamespaceAndPath(MOD_ID, "destroyer_wand");
	public static final Item DESTROYER_WAND = Registry.register(
			BuiltInRegistries.ITEM,
			DESTROYER_WAND_ID,
			new DestroyerWandItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, DESTROYER_WAND_ID)))
	);

	public static final Identifier PERCENTAGE_BLADE_ID = Identifier.fromNamespaceAndPath(MOD_ID, "percentage_blade");
	public static final Item PERCENTAGE_BLADE = Registry.register(
			BuiltInRegistries.ITEM,
			PERCENTAGE_BLADE_ID,
			new PercentageBladeItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, PERCENTAGE_BLADE_ID)))
	);

	public static final Identifier LIGHTNING_WAND_ID = Identifier.fromNamespaceAndPath(MOD_ID, "lightning_wand");
	public static final Item LIGHTNING_WAND = Registry.register(
			BuiltInRegistries.ITEM,
			LIGHTNING_WAND_ID,
			new LightningWandItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, LIGHTNING_WAND_ID)))
	);

	public static final Identifier ICE_GRIMOIRE_ID = Identifier.fromNamespaceAndPath(MOD_ID, "ice_grimoire");
	public static final Item ICE_GRIMOIRE = Registry.register(
			BuiltInRegistries.ITEM,
			ICE_GRIMOIRE_ID,
			new IceGrimoireItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, ICE_GRIMOIRE_ID)))
	);

	public static final Identifier CURSE_KILL_ID = Identifier.fromNamespaceAndPath(MOD_ID, "curse_kill");
	public static final Item CURSE_KILL = Registry.register(
			BuiltInRegistries.ITEM,
			CURSE_KILL_ID,
			new CurseKillItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, CURSE_KILL_ID)))
	);

	public static final Identifier AQUA_FORCE_ID = Identifier.fromNamespaceAndPath(MOD_ID, "aqua_force");
	public static final Item AQUA_FORCE = Registry.register(
			BuiltInRegistries.ITEM,
			AQUA_FORCE_ID,
			new AquaForceItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, AQUA_FORCE_ID)))
	);

	// Creative mode tag page

	public static final Identifier SUPERPOWER_TAB_ID = Identifier.fromNamespaceAndPath(MOD_ID, "superpower_tab");
	public static final CreativeModeTab SUPERPOWER_TAB = Registry.register(
			BuiltInRegistries.CREATIVE_MODE_TAB,
			SUPERPOWER_TAB_ID,
			FabricItemGroup.builder()
					.title(Component.translatable("itemGroup.superpower.main"))
					.icon(() -> new ItemStack(BLAZE_WAND))
					.displayItems((displayContext, entries) -> {
						entries.accept(BLAZE_WAND);
						entries.accept(DESTROYER_WAND);
						entries.accept(LIGHTNING_WAND);
						entries.accept(EDEN_SHARD);
						entries.accept(PERCENTAGE_BLADE);
						entries.accept(ICE_GRIMOIRE);
						entries.accept(CURSE_KILL);
						entries.accept(AQUA_FORCE);
					})
					.build()
	);

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.playC2S().register(Griefer.TYPE, Griefer.STREAM_CODEC);

		ServerPlayNetworking.registerGlobalReceiver(Griefer.TYPE, (payload, context) -> {
			context.server().execute(() -> {
				var player = context.player();
				ItemStack held = player.getMainHandItem();
				if (held.getItem() instanceof BlazeWandItem wand) {
					wand.castFireball(player, held);
				} else if (held.getItem() instanceof DestroyerWandItem destroyerWand) {
					destroyerWand.castMegaFireball(player);
				}
			});
		});
	}
}