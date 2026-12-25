package com.smartstorage.storage;

import com.smartstorage.network.Action;
import com.smartstorage.network.ActionPayload;
import com.smartstorage.network.SnapshotPayload;
import com.smartstorage.registry.ModContent;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** Lógica de las redes. Todo se ejecuta y se valida en el servidor. */
public final class NetworkService {
    private static final int NEARBY_RADIUS = 8;
    private static final int PLAYER_SLOTS = 36;
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private record Resolved(ContainerRef ref, ContainerAdapter.Located located, boolean loaded) {}

    public static void forget(UUID player) {
        SESSIONS.remove(player);
    }

    private static boolean isOperator(ServerPlayer player) {
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private static boolean canManage(ServerPlayer player, StorageNetwork n) {
        return n.owner.equals(player.getUUID()) || isOperator(player);
    }

    private static boolean canAccess(ServerPlayer player, StorageNetwork n) {
        return n.publicAccess || canManage(player, n);
    }

    private static StorageNetwork create(NetworkSavedData data, ServerPlayer player, String name) {
        String clean = name.strip();
        if (clean.isEmpty()) clean = "Red de " + player.getName().getString();
        if (clean.length() > 32) clean = clean.substring(0, 32);
        StorageNetwork n = new StorageNetwork(UUID.randomUUID(), clean, player.getUUID(), false, false,
                List.of(), List.of(), List.of());
        data.networks.put(n.id, n);
        data.setDirty();
        return n;
    }

    private static StorageNetwork getOrCreate(NetworkSavedData data, ServerPlayer player, ContainerRef terminal) {
        StorageNetwork n = data.networkAt(terminal);
        if (n == null) {
            n = create(data, player, "");
            data.terminals.put(terminal, n.id);
            data.setDirty();
        }
        return n;
    }

    public static void open(ServerPlayer player, BlockPos terminal) {
        if (!ServerPlayNetworking.canSend(player, SnapshotPayload.TYPE)) return;
        ServerLevel level = player.level();
        NetworkSavedData data = NetworkSavedData.get(level.getServer());
        StorageNetwork n = getOrCreate(data, player, ContainerRef.of(level, terminal));
        if (!canAccess(player, n)) {
            player.sendOverlayMessage(Component.literal("Esta red de almacenamiento es privada."));
            return;
        }
        data.linkerSelections.put(player.getUUID(), n.id);
        data.setDirty();
        SESSIONS.put(player.getUUID(), new Session());
        send(player, data, n, terminal, true, "");
    }

    // ---------------------------------------------------------------- acciones

    public static void handle(ServerPlayer player, ActionPayload p) {
        Session session = SESSIONS.get(player.getUUID());
        BlockPos pos = p.terminal();
        ServerLevel level = player.level();
        if (session == null || player.isSpectator() || !player.isAlive()
                || player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64.0
                || !level.isLoaded(pos) || !level.getBlockState(pos).is(ModContent.TERMINAL)) {
            return;
        }
        NetworkSavedData data = NetworkSavedData.get(level.getServer());
        ContainerRef terminal = ContainerRef.of(level, pos);
        StorageNetwork n = data.networkAt(terminal);
        if (n == null || !canAccess(player, n)) return;

        String message = "";
        switch (p.action()) {
            case REFRESH -> { }
            case WITHDRAW_ONE, WITHDRAW_STACK, WITHDRAW_ALL ->
                    message = withdraw(player, data, n, session.prototype(p.key()), p.action());
            case DEPOSIT_SLOT, DEPOSIT_TYPE, DEPOSIT_MATCHING, DEPOSIT_ALL ->
                    message = deposit(player, data, n, session, p);
            case ORGANIZE -> message = organize(stores(resolve(level.getServer(), data, n)))
                    ? "Cofres organizados." : "No se pudo organizar sin riesgo; no se ha movido nada.";
            case LOCATE -> locate(player, data, n, session.prototype(p.key()));
            default -> {
                if (!canManage(player, n)) {
                    message = "Solo el propietario puede configurar esta red.";
                } else {
                    message = manage(player, data, n, terminal, p);
                    n = getOrCreate(data, player, terminal);
                    data.linkerSelections.put(player.getUUID(), n.id);
                    data.setDirty();
                }
            }
        }
        send(player, data, n, pos, false, message);
    }

    private static String manage(ServerPlayer player, NetworkSavedData data, StorageNetwork n,
                                 ContainerRef terminal, ActionPayload p) {
        String result = "";
        switch (p.action()) {
            case ADD_NEARBY -> result = addNearby(player, data, n, p.terminal());
            case REMOVE_CONTAINER -> {
                ContainerRef ref = new ContainerRef(p.text(), BlockPos.of(p.value()));
                ServerLevel level = level(player.level().getServer(), ref.dimension());
                n.containers.remove(ref);
                if (level != null && level.isLoaded(ref.pos())) {
                    BlockState state = level.getBlockState(ref.pos());
                    ContainerAdapter adapter = ContainerAdapters.find(state);
                    ContainerAdapter.Located found = adapter == null ? null : adapter.locate(level, ref.pos());
                    if (found != null) found.parts().forEach(part -> n.containers.remove(ContainerRef.of(level, part)));
                }
                result = "Cofre desconectado.";
            }
            case CREATE_NETWORK -> {
                data.terminals.put(terminal, create(data, player, p.text()).id);
                result = "Nueva red creada.";
            }
            case SELECT_NETWORK -> {
                for (StorageNetwork other : data.networks.values()) {
                    if (other.id.toString().equals(p.text()) && canManage(player, other)) {
                        data.terminals.put(terminal, other.id);
                        result = "Red cambiada.";
                    }
                }
            }
            case RENAME -> {
                String name = p.text().strip();
                if (!name.isEmpty()) {
                    n.name = name.substring(0, Math.min(32, name.length()));
                    result = "Nombre actualizado.";
                }
            }
            case DELETE_NETWORK -> {
                data.networks.remove(n.id);
                data.terminals.values().removeIf(n.id::equals);
                data.linkerSelections.values().removeIf(n.id::equals);
                for (StorageNetwork other : data.networks.values()) {
                    if (other.owner.equals(player.getUUID())) {
                        data.terminals.put(terminal, other.id);
                        break;
                    }
                }
                result = "Red eliminada. Los cofres conservan sus objetos.";
            }
            case TOGGLE_PUBLIC -> n.publicAccess = !n.publicAccess;
            case TOGGLE_AUTOSORT -> n.autoSort = !n.autoSort;
            default -> { }
        }
        data.setDirty();
        return result;
    }

    private static List<ContainerStore> playerStore(ServerPlayer player) {
        return List.of(new ContainerStore(player.getInventory(), PLAYER_SLOTS));
    }

    private static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static String withdraw(ServerPlayer player, NetworkSavedData data, StorageNetwork n,
                                   ItemStack wanted, Action action) {
        if (wanted.isEmpty()) return "Ese objeto ya no está disponible.";
        long max = action == Action.WITHDRAW_ONE ? 1
                : action == Action.WITHDRAW_STACK ? wanted.getMaxStackSize() : Long.MAX_VALUE;
        long moved = ContainerStore.ENGINE.moveMatching(stores(resolve(player.level().getServer(), data, n)),
                s -> ItemStack.isSameItemSameComponents(s, wanted), playerStore(player), max);
        if (moved == 0) return "No hay espacio en tu inventario o no quedan existencias.";
        StorageNetwork.remember(n.withdrawn, itemId(wanted), (int) Math.min(moved, Integer.MAX_VALUE));
        data.setDirty();
        return "Retirados: " + moved;
    }

    private static String deposit(ServerPlayer player, NetworkSavedData data, StorageNetwork n,
                                  Session session, ActionPayload p) {
        List<ContainerStore> chests = stores(resolve(player.level().getServer(), data, n));
        if (chests.isEmpty()) return "Conecta al menos un cofre.";
        ContainerStore inventory = playerStore(player).get(0);

        int first = 0;
        int last = PLAYER_SLOTS;
        Predicate<ItemStack> match = s -> true;
        switch (p.action()) {
            case DEPOSIT_SLOT -> {
                if (p.value() < 0 || p.value() >= PLAYER_SLOTS) return "";
                first = (int) p.value();
                last = first + 1;
            }
            case DEPOSIT_TYPE -> {
                ItemStack wanted = session.prototype(p.key());
                match = s -> ItemStack.isSameItemSameComponents(s, wanted);
            }
            case DEPOSIT_MATCHING -> {
                List<ItemStack> present = new ArrayList<>();
                for (ContainerStore chest : chests) {
                    for (int i = 0; i < chest.size(); i++) {
                        if (!chest.get(i).isEmpty()) present.add(chest.get(i).copy());
                    }
                }
                match = s -> present.stream().anyMatch(o -> ItemStack.isSameItemSameComponents(s, o));
            }
            // "Guardar todo" respeta la barra de acceso rápido (ranuras 0-8).
            case DEPOSIT_ALL -> first = 9;
            default -> { return ""; }
        }

        long moved = 0;
        long left = 0;
        Map<String, Integer> recent = new LinkedHashMap<>();
        for (int i = first; i < last; i++) {
            ItemStack stack = inventory.get(i);
            if (stack.isEmpty() || !match.test(stack)) continue;
            String id = itemId(stack);
            int count = stack.getCount();
            int done = ContainerStore.ENGINE.move(inventory, i, chests, count);
            moved += done;
            left += count - done;
            if (done > 0) recent.merge(id, done, Integer::sum);
        }
        recent.forEach((id, count) -> StorageNetwork.remember(n.deposited, id, count));
        data.setDirty();
        if (n.autoSort && moved > 0) organize(chests);
        if (left > 0) return "Almacenamiento lleno: " + left + " sin guardar.";
        return moved > 0 ? "Guardados: " + moved : "No hay nada que guardar.";
    }

    private static boolean organize(List<ContainerStore> chests) {
        Comparator<ItemStack> order = Comparator
                .<ItemStack>comparingInt(s -> BuiltInRegistries.ITEM.getId(s.getItem()))
                .thenComparing(s -> s.getHoverName().getString())
                .thenComparingInt(ItemStack::getDamageValue);
        return ContainerStore.ENGINE.reorganize(chests, order);
    }

    private static void locate(ServerPlayer player, NetworkSavedData data, StorageNetwork n, ItemStack wanted) {
        if (wanted.isEmpty()) return;
        List<String> found = new ArrayList<>();
        for (Resolved r : resolve(player.level().getServer(), data, n)) {
            if (!r.loaded()) continue;
            ContainerStore store = store(r);
            boolean has = false;
            for (int i = 0; i < store.size() && !has; i++) {
                has = ItemStack.isSameItemSameComponents(store.get(i), wanted);
            }
            if (!has) continue;
            BlockPos at = r.ref().pos();
            boolean here = r.ref().dimension().equals(player.level().dimension().identifier().toString());
            found.add(at.getX() + " " + at.getY() + " " + at.getZ() + (here ? "" : " (otra dimensión)"));
            if (here) {
                for (BlockPos part : r.located().parts()) {
                    player.level().sendParticles(ParticleTypes.END_ROD,
                            part.getX() + 0.5, part.getY() + 1.2, part.getZ() + 0.5, 40, 0.15, 0.7, 0.15, 0.01);
                }
            }
        }
        player.sendOverlayMessage(Component.literal(found.isEmpty()
                ? "No se encontró en los cofres cargados."
                : "Encontrado en: " + String.join(" | ", found.subList(0, Math.min(3, found.size())))));
    }

    // ---------------------------------------------------------------- contenedores

    private static ServerLevel level(MinecraftServer server, String dimension) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.dimension().identifier().toString().equals(dimension)) return level;
        }
        return null;
    }

    /** Contenedores sin repetir (un cofre doble cuenta una vez). Limpia los que ya no existen. */
    private static List<Resolved> resolve(MinecraftServer server, NetworkSavedData data, StorageNetwork n) {
        Map<ContainerRef, Resolved> result = new LinkedHashMap<>();
        List<ContainerRef> stale = new ArrayList<>();
        for (ContainerRef ref : n.containers) {
            ServerLevel level = level(server, ref.dimension());
            if (level == null || !level.isLoaded(ref.pos())) {
                result.put(ref, new Resolved(ref, null, false));
                continue;
            }
            ContainerAdapter adapter = ContainerAdapters.find(level.getBlockState(ref.pos()));
            if (adapter == null) {
                stale.add(ref);
                continue;
            }
            ContainerAdapter.Located found = adapter.locate(level, ref.pos());
            if (found == null) {
                result.put(ref, new Resolved(ref, null, false));
                continue;
            }
            ContainerRef canonical = ContainerRef.of(level, found.canonical());
            result.put(canonical, new Resolved(canonical, found, true));
        }
        if (!stale.isEmpty()) {
            n.containers.removeAll(stale);
            data.setDirty();
        }
        return new ArrayList<>(result.values());
    }

    private static ContainerStore store(Resolved r) {
        return new ContainerStore(r.located().container(), r.located().container().getContainerSize());
    }

    private static List<ContainerStore> stores(List<Resolved> resolved) {
        return resolved.stream().filter(Resolved::loaded).map(NetworkService::store).toList();
    }

    private enum Link { ADDED, ALREADY, TAKEN, DENIED }

    private static Link link(ServerPlayer player, NetworkSavedData data, StorageNetwork n, BlockPos pos) {
        ServerLevel level = player.level();
        ContainerAdapter adapter = ContainerAdapters.find(level.getBlockState(pos));
        ContainerAdapter.Located found = adapter == null ? null : adapter.locate(level, pos);
        if (found == null) return Link.DENIED;
        for (BlockPos part : found.parts()) {
            if (!level.mayInteract(player, part)) return Link.DENIED;
            if (level.getBlockEntity(part) instanceof BaseContainerBlockEntity chest && !chest.canOpen(player)) {
                return Link.DENIED;
            }
            StorageNetwork owner = data.networkContaining(ContainerRef.of(level, part));
            if (owner != null && owner != n) return Link.TAKEN;
        }
        boolean added = false;
        for (BlockPos part : found.parts()) {
            ContainerRef ref = ContainerRef.of(level, part);
            if (!n.containers.contains(ref)) {
                n.containers.add(ref);
                added = true;
            }
        }
        data.setDirty();
        return added ? Link.ADDED : Link.ALREADY;
    }

    private static String addNearby(ServerPlayer player, NetworkSavedData data, StorageNetwork n, BlockPos center) {
        int added = 0;
        int r = NEARBY_RADIUS;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            if (player.level().isLoaded(pos) && link(player, data, n, pos.immutable()) == Link.ADDED) added++;
        }
        return added == 0 ? "No hay cofres nuevos a " + r + " bloques." : "Cofres conectados: " + added;
    }

    /** Vinculador: clic en terminal elige la red; clic en cofre lo conecta o desconecta. */
    public static InteractionResult useLinker(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(ModContent.LINKER) || player.isSpectator()) return InteractionResult.PASS;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        boolean terminal = state.is(ModContent.TERMINAL);
        if (!terminal && ContainerAdapters.find(state) == null) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;

        NetworkSavedData data = NetworkSavedData.get(serverPlayer.level().getServer());
        if (terminal) {
            StorageNetwork n = getOrCreate(data, serverPlayer, ContainerRef.of(level, pos));
            if (!canManage(serverPlayer, n)) return say(serverPlayer, "No puedes modificar esta red.");
            data.linkerSelections.put(player.getUUID(), n.id);
            data.setDirty();
            return say(serverPlayer, "Vinculador asignado a «" + n.name + "».");
        }
        StorageNetwork n = data.networks.get(data.linkerSelections.get(player.getUUID()));
        if (n == null || !canManage(serverPlayer, n)) {
            return say(serverPlayer, "Usa primero el vinculador sobre un terminal.");
        }
        ContainerRef ref = ContainerRef.of(level, pos);
        if (n.containers.contains(ref)) {
            ContainerAdapter.Located found = ContainerAdapters.find(state).locate(serverPlayer.level(), pos);
            if (found != null) found.parts().forEach(p -> n.containers.remove(ContainerRef.of(level, p)));
            data.setDirty();
            return say(serverPlayer, "Cofre desconectado de «" + n.name + "».");
        }
        return say(serverPlayer, switch (link(serverPlayer, data, n, pos)) {
            case ADDED -> "Cofre conectado a «" + n.name + "».";
            case ALREADY -> "El cofre ya estaba conectado.";
            case TAKEN -> "Ese cofre pertenece a otra red.";
            case DENIED -> "No puedes conectar ese cofre.";
        });
    }

    private static InteractionResult say(ServerPlayer player, String text) {
        player.sendOverlayMessage(Component.literal(text));
        return InteractionResult.SUCCESS;
    }

    public static void blockBroken(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        boolean terminal = state.is(ModContent.TERMINAL);
        if (!terminal && !(state.getBlock() instanceof ChestBlock)) return;
        NetworkSavedData data = NetworkSavedData.get(serverLevel.getServer());
        ContainerRef ref = ContainerRef.of(level, pos);
        if (terminal) {
            data.terminals.remove(ref);
        } else {
            StorageNetwork n = data.networkContaining(ref);
            if (n == null) return;
            n.containers.remove(ref);
            // Si era media parte de un cofre doble, la otra mitad sigue conectada.
            if (state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                ContainerRef other = ContainerRef.of(level, pos.relative(ChestBlock.getConnectedDirection(state)));
                if (!n.containers.contains(other)) n.containers.add(other);
            }
        }
        data.setDirty();
    }

    // ---------------------------------------------------------------- sincronización

    private static void send(ServerPlayer player, NetworkSavedData data, StorageNetwork n, BlockPos terminal,
                             boolean open, String message) {
        Session session = SESSIONS.get(player.getUUID());
        Map<Integer, Long> totals = new LinkedHashMap<>();
        Map<Integer, Map<Integer, Long>> locations = new HashMap<>();
        List<SnapshotPayload.ContainerInfo> containers = new ArrayList<>();
        int used = 0;
        int size = 0;
        for (Resolved r : resolve(player.level().getServer(), data, n)) {
            int index = containers.size();
            int chestUsed = 0;
            int chestSize = 0;
            if (r.loaded()) {
                ContainerStore store = store(r);
                chestSize = store.size();
                for (int i = 0; i < chestSize; i++) {
                    ItemStack stack = store.get(i);
                    if (stack.isEmpty()) continue;
                    chestUsed++;
                    int key = session.keyOf(stack);
                    totals.merge(key, (long) stack.getCount(), Long::sum);
                    locations.computeIfAbsent(key, k -> new LinkedHashMap<>())
                            .merge(index, (long) stack.getCount(), Long::sum);
                }
            }
            used += chestUsed;
            size += chestSize;
            containers.add(new SnapshotPayload.ContainerInfo(r.ref().dimension(), r.ref().pos(),
                    r.loaded() && r.located().parts().size() > 1, r.loaded(), chestUsed, chestSize));
        }
        List<SnapshotPayload.Entry> entries = new ArrayList<>();
        totals.forEach((key, count) -> entries.add(new SnapshotPayload.Entry(key, session.prototype(key), count,
                locations.get(key).entrySet().stream()
                        .map(e -> new SnapshotPayload.Location(e.getKey(), e.getValue())).toList())));
        List<SnapshotPayload.NetworkInfo> networks = data.networks.values().stream()
                .filter(other -> canManage(player, other))
                .map(other -> new SnapshotPayload.NetworkInfo(other.id.toString(), other.name)).toList();

        ServerPlayNetworking.send(player, new SnapshotPayload(open, terminal, n.id.toString(), n.name,
                canManage(player, n), n.publicAccess, n.autoSort, used, size, entries, containers,
                List.copyOf(n.deposited), List.copyOf(n.withdrawn), networks, message));
    }
}
