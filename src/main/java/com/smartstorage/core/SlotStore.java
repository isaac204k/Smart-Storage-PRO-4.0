package com.smartstorage.core;

/** Vista de un conjunto de ranuras, independiente de Minecraft. */
public interface SlotStore<T> {
    int size();
    T get(int slot);
    void set(int slot, T stack);
    int limit(T stack);
    boolean canInsert(int slot, T stack);
    void changed();
}
