package com.smartstorage.client.ui;

import com.smartstorage.client.Category;
import com.smartstorage.client.ClientConfig;
import com.smartstorage.client.ItemList;
import com.smartstorage.client.ItemNames;
import com.smartstorage.network.Action;
import com.smartstorage.network.SnapshotPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Categorías, lista de objetos, panel de acciones y barra de herramientas. */
final class ItemsView {
    private static final int TOP = 38;
    private static final int HEIGHT = 160;
    private static final int ROW = 18;

    private final TerminalScreen screen;
    private final Ui ui;
    private final Scroll list = new Scroll();
    private final Scroll categories = new Scroll();
    private List<ItemList.Row> rows;
    private int selectedKey = -1;
    private String selectedId;
    String category = ItemList.ALL;
    int container = -1;

    ItemsView(TerminalScreen screen) {
        this.screen = screen;
        this.ui = screen.ui;
    }

    void dirty() {
        rows = null;
    }

    void queryChanged() {
        dirty();
        list.reset();
    }

    void select(int key, String id) {
        selectedKey = key;
        selectedId = id;
    }

    void wheel(double x, double amount) {
        (x < 92 ? categories : list).wheel(amount);
    }

    void draw() {
        if (rows == null) rows = screen.items.view(screen.search.getValue(), category, container);
        screen.drawField(screen.search, 6, 19, 378);
        int low = screen.items.lowCount();
        ui.button(388, 20, 26, 14, "⚠" + low, category.equals(ItemList.LOW), () -> choose(ItemList.LOW));
        if (ui.over(388, 20, 26, 14)) ui.tooltip = List.of(Component.literal("Objetos con pocas existencias: " + low));
        drawCategories();
        drawList();
        drawDetail();
        drawToolbar();
    }

    private void choose(String id) {
        category = id;
        container = -1;
        queryChanged();
    }

    private void drawCategories() {
        ClientConfig c = ClientConfig.get();
        List<String[]> entries = new ArrayList<>();
        entries.add(new String[]{ItemList.ALL, "Todos"});
        entries.add(new String[]{ItemList.FAVORITES, "★ Favoritos"});
        entries.add(new String[]{ItemList.LOW, "⚠ Bajo stock"});
        for (Category cat : Category.values()) {
            if (!c.hiddenCategories.contains(cat.name())) entries.add(new String[]{cat.name(), cat.label});
        }
        for (ClientConfig.Filter f : c.filters) entries.add(new String[]{ItemList.CUSTOM + f.name(), "◆ " + f.name()});

        ui.box(6, TOP, 84, HEIGHT, Ui.PANEL, Ui.BORDER);
        int offset = categories.update(entries.size() * 11 + 2, HEIGHT - 2);
        ui.g.enableScissor(7, TOP + 1, 89, TOP + HEIGHT - 1);
        for (int i = 0; i < entries.size(); i++) {
            String id = entries.get(i)[0];
            int y = TOP + 2 + i * 11 - offset;
            if (y + 11 < TOP || y > TOP + HEIGHT) continue;
            boolean inside = ui.over(6, TOP, 84, HEIGHT) && ui.over(7, y, 82, 11);
            if (category.equals(id)) ui.rect(7, y, 82, 11, Ui.ACCENT_DARK);
            else if (inside) ui.rect(7, y, 82, 11, Ui.HOVER);
            String count = c.categoryCounts ? String.valueOf(screen.items.countIn(id)) : "";
            ui.clipped(entries.get(i)[1], 10, y + 2, 72 - ui.font.width(count), Ui.TEXT);
            ui.text(count, 87 - ui.font.width(count), y + 2, Ui.MUTED);
            int from = Math.max(y, TOP);
            int to = Math.min(y + 11, TOP + HEIGHT);
            if (to > from) ui.click(7, from, 82, to - from, () -> choose(id));
        }
        ui.g.disableScissor();
    }

