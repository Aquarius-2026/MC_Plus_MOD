package com.aquarius_2026.minecraftplus;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class InfiniteBackpackItem extends Item {
    public InfiniteBackpackItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            openBackpack(sp, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    public static void openBackpack(ServerPlayer player, ItemStack stack) {
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new InfiniteBackpackMenu(id, inv, stack, 1),
                Component.literal("無限バックパック")
        ));
    }
}
