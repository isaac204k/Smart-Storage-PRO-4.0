package com.smartstorage.client;

import com.smartstorage.network.SnapshotPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Filtrado y ordenación de la lista que se muestra. */
public final class ItemList {
    public static final String ALL = "todos";
    public static final String FAVORITES = "favoritos";
    public static final String LOW = "bajo";
    public static final String CUSTOM = "filtro:";

    private static final Set<String> UNOBTAINABLE = Set.of("air", "barrier", "light", "command_block",
            "chain_command_block", "repeating_command_block", "command_block_minecart", "structure_block",
            "structure_void", "jigsaw", "debug_stick", "knowledge_book", "test_block", "test_instance_block");

    /** key = -1 para objetos del registro sin existencias. */
    public record Row(int key, ItemStack stack, long count, List<SnapshotPayload.Location> locations,
                      String id, String name, String search, Category category) {}

    private List<Row> stored = new ArrayList<>();
    private List<Row> registry;
    private final Map<String, Long> totals = new HashMap<>();

    private static Row row(int key, ItemStack stack, long count, List<SnapshotPayload.Location> locations) {
        String id = ItemNames.id(stack);
        String name = ItemNames.of(stack);
        return new Row(key, stack, count, locations, id, name, ItemNames.normalize(name), Category.of(stack));
    }

    public void setStored(List<SnapshotPayload.Entry> entries) {
        stored = new ArrayList<>();
        totals.clear();
        for (SnapshotPayload.Entry e : entries) {
            Row row = row(e.key(), e.stack(), e.count(), e.locations());
            stored.add(row);
            totals.merge(row.id(), e.count(), Long::sum);
        }
    }

    /** Todos los objetos del registro del juego, incluidos los de otros mods. */
    private List<Row> registry() {
        if (registry == null) {
            registry = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack stack = new ItemStack(item);
                if (stack.isEmpty()) continue;
                String id = ItemNames.id(stack);
                if (UNOBTAINABLE.contains(id.substring(id.indexOf(':') + 1))) continue;
                registry.add(row(-1, stack, 0, List.of()));
            }
        }
        return registry;
    }

    public long total(String id) {
        return totals.getOrDefault(id, 0L);
    }

    public boolean isLow(String id) {
        Integer min = ClientConfig.get().minimums.get(id);
        return min != null && total(id) < min;
    }

    public int lowCount() {
        ClientConfig c = ClientConfig.get();
        return (int) c.minimums.keySet().stream().filter(id -> !c.excluded.contains(id) && isLow(id)).count();
    }

    private boolean matchesCategory(Row row, String category) {
        ClientConfig c = ClientConfig.get();
        if (category.equals(ALL)) return true;
        if (category.equals(FAVORITES)) return c.favorites.contains(row.id());
        if (category.equals(LOW)) return isLow(row.id());
        if (category.startsWith(CUSTOM)) {
            for (ClientConfig.Filter f : c.filters) {
                if (!f.name().equals(category.substring(CUSTOM.length()))) continue;
                for (String raw : f.terms().split(",")) {
                    String term = ItemNames.normalize(raw);
                    if (term.isEmpty()) continue;
                    if (term.startsWith("@") ? row.id().startsWith(term.substring(1) + ":")
                            : row.search().contains(term) || row.id().contains(term)) return true;
                }
            }
            return false;
        }
        return row.category().name().equals(category);
    }

    private boolean matchesQuery(Row row, String query) {
        if (query.isEmpty()) return true;
        ClientConfig c = ClientConfig.get();
        String path = row.id().substring(row.id().indexOf(':') + 1);
        if (c.startsWith) return row.search().startsWith(query) || c.searchIds && path.startsWith(query);
        return row.search().contains(query) || c.searchIds && row.id().contains(query);
    }

    public long countIn(String category) {
        ClientConfig c = ClientConfig.get();
        return stored.stream().filter(r -> !c.excluded.contains(r.id()) && matchesCategory(r, category)).count();
    }

    public List<Row> view(String query, String category, int container) {
        ClientConfig c = ClientConfig.get();
        String q = ItemNames.normalize(query);
        List<Row> out = new ArrayList<>();
        for (Row row : stored) {
            if (c.excluded.contains(row.id()) || !matchesCategory(row, category) || !matchesQuery(row, q)) continue;
            if (container >= 0 && row.locations().stream().noneMatch(l -> l.container() == container)) continue;
            out.add(row);
        }
        boolean withMissing = container < 0 && (c.alwaysCatalog || c.searchCatalog && !q.isEmpty()
                || category.equals(LOW) || category.equals(FAVORITES));
        if (withMissing) {
            for (Row row : registry()) {
                if (totals.containsKey(row.id()) || c.excluded.contains(row.id())) continue;
                if (matchesCategory(row, category) && matchesQuery(row, q)) out.add(row);
            }
        }
        Collator collator = Collator.getInstance(Locale.forLanguageTag("es-ES"));
        Comparator<Row> order = switch (c.sort) {
            case NAME -> (a, b) -> collator.compare(a.name(), b.name());
            case COUNT -> Comparator.comparingLong(Row::count);
            case CATEGORY -> Comparator.comparing(Row::category);
            case ID -> Comparator.comparing(Row::id);
        };
        if (c.descending) order = order.reversed();
        // Las existencias siempre antes que los objetos sin stock.
        Comparator<Row> full = Comparator.<Row, Boolean>comparing(r -> r.count() == 0)
                .thenComparing(order).thenComparing(Row::name);
        out.sort(full);
        return out;
    }

    public Row find(int key, String id) {
        for (Row r : stored) {
            if (r.key() == key && r.id().equals(id)) return r;
        }
        for (Row r : stored) {
            if (r.id().equals(id)) return r;
        }
        for (Row r : registry()) {
            if (r.id().equals(id)) return r;
        }
        return null;
    }
}
