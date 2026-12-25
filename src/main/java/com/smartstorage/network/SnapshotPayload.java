package com.smartstorage.network;

import com.smartstorage.SmartStorageMod;
import com.smartstorage.storage.RecentEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Estado completo de la red que ve el jugador. */
public record SnapshotPayload(boolean open, BlockPos terminal, String networkId, String networkName,
                              boolean canManage, boolean publicAccess, boolean autoSort,
                              int usedSlots, int totalSlots, List<Entry> entries, List<ContainerInfo> containers,
                              List<RecentEntry> deposited, List<RecentEntry> withdrawn,
                              List<NetworkInfo> networks, String message) implements CustomPacketPayload {

    public record Location(int container, long count) {}
    public record Entry(int key, ItemStack stack, long count, List<Location> locations) {}
    public record ContainerInfo(String dimension, BlockPos pos, boolean isDouble, boolean loaded, int used, int size) {}
    public record NetworkInfo(String id, String name) {}

    public static final Type<SnapshotPayload> TYPE = new Type<>(SmartStorageMod.id("snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SnapshotPayload> CODEC =
            StreamCodec.of(SnapshotPayload::write, SnapshotPayload::read);

    private static <T> void writeList(RegistryFriendlyByteBuf buf, List<T> list, Consumer<T> writer) {
        buf.writeVarInt(list.size());
        list.forEach(writer);
    }

    private static <T> List<T> readList(RegistryFriendlyByteBuf buf, Supplier<T> reader) {
        int size = buf.readVarInt();
        List<T> list = new ArrayList<>();
        for (int i = 0; i < size; i++) list.add(reader.get());
        return list;
    }

    private static void write(RegistryFriendlyByteBuf buf, SnapshotPayload p) {
        buf.writeBoolean(p.open);
        buf.writeBlockPos(p.terminal);
        buf.writeUtf(p.networkId);
        buf.writeUtf(p.networkName);
        buf.writeBoolean(p.canManage);
        buf.writeBoolean(p.publicAccess);
        buf.writeBoolean(p.autoSort);
        buf.writeVarInt(p.usedSlots);
        buf.writeVarInt(p.totalSlots);
        writeList(buf, p.entries, e -> {
            buf.writeVarInt(e.key);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, e.stack);
            buf.writeVarLong(e.count);
            writeList(buf, e.locations, l -> {
                buf.writeVarInt(l.container);
                buf.writeVarLong(l.count);
            });
        });
        writeList(buf, p.containers, c -> {
            buf.writeUtf(c.dimension);
            buf.writeBlockPos(c.pos);
            buf.writeBoolean(c.isDouble);
            buf.writeBoolean(c.loaded);
            buf.writeVarInt(c.used);
            buf.writeVarInt(c.size);
        });
        for (List<RecentEntry> recent : List.of(p.deposited, p.withdrawn)) {
            writeList(buf, recent, r -> {
                buf.writeUtf(r.item());
                buf.writeVarInt(r.count());
            });
        }
        writeList(buf, p.networks, n -> {
            buf.writeUtf(n.id);
            buf.writeUtf(n.name);
        });
        buf.writeUtf(p.message);
    }

    private static SnapshotPayload read(RegistryFriendlyByteBuf buf) {
        // Los argumentos se evalúan de izquierda a derecha, en el mismo orden que write().
        return new SnapshotPayload(
                buf.readBoolean(), buf.readBlockPos(), buf.readUtf(), buf.readUtf(),
                buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                buf.readVarInt(), buf.readVarInt(),
                readList(buf, () -> new Entry(buf.readVarInt(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        buf.readVarLong(), readList(buf, () -> new Location(buf.readVarInt(), buf.readVarLong())))),
                readList(buf, () -> new ContainerInfo(buf.readUtf(), buf.readBlockPos(), buf.readBoolean(),
                        buf.readBoolean(), buf.readVarInt(), buf.readVarInt())),
                readList(buf, () -> new RecentEntry(buf.readUtf(), buf.readVarInt())),
                readList(buf, () -> new RecentEntry(buf.readUtf(), buf.readVarInt())),
                readList(buf, () -> new NetworkInfo(buf.readUtf(), buf.readUtf())),
                buf.readUtf());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
