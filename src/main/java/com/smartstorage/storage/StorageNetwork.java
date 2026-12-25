package com.smartstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class StorageNetwork {
    private static final int MAX_RECENT = 30;

    public static final Codec<StorageNetwork> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(n -> n.id),
            Codec.STRING.fieldOf("name").forGetter(n -> n.name),
            UUIDUtil.STRING_CODEC.fieldOf("owner").forGetter(n -> n.owner),
            Codec.BOOL.fieldOf("public").forGetter(n -> n.publicAccess),
            Codec.BOOL.fieldOf("auto_sort").forGetter(n -> n.autoSort),
            ContainerRef.CODEC.listOf().fieldOf("containers").forGetter(n -> n.containers),
            RecentEntry.CODEC.listOf().fieldOf("deposited").forGetter(n -> n.deposited),
            RecentEntry.CODEC.listOf().fieldOf("withdrawn").forGetter(n -> n.withdrawn)
    ).apply(i, StorageNetwork::new));

    public final UUID id;
    public String name;
    public final UUID owner;
    public boolean publicAccess;
    public boolean autoSort;
    public final List<ContainerRef> containers;
    public final List<RecentEntry> deposited;
    public final List<RecentEntry> withdrawn;

    public StorageNetwork(UUID id, String name, UUID owner, boolean publicAccess, boolean autoSort,
                          List<ContainerRef> containers, List<RecentEntry> deposited, List<RecentEntry> withdrawn) {
        this.id = id;
        this.name = name;
        this.owner = owner;
        this.publicAccess = publicAccess;
        this.autoSort = autoSort;
        this.containers = new ArrayList<>(containers);
        this.deposited = new ArrayList<>(deposited);
        this.withdrawn = new ArrayList<>(withdrawn);
    }

    public static void remember(List<RecentEntry> list, String item, int count) {
        list.add(0, new RecentEntry(item, count));
        while (list.size() > MAX_RECENT) list.remove(list.size() - 1);
    }
}
