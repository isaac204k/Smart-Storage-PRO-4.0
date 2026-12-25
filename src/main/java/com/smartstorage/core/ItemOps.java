package com.smartstorage.core;

public interface ItemOps<T> {
    T empty();
    boolean isEmpty(T stack);
    int count(T stack);
    int maxStack(T stack);
    boolean same(T a, T b);
    T copy(T stack, int count);
}
