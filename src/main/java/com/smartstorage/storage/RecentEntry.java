package com.smartstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record RecentEntry(String item, int count) {
    public static final Codec<RecentEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("item").forGetter(RecentEntry::item),
            Codec.INT.fieldOf("count").forGetter(RecentEntry::count)
    ).apply(i, RecentEntry::new));
}