    private void drawList() {
        ClientConfig c = ClientConfig.get();
        ui.box(94, TOP, 202, HEIGHT, Ui.PANEL, Ui.BORDER);
        int top = TOP + 1;
        if (container >= 0) {
            ui.button(96, TOP + 2, 198, 12, "Viendo un solo cofre — ver todos", true, () -> choose(category));
            top = TOP + 16;
        }
        int height = TOP + HEIGHT - 1 - top;
        int offset = list.update(rows.size() * ROW, height);
        if (rows.isEmpty()) {
            ui.text("Sin resultados", 160, top + 30, Ui.MUTED);
            if (screen.snapshot.containers().isEmpty()) {
                ui.text("Conecta cofres en la pestaña Cofres", 102, top + 44, Ui.MUTED);
            }
        }
        ui.g.enableScissor(95, top, 295, top + height);
        for (int i = offset / ROW; i < rows.size() && i * ROW - offset < height; i++) {
            ItemList.Row row = rows.get(i);
            int y = top + i * ROW - offset;
            boolean inside = ui.over(95, top, 200, height) && ui.over(95, y, 200, ROW);
            boolean selected = row.id().equals(selectedId) && row.key() == selectedKey;
            if (selected) ui.rect(95, y, 200, ROW, Ui.ACCENT_DARK);
            else if (inside) ui.rect(95, y, 200, ROW, Ui.HOVER);
            ui.item(row.stack(), 98, y + 1);
            boolean low = screen.items.isLow(row.id());
            String qty = String.valueOf(row.count());
            int star = c.favorites.contains(row.id()) ? 10 : 0;
            ui.clipped(row.name(), 118, y + 5, 164 - ui.font.width(qty) - star, row.count() == 0 ? Ui.MUTED : Ui.TEXT);
            ui.text(qty, 291 - ui.font.width(qty), y + 5, low ? Ui.WARN : Ui.ACCENT);
            if (star > 0) ui.text("★", 281 - ui.font.width(qty), y + 5, Ui.WARN);
            if (inside && ui.mx < 116) {
                List<Component> tip = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), row.stack()));
                if (!tip.isEmpty()) tip.set(0, Component.literal(row.name()));
                ui.tooltip = tip;
            }
            int from = Math.max(y, top);
            int to = Math.min(y + ROW, top + height);
            if (to > from) {
                ui.click(95, from, 200, to - from, () -> {
                    select(row.key(), row.id());
                    c.remember(screen.search.getValue());
                });
            }
        }
        ui.g.disableScissor();
    }

    private void drawDetail() {
        ui.box(300, TOP, 114, HEIGHT, Ui.PANEL, Ui.BORDER);
        ItemList.Row row = selectedId == null ? null : screen.items.find(selectedKey, selectedId);
        if (row == null) {
            ui.text("Selecciona un", 322, 100, Ui.MUTED);
            ui.text("objeto", 340, 112, Ui.MUTED);
            return;
        }
        selectedKey = row.key();
        ClientConfig c = ClientConfig.get();
        String id = row.id();
        ui.item(row.stack(), 349, TOP + 3);
        ui.clipped(row.name(), 304, TOP + 22, 106, Ui.TEXT);
        ui.clipped("Cantidad: " + screen.items.total(id), 304, TOP + 32, 106,
                screen.items.isLow(id) ? Ui.WARN : Ui.ACCENT);
        if (ui.over(300, TOP, 114, 42)) ui.tooltip = locations(row);

        boolean available = row.key() >= 0 && row.count() > 0;
        int y = TOP + 42;
        ui.button(304, y, 52, 14, "Retirar 1", false, () -> act(Action.WITHDRAW_ONE, row, available));
        ui.button(358, y, 52, 14, "Guardar", false, () -> depositType(row));
        ui.button(304, y + 16, 106, 14, "Retirar pila", false, () -> act(Action.WITHDRAW_STACK, row, available));
        ui.button(304, y + 32, 106, 14, "Retirar todo", false, () -> act(Action.WITHDRAW_ALL, row, available));
        ui.button(304, y + 48, 106, 14, "Localizar", false, () -> {
            if (available) {
                screen.send(Action.LOCATE, row.key(), 0, "");
                screen.onClose();
            }
        });
        boolean favorite = c.favorites.contains(id);
        ui.button(304, y + 64, 106, 14, favorite ? "★ Favorito" : "☆ Favorito", favorite, () -> {
            if (!c.favorites.remove(id)) c.favorites.add(id);
            dirty();
        });
        ui.button(304, y + 80, 106, 14, "Excluir de la lista", false, () -> {
            c.excluded.add(id);
            selectedId = null;
            dirty();
        });
        int min = c.minimums.getOrDefault(id, 0);
        ui.text("Stock mínimo:", 304, y + 96, Ui.MUTED);
        ui.button(304, y + 105, 20, 12, "-", false, () -> setMinimum(id, min - 16));
        String label = min == 0 ? "No" : String.valueOf(min);
        ui.text(label, 357 - ui.font.width(label) / 2, y + 107, Ui.TEXT);
        ui.button(390, y + 105, 20, 12, "+", false, () -> setMinimum(id, min + 16));
    }

    private List<Component> locations(ItemList.Row row) {
        List<Component> tip = new ArrayList<>();
        tip.add(Component.literal(row.name()));
        if (row.locations().isEmpty()) tip.add(Component.literal("Sin existencias en la red"));
        for (SnapshotPayload.Location l : row.locations().subList(0, Math.min(8, row.locations().size()))) {
            SnapshotPayload.ContainerInfo info = screen.snapshot.containers().get(l.container());
            tip.add(Component.literal(l.count() + " en " + info.pos().getX() + " " + info.pos().getY() + " "
                    + info.pos().getZ()));
        }
        return tip;
    }

    private void act(Action action, ItemList.Row row, boolean available) {
        if (available) screen.send(action, row.key(), 0, "");
    }

    /** Guarda desde el inventario todas las pilas del objeto seleccionado. */
    private void depositType(ItemList.Row row) {
        if (row.key() >= 0) {
            screen.send(Action.DEPOSIT_TYPE, row.key(), 0, "");
            return;
        }
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        for (int slot = 0; slot < 36; slot++) {
            var stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && ItemNames.id(stack).equals(row.id())) {
                screen.send(Action.DEPOSIT_SLOT, 0, slot, "");
            }
        }
    }

    private void setMinimum(String id, int value) {
        ClientConfig c = ClientConfig.get();
        if (value <= 0) c.minimums.remove(id);
        else c.minimums.put(id, Math.min(value, 100_000));
        dirty();
    }

    private void drawToolbar() {
        ClientConfig c = ClientConfig.get();
        ui.button(6, 202, 92, 14, "Ordenar: " + c.sort.label, false, () -> {
            c.sort = ClientConfig.SortMode.values()[(c.sort.ordinal() + 1) % ClientConfig.SortMode.values().length];
            dirty();
        });
        ui.button(100, 202, 16, 14, c.descending ? "▼" : "▲", false, () -> {
            c.descending = !c.descending;
            dirty();
        });
        ui.button(120, 202, 96, 14, "Organizar cofres", false, () -> screen.send(Action.ORGANIZE));
        ui.button(218, 202, 96, 14, "Guardar iguales", false, () -> screen.send(Action.DEPOSIT_MATCHING));
        ui.button(316, 202, 98, 14, "Guardar todo", false, () -> screen.send(Action.DEPOSIT_ALL));
    }

    void drawHistory() {
        ClientConfig c = ClientConfig.get();
        if (!screen.search.isFocused() || !screen.search.getValue().isEmpty() || c.history.isEmpty()) return;
        int h = (c.history.size() + 1) * 12 + 2;
        ui.box(6, 35, 150, h, Ui.RAISED, Ui.ACCENT);
        ui.click(6, 35, 150, h, () -> { });
        for (int i = 0; i < c.history.size(); i++) {
            String q = c.history.get(i);
            int y = 36 + i * 12;
            if (ui.over(7, y, 148, 12)) ui.rect(7, y, 148, 12, Ui.HOVER);
            ui.clipped(q, 11, y + 2, 140, Ui.TEXT);
            ui.click(7, y, 148, 12, () -> screen.search.setValue(q));
        }
        int y = 36 + c.history.size() * 12;
        ui.text("Borrar historial", 11, y + 2, Ui.MUTED);
        ui.click(7, y, 148, 12, () -> c.history.clear());
    }
}
