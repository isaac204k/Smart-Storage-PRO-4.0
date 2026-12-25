package com.smartstorage.storage;

import com.smartstorage.core.ItemOps;
import com.smartstorage.core.SlotStore;
import com.smartstorage.core.TransferEngine;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

public record ContainerStore(Container container, int size) implements SlotStore<ItemStack> {
    private static final ItemOps<ItemStack> OPS = new ItemOps<>() {
        public ItemStack empty() { return ItemStack.EMPTY; }
        public boolean isEmpty(ItemStack s) { return s.isEmpty(); }
        public int count(ItemStack s) { return s.getCount(); }
        public int maxStack(ItemStack s) { return s.getMaxStackSize(); }
        public boolean same(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameComponents(a, b); }
        public ItemStack copy(ItemStack s, int count) { return s.copyWithCount(count); }
    };

    public static final TransferEngine<ItemStack> ENGINE = new TransferEngine<>(OPS);

    @Override public ItemStack get(int slot) { return container.getItem(slot); }
    @Override public void set(int slot, ItemStack stack) { container.setItem(slot, stack); }
    @Override public int limit(ItemStack stack) { return container.getMaxStackSize(stack); }
    @Override public boolean canInsert(int slot, ItemStack stack) { return container.canPlaceItem(slot, stack); }
    @Override public void changed() { container.setChanged(); }
}
