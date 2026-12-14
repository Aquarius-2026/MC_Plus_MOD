package com.aquarius_2026.minecraftplus;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.emi.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;

public class MinecraftPlus implements ModInitializer {
	public static final String MOD_ID = "minecraft-plus";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final ResourceLocation INFINITE_BACKPACK_ID = ResourceLocation.fromNamespaceAndPath(MOD_ID, "infinite_backpack");
	public static final Item INFINITE_BACKPACK = new InfiniteBackpackItem(new Item.Properties());

	public static final ResourceKey<Enchantment> CHAIN_MINE = ResourceKey.create(
			Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath(MOD_ID, "chain_mine")
	);
	public static final ResourceKey<Enchantment> KNOCK_UP = ResourceKey.create(
			Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath(MOD_ID, "knock_up")
	);
	public static final ResourceKey<Enchantment> ENEMY_EXPLODE = ResourceKey.create(
			Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath(MOD_ID, "enemy_explode")
	);

	public static final ResourceKey<CreativeModeTab> MCP_TAB_KEY = ResourceKey.create(
			Registries.CREATIVE_MODE_TAB, ResourceLocation.fromNamespaceAndPath(MOD_ID, "mcp_tab")
	);

	public static final CreativeModeTab MCP_TAB = FabricItemGroup.builder()
			.icon(() -> new ItemStack(INFINITE_BACKPACK))
			.title(Component.translatable("itemGroup.minecraft-plus"))
			.displayItems((context, entries) -> {
				entries.accept(INFINITE_BACKPACK);
			})
			.build();

	@Override
	public void onInitialize() {
		Registry.register(BuiltInRegistries.ITEM, INFINITE_BACKPACK_ID, INFINITE_BACKPACK);
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, MCP_TAB_KEY, MCP_TAB);
		EnchantmentEvents.register();
		LOGGER.info("Minecraft Plus (minecraft-plus) for 1.21.1 initialized!");
//Trinkets Slot Open
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			dispatcher.register(Commands.literal("backpack").executes(context -> {
				var player = context.getSource().getPlayerOrException();
				var optComp = TrinketsApi.getTrinketComponent(player);
				if (optComp.isPresent()) {
					var equipped = optComp.get().getEquipped(INFINITE_BACKPACK);
					if (!equipped.isEmpty()) {
						InfiniteBackpackItem.openBackpack(player, equipped.get(0).getB());
						return 1;
					}
				}
				context.getSource().sendFailure(Component.literal("背中スロットに無限バックパックを装備していません！"));
				return 0;
			}));
		});
	}
}
