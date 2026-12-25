package com.smartstorage.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Único punto del mod que mueve objetos. Regla: solo se resta del origen
 * exactamente lo que el destino ha aceptado, así que nada se crea ni se pierde.
 * Debe llamarse siempre desde el hilo del servidor.
 */
public final class TransferEngine<T> {
    private final ItemOps<T> ops;

    public TransferEngine(ItemOps<T> ops) {
        this.ops = ops;
    }

    private int room(SlotStore<T> store, T stack) {
        return Math.min(store.limit(stack), ops.maxStack(stack));
    }

    /** Inserta todo lo posible y devuelve cuántas unidades se aceptaron. No modifica {@code stack}. */
    public int insert(List<? extends SlotStore<T>> targets, T stack) {
        if (ops.isEmpty(stack)) return 0;
        int left = ops.count(stack);
        // Primera pasada: completar pilas existentes. Segunda: ranuras vacías.
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (SlotStore<T> store : targets) {
                for (int i = 0; i < store.size() && left > 0; i++) {
                    T current = store.get(i);
                    boolean empty = ops.isEmpty(current);
                    if (pass == 0 ? empty || !ops.same(current, stack) : !empty) continue;
                    if (!store.canInsert(i, stack)) continue;
                    int have = empty ? 0 : ops.count(current);
                    int add = Math.min(left, room(store, stack) - have);
                    if (add <= 0) continue;
                    store.set(i, ops.copy(stack, have + add));
                    store.changed();
                    left -= add;
                }
            }
        }
        return ops.count(stack) - left;
    }

    /** Mueve hasta {@code max} unidades de una ranura. Devuelve las unidades movidas. */
    public int move(SlotStore<T> from, int slot, List<? extends SlotStore<T>> to, long max) {
        T source = from.get(slot);
        if (ops.isEmpty(source) || max <= 0) return 0;
        int have = ops.count(source);
        T prototype = ops.copy(source, (int) Math.min(have, max));
        int moved = insert(to, prototype);
        if (moved > 0) {
            from.set(slot, moved >= have ? ops.empty() : ops.copy(prototype, have - moved));
            from.changed();
        }
        return moved;
    }

    public long moveMatching(List<? extends SlotStore<T>> from, Predicate<T> match,
                             List<? extends SlotStore<T>> to, long max) {
        long total = 0;
        for (SlotStore<T> store : from) {
            for (int i = 0; i < store.size() && total < max; i++) {
                T stack = store.get(i);
                if (!ops.isEmpty(stack) && match.test(stack)) total += move(store, i, to, max - total);
            }
        }
        return total;
    }

    /**
     * Fusiona y ordena todo el contenido. Primero calcula el resultado completo y
     * solo escribe si todo cabe; si no, no toca nada y devuelve false.
     */
    public boolean reorganize(List<? extends SlotStore<T>> stores, Comparator<T> order) {
        List<T> merged = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (SlotStore<T> store : stores) {
            for (int i = 0; i < store.size(); i++) {
                T stack = store.get(i);
                if (ops.isEmpty(stack)) continue;
                int at = -1;
                for (int k = 0; k < merged.size(); k++) {
                    if (ops.same(merged.get(k), stack)) { at = k; break; }
                }
                if (at < 0) {
                    merged.add(ops.copy(stack, 1));
                    counts.add(ops.count(stack));
                } else {
                    counts.set(at, counts.get(at) + ops.count(stack));
                }
            }
        }
        List<Integer> sorted = new ArrayList<>();
        for (int k = 0; k < merged.size(); k++) sorted.add(k);
        sorted.sort((a, b) -> order.compare(merged.get(a), merged.get(b)));

        List<List<T>> plan = new ArrayList<>();
        for (SlotStore<T> store : stores) {
            List<T> slots = new ArrayList<>();
            for (int i = 0; i < store.size(); i++) slots.add(ops.empty());
            plan.add(slots);
        }
        for (int k : sorted) {
            T item = merged.get(k);
            int left = counts.get(k);
            for (int s = 0; s < stores.size() && left > 0; s++) {
                SlotStore<T> store = stores.get(s);
                for (int i = 0; i < store.size() && left > 0; i++) {
                    if (!ops.isEmpty(plan.get(s).get(i)) || !store.canInsert(i, item)) continue;
                    int put = Math.min(left, room(store, item));
                    if (put <= 0) continue;
                    plan.get(s).set(i, ops.copy(item, put));
                    left -= put;
                }
            }
            if (left > 0) return false;
        }
        for (int s = 0; s < stores.size(); s++) {
            SlotStore<T> store = stores.get(s);
            for (int i = 0; i < store.size(); i++) store.set(i, plan.get(s).get(i));
            store.changed();
        }
        return true;
    }
}
