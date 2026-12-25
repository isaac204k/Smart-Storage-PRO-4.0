package com.smartstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.smartstorage.SmartStorageMod;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Todas las redes del mundo. Minecraft lo guarda junto con la partida. */
public final class NetworkSavedData extends SavedData {
    private record TerminalBinding(ContainerRef terminal, UUID network) {
        static final Codec<TerminalBinding> CODEC = RecordCodecBuilder.create(i -> i.group(
                ContainerRef.CODEC.fieldOf("terminal").forGetter(TerminalBinding::terminal),
                UUIDUtil.STRING_CODEC.fieldOf("network").forGetter(TerminalBinding::network)
        ).apply(i, TerminalBinding::new));
    }

    private record LinkerSelection(UUID player, UUID network) {
        static final Codec<LinkerSelection> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.STRING_CODEC.fieldOf("player").forGetter(LinkerSelection::player),
                UUIDUtil.STRING_CODEC.fieldOf("network").forGetter(LinkerSelection::network)
        ).apply(i, LinkerSelection::new));
    }

    public final Map<UUID, StorageNetwork> networks = new LinkedHashMap<>();
    public final Map<ContainerRef, UUID> terminals = new LinkedHashMap<>();
    public final Map<UUID, UUID> linkerSelections = new LinkedHashMap<>();

    public static final Codec<NetworkSavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            StorageNetwork.CODEC.listOf().fieldOf("networks").forGetter(d -> List.copyOf(d.networks.values())),
            TerminalBinding.CODEC.listOf().fieldOf("terminals").forGetter(NetworkSavedData::terminalList),
            LinkerSelection.CODEC.listOf().fieldOf("linkers").forGetter(NetworkSavedData::linkerList)
    ).apply(i, NetworkSavedData::load));

    private static final SavedDataType<NetworkSavedData> TYPE = new SavedDataType<>(
            SmartStorageMod.id("networks"), NetworkSavedData::new, CODEC, null);

    private List<TerminalBinding> terminalList() {
        List<TerminalBinding> list = new ArrayList<>();
        terminals.forEach((pos, id) -> list.add(new TerminalBinding(pos, id)));
        return list;
    }

    private List<LinkerSelection> linkerList() {
        List<LinkerSelection> list = new ArrayList<>();
        linkerSelections.forEach((player, id) -> list.add(new LinkerSelection(player, id)));
        return list;
    }

    private static NetworkSavedData load(List<StorageNetwork> networks, List<TerminalBinding> terminals,
                                         List<LinkerSelection> linkers) {
        NetworkSavedData data = new NetworkSavedData();
        networks.forEach(n -> data.networks.put(n.id, n));
        terminals.forEach(t -> data.terminals.put(t.terminal(), t.network()));
        linkers.forEach(l -> data.linkerSelections.put(l.player(), l.network()));
        return data;
    }

    public static NetworkSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public StorageNetwork networkAt(ContainerRef terminal) {
        UUID id = terminals.get(terminal);
        return id == null ? null : networks.get(id);
    }

    public StorageNetwork networkContaining(ContainerRef ref) {
        for (StorageNetwork n : networks.values()) {
            if (n.containers.contains(ref)) return n;
        }
        return null;
    }
}
