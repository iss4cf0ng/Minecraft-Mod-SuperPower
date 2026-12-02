package com.superpower;

import com.superpower.entity.SuperArrow;
import com.superpower.item.*;
import com.superpower.network.Griefer;
import com.superpower.network.LeftClickSwordWavePayload;
import com.superpower.network.LeftClickWitherStarPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;

public class SuperPower implements ModInitializer {
	public static final String MOD_ID = "superpower";

	public static final Identifier GRIEFER_WAND_ID = Identifier.fromNamespaceAndPath(MOD_ID, "griefer_wand");
	public static final Item GRIEFER_WAND = Registry.register(
			BuiltInRegistries.ITEM,
			GRIEFER_WAND_ID,
			new BlazeWandItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, GRIEFER_WAND_ID)))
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

	public static final Identifier CURSE_ROAR_ID = Identifier.fromNamespaceAndPath(MOD_ID, "curse_roar");
	public static final Item CURSE_ROAR = Registry.register(
			BuiltInRegistries.ITEM,
			CURSE_ROAR_ID,
			new CurseRoarItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, CURSE_ROAR_ID)))
	);

	public static final Identifier LASER_BEAM_ID = Identifier.fromNamespaceAndPath(MOD_ID, "laser_beam");
	public static final Item LASER_BEAM = Registry.register(
			BuiltInRegistries.ITEM,
			LASER_BEAM_ID,
			new LaserBeamItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, LASER_BEAM_ID)))
	);

	public static final Identifier SWORD_WAVE_ID = Identifier.fromNamespaceAndPath(MOD_ID, "sword_wave");
	public static final Item SWORD_WAVE = Registry.register(
			BuiltInRegistries.ITEM,
			SWORD_WAVE_ID,
			new SwordWaveItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, SWORD_WAVE_ID)))
	);

	public static final Identifier MALEVOLENT_SHRINE_ID = Identifier.fromNamespaceAndPath(MOD_ID, "malevolent_shrine");
	public static final Item MALEVOLENT_SHRINE = Registry.register(
			BuiltInRegistries.ITEM,
			MALEVOLENT_SHRINE_ID,
			new MalevolentShrineItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, MALEVOLENT_SHRINE_ID)))
	);

	public static final Identifier FLAMETHROWER_ID = Identifier.fromNamespaceAndPath(MOD_ID, "flamethrower");
	public static final Item FLAMETHROWER = Registry.register(
			BuiltInRegistries.ITEM,
			FLAMETHROWER_ID,
			new FlamethrowerItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, FLAMETHROWER_ID)))
	);

	public static final Identifier HELL_WAND_ID = Identifier.fromNamespaceAndPath(MOD_ID, "hell_wand");
	public static final Item HELL_WAND = Registry.register(
			BuiltInRegistries.ITEM,
			HELL_WAND_ID,
			new HellWandItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, HELL_WAND_ID)))
	);

	public static final Identifier WITHER_STAR_ID = Identifier.fromNamespaceAndPath(MOD_ID, "wither_star");
	public static final Item WITHER_STAR = Registry.register(
			BuiltInRegistries.ITEM,
			WITHER_STAR_ID,
			new WitherStarItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, WITHER_STAR_ID)))
	);

	public static final Identifier ARMOR_PIERCE_SWORD_ID = Identifier.fromNamespaceAndPath(MOD_ID, "armor_pierce_sword");
	public static final Item ARMOR_PIERCE_SWORD = Registry.register(
			BuiltInRegistries.ITEM,
			ARMOR_PIERCE_SWORD_ID,
			new ArmorPiercingSwordItem(
				ToolMaterial.NETHERITE,
				0.0F,
				-2.4F,
				10.0F,
				new Item.Properties().setId(ResourceKey.create(Registries.ITEM, ARMOR_PIERCE_SWORD_ID))
			)
	);

	public static final Identifier VEIN_PICKAXE_ID =
			Identifier.fromNamespaceAndPath(MOD_ID, "vein_pickaxe");
	public static final Item VEIN_PICKAXE = Registry.register(
			BuiltInRegistries.ITEM,
			VEIN_PICKAXE_ID,
			new VeinPickaxeItem(
					ToolMaterial.NETHERITE,
					1.0F,
					-2.8F,
					new Item.Properties().setId(ResourceKey.create(Registries.ITEM, VEIN_PICKAXE_ID))
			)
	);

	public static final Identifier VEIN_SHOVEL_ID =
			Identifier.fromNamespaceAndPath(MOD_ID, "vein_shovel");
	public static final Item VEIN_SHOVEL = Registry.register(
			BuiltInRegistries.ITEM,
			VEIN_SHOVEL_ID,
			new VeinShovelItem(
					ToolMaterial.NETHERITE,
					1.5F,
					-3.0F,
					new Item.Properties().setId(ResourceKey.create(Registries.ITEM, VEIN_SHOVEL_ID))
			)
	);

	public static final Identifier VEIN_AXE_ID =
			Identifier.fromNamespaceAndPath(MOD_ID, "vein_axe");
	public static final Item VEIN_AXE = Registry.register(
			BuiltInRegistries.ITEM,
			VEIN_AXE_ID,
			new VeinAxeItem(
					ToolMaterial.NETHERITE,
					5.0F,
					-3.0F,
					new Item.Properties().setId(ResourceKey.create(Registries.ITEM, VEIN_AXE_ID))
			)
	);

	public static final Identifier WORLD_SCALPEL_ID =
			Identifier.fromNamespaceAndPath(MOD_ID, "world_scalpel");
	public static final Item WORLD_SCALPEL = Registry.register(
			BuiltInRegistries.ITEM,
			WORLD_SCALPEL_ID,
			new WorldScalpelItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, WORLD_SCALPEL_ID)))
	);

	// Creative mode tag page

	public static final Identifier SUPERPOWER_TAB_ID = Identifier.fromNamespaceAndPath(MOD_ID, "superpower_tab");
	public static final CreativeModeTab SUPERPOWER_TAB = Registry.register(
			BuiltInRegistries.CREATIVE_MODE_TAB,
			SUPERPOWER_TAB_ID,
			FabricItemGroup.builder()
					.title(Component.translatable("itemGroup.superpower.main"))
					.icon(() -> new ItemStack(GRIEFER_WAND))
					.displayItems((displayContext, entries) -> {
						entries.accept(VEIN_PICKAXE);
						entries.accept(VEIN_AXE);
						entries.accept(VEIN_SHOVEL);
						entries.accept(ARMOR_PIERCE_SWORD);
						entries.accept(GRIEFER_WAND);
						entries.accept(DESTROYER_WAND);
						entries.accept(LIGHTNING_WAND);
						entries.accept(EDEN_SHARD);
						entries.accept(PERCENTAGE_BLADE);
						entries.accept(ICE_GRIMOIRE);
						entries.accept(CURSE_KILL);
						entries.accept(CURSE_ROAR);
						entries.accept(AQUA_FORCE);
						entries.accept(LASER_BEAM);
						entries.accept(SWORD_WAVE);
						entries.accept(MALEVOLENT_SHRINE);
						entries.accept(FLAMETHROWER);
						entries.accept(HELL_WAND);
						entries.accept(WITHER_STAR);
						entries.accept(WORLD_SCALPEL);
					})
					.build()
	);

	public static void tryTriggerLeftClickWave(ServerPlayer player) {
		ItemStack stack = player.getMainHandItem();
		if (!stack.is(SWORD_WAVE) || player.getCooldowns().isOnCooldown(stack)) {
			return;
		}
		player.getCooldowns().addCooldown(stack, 10);
		player.swing(InteractionHand.MAIN_HAND);
		SwordWaveItem.triggerWave(player, SwordWaveItem.WavePattern.HORIZONTAL);
	}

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

		PayloadTypeRegistry.playC2S().register(LeftClickSwordWavePayload.TYPE, LeftClickSwordWavePayload.STREAM_CODEC);

		ServerPlayNetworking.registerGlobalReceiver(LeftClickSwordWavePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			context.server().execute(() -> tryTriggerLeftClickWave(player));
		});

		PayloadTypeRegistry.playC2S().register(
				LeftClickWitherStarPayload.TYPE,
				LeftClickWitherStarPayload.STREAM_CODEC
		);

		ServerPlayNetworking.registerGlobalReceiver(LeftClickWitherStarPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			ServerLevel level = player.level();

			context.server().execute(() -> {
				ItemStack mainHand = player.getMainHandItem();
				if (!mainHand.is(WITHER_STAR) || player.getCooldowns().isOnCooldown(mainHand)) {
					return;
				}

				WitherStarItem.shootWitherSkull(level, player, true);
				player.swing(InteractionHand.MAIN_HAND);
				player.getCooldowns().addCooldown(mainHand, 10);
			});
		});

		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			if (player.getItemInHand(hand).is(SWORD_WAVE)) {
				if (!world.isClientSide() && player instanceof ServerPlayer serverPlayer) {
					tryTriggerLeftClickWave(serverPlayer);
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});

		AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (player.getItemInHand(hand).is(SWORD_WAVE)) {
				if (!world.isClientSide() && player instanceof ServerPlayer serverPlayer) {
					tryTriggerLeftClickWave(serverPlayer);
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
	}
}