package com.smartstorage.storage;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Claves estables de objetos para un jugador con el terminal abierto. */
final class Session {
    private record Key(ItemStack stack) {
        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && ItemStack.isSameItemSameComponents(stack, k.stack);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(stack);
        }
    }

    private final Map<Key, Integer> ids = new HashMap<>();
    private final List<ItemStack> prototypes = new ArrayList<>();

    int keyOf(ItemStack stack) {
        Key key = new Key(stack.copyWithCount(1));
        Integer id = ids.get(key);
        if (id == null) {
            id = prototypes.size();
            prototypes.add(key.stack());
            ids.put(key, id);
        }
        return id;
    }

    ItemStack prototype(int id) {
        return id >= 0 && id < prototypes.size() ? prototypes.get(id) : ItemStack.EMPTY;
    }
}
