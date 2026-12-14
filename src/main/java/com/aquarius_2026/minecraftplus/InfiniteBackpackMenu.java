package com.aquarius_2026.minecraftplus;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public class InfiniteBackpackMenu extends ChestMenu {
    private static final int STORAGE_SLOTS = 45;
    private static final int TOTAL_SLOTS = 54;
    private final ItemStack backpackStack;
    private final Player player;
    private int currentPage;

    public InfiniteBackpackMenu(int containerId, Inventory playerInv, ItemStack backpackStack, int initialPage) {
        super(MenuType.GENERIC_9x6, containerId, playerInv, new SimpleContainer(TOTAL_SLOTS), 6);
        this.backpackStack = backpackStack;
        this.player = playerInv.player;
        this.currentPage = Math.max(1, initialPage);
        loadPage(this.currentPage);
    }

    private void loadPage(int page) {
        SimpleContainer container = (SimpleContainer) this.getContainer();
        for (int i = 0; i < TOTAL_SLOTS; i++) {
            container.setItem(i, ItemStack.EMPTY);
        }

        CompoundTag tag = backpackStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag pagesTag = tag.getCompound("Pages");
        CompoundTag pageData = pagesTag.getCompound("Page_" + page);
        var ops = player.level().registryAccess().createSerializationContext(NbtOps.INSTANCE);

        for (int i = 0; i < STORAGE_SLOTS; i++) {
            String key = "Slot" + i;
            if (pageData.contains(key)) {
                int slot = i;
                ItemStack.CODEC.parse(ops, pageData.get(key))
                        .result()
                        .ifPresent(item -> container.setItem(slot, item));
            }
        }

        // 下段（スロット45〜53）をページ操作バーにする
        ItemStack filler = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
        filler.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
        for (int i = STORAGE_SLOTS; i < TOTAL_SLOTS; i++) {
            container.setItem(i, filler.copy());
        }

        if (page > 1) {
            ItemStack prev = new ItemStack(Items.ARROW);
            prev.set(DataComponents.CUSTOM_NAME, Component.literal("§e前のページ (" + (page - 1) + "ページ目へ)"));
            container.setItem(45, prev);
        }

        ItemStack info = new ItemStack(Items.BOOK);
        info.set(DataComponents.CUSTOM_NAME, Component.literal("§b現在のページ: " + page));
        info.setCount(Math.min(page, 64));
        container.setItem(49, info);

        ItemStack next = new ItemStack(Items.ARROW);
        next.set(DataComponents.CUSTOM_NAME, Component.literal("§a次のページ (" + (page + 1) + "ページ目へ)"));
        container.setItem(53, next);
    }

    private void saveCurrentPage() {
        if (player.level().isClientSide()) return;
        SimpleContainer container = (SimpleContainer) this.getContainer();
        CompoundTag tag = backpackStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag pagesTag = tag.getCompound("Pages");
        CompoundTag pageData = new CompoundTag();
        var ops = player.level().registryAccess().createSerializationContext(NbtOps.INSTANCE);

        for (int i = 0; i < STORAGE_SLOTS; i++) {
            int slot = i;
            ItemStack item = container.getItem(slot);
            if (!item.isEmpty()) {
                ItemStack.CODEC.encodeStart(ops, item)
                        .result()
                        .ifPresent(nbt -> pageData.put("Slot" + slot, nbt));
            }
        }
        pagesTag.put("Page_" + currentPage, pageData);
        tag.put("Pages", pagesTag);
        backpackStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public void setPage(int newPage) {
        if (newPage < 1) newPage = 1;
        saveCurrentPage();
        this.currentPage = newPage;
        loadPage(newPage);
        this.broadcastChanges();
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= STORAGE_SLOTS && slotId < TOTAL_SLOTS) {
            if (slotId == 45 && currentPage > 1) {
                setPage(currentPage - 1);
            } else if (slotId == 53) {
                setPage(currentPage + 1);
            }
            return;
        }
        if (slotId >= 0 && slotId < this.slots.size()) {
            Slot slot = this.slots.get(slotId);
            if (slot.hasItem() && slot.getItem() == backpackStack) {
                return;
            }
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= STORAGE_SLOTS && index < TOTAL_SLOTS) {
            return ItemStack.EMPTY;
        }
        if (index >= 0 && index < this.slots.size()) {
            Slot slot = this.slots.get(index);
            if (slot.hasItem() && slot.getItem() == backpackStack) {
                return ItemStack.EMPTY;
            }
        }
        ItemStack result = super.quickMoveStack(player, index);
        saveCurrentPage();
        return result;
    }

    @Override
    public void removed(Player player) {
        saveCurrentPage();
        super.removed(player);
    }

    @Override
    public boolean stillValid(Player player) {
        return !backpackStack.isEmpty();
    }
}
