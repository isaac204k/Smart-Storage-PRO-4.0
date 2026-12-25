package com.smartstorage.client.ui;

import com.smartstorage.client.Category;
import com.smartstorage.client.ClientConfig;
import com.smartstorage.client.ItemList;
import com.smartstorage.network.Action;
import com.smartstorage.network.SnapshotPayload;

import java.util.List;

final class SettingsView {
    private enum Tab {
        GENERAL("General"), SEARCH("Búsqueda y orden"), CATEGORIES("Categorías"), FILTERS("Filtros"), NETWORK("Red");
        final String label;
        Tab(String label) { this.label = label; }
    }

    private final TerminalScreen screen;
    private final Ui ui;
    final Scroll scroll = new Scroll();
    private Tab tab = Tab.GENERAL;
    private boolean confirmDelete;

    SettingsView(TerminalScreen screen) {
        this.screen = screen;
        this.ui = screen.ui;
    }

    void draw() {
        int x = 6;
        for (Tab t : Tab.values()) {
            int w = ui.font.width(t.label) + 14;
            ui.button(x, 20, w, 14, t.label, tab == t, () -> {
                tab = t;
                confirmDelete = false;
                scroll.reset();
                screen.setFocused(null);
            });
            x += w + 2;
        }
        ui.box(6, 38, 408, 178, Ui.PANEL, Ui.BORDER);
        ClientConfig c = ClientConfig.get();
        switch (tab) {
            case GENERAL -> general(c);
            case SEARCH -> search(c);
            case CATEGORIES -> categories(c);
            case FILTERS -> filters(c);
            case NETWORK -> network();
        }
    }

    private void general(ClientConfig c) {
        ui.text("Escala de la interfaz: " + Math.round(c.scale * 100) + " %", 16, 50, Ui.TEXT);
        ui.button(200, 47, 20, 14, "-", false, () -> c.scale = Math.max(0.6F, c.scale - 0.1F));
        ui.button(224, 47, 20, 14, "+", false, () -> c.scale = Math.min(1.5F, c.scale + 0.1F));
        ui.text("La escala se limita para que el panel quepa en la ventana.", 16, 66, Ui.MUTED);
        ui.toggle(16, 82, 180, "Efectos de sonido", c.sounds, () -> c.sounds = !c.sounds);
        ui.toggle(16, 100, 180, "Enfocar búsqueda al abrir", c.focusSearch, () -> c.focusSearch = !c.focusSearch);
    }

    private void search(ClientConfig c) {
        ui.button(16, 46, 190, 14, "Coincidencia: " + (c.startsWith ? "Empieza por" : "Contiene"), false,
                () -> c.startsWith = !c.startsWith);
        ui.toggle(16, 64, 190, "Buscar también por ID", c.searchIds, () -> c.searchIds = !c.searchIds);
        ui.toggle(16, 82, 190, "Buscar en todo el juego", c.searchCatalog, () -> c.searchCatalog = !c.searchCatalog);
        ui.toggle(16, 100, 190, "Mostrar catálogo completo", c.alwaysCatalog, () -> c.alwaysCatalog = !c.alwaysCatalog);
        ui.toggle(16, 118, 190, "Guardar historial", c.keepHistory, () -> c.keepHistory = !c.keepHistory);
        ui.button(16, 136, 190, 14, "Borrar historial", false, () -> c.history.clear());
        ui.button(214, 46, 190, 14, "Ordenar por: " + c.sort.label, false, () -> c.sort =
                ClientConfig.SortMode.values()[(c.sort.ordinal() + 1) % ClientConfig.SortMode.values().length]);
        ui.button(214, 64, 190, 14, "Sentido: " + (c.descending ? "Descendente" : "Ascendente"), false,
                () -> c.descending = !c.descending);
    }

    private void categories(ClientConfig c) {
        ui.toggle(16, 46, 190, "Mostrar contadores", c.categoryCounts, () -> c.categoryCounts = !c.categoryCounts);
        Category[] all = Category.values();
        for (int i = 0; i < all.length; i++) {
            String key = all[i].name();
            boolean visible = !c.hiddenCategories.contains(key);
            ui.toggle(16 + (i % 2) * 198, 66 + (i / 2) * 18, 190, all[i].label, visible, () -> {
                if (!c.hiddenCategories.remove(key)) c.hiddenCategories.add(key);
            });
        }
    }

    private void filters(ClientConfig c) {
        ui.text("Filtro personalizado (términos separados por comas):", 16, 46, Ui.MUTED);
        screen.drawField(screen.filterName, 12, 60, 110);
        screen.drawField(screen.filterTerms, 126, 60, 210);
        ui.button(340, 61, 68, 14, "Añadir", false, () -> {
            String name = screen.filterName.getValue().strip();
            String terms = screen.filterTerms.getValue().strip();
            if (name.isEmpty() || terms.isEmpty()) return;
            c.filters.removeIf(f -> f.name().equals(name));
            c.filters.add(new ClientConfig.Filter(name, terms));
            screen.filterName.setValue("");
            screen.filterTerms.setValue("");
        });
        List<ClientConfig.Filter> filters = c.filters;
        List<String> excluded = List.copyOf(c.excluded);
        int rows = filters.size() + excluded.size() + 1;
        int offset = scroll.update(rows * 15, 132);
        ui.g.enableScissor(7, 80, 413, 214);
        for (int i = 0; i < rows; i++) {
            int y = 81 + i * 15 - offset;
            boolean visible = y >= 80 && y + 13 <= 214;
            if (i < filters.size()) {
                ClientConfig.Filter f = filters.get(i);
                ui.clipped("◆ " + f.name() + ": " + f.terms(), 16, y + 3, 320, Ui.TEXT);
                if (visible) ui.button(340, y, 68, 13, "Eliminar", false, () -> c.filters.remove(f));
            } else if (i == filters.size()) {
                ui.text("Objetos excluidos: " + excluded.size(), 16, y + 3, Ui.ACCENT);
                if (visible && !excluded.isEmpty()) {
                    ui.button(300, y, 108, 13, "Restaurar todos", false, () -> c.excluded.clear());
                }
            } else {
                String id = excluded.get(i - filters.size() - 1);
                ItemList.Row row = screen.items.find(-1, id);
                ui.clipped(row == null ? id : row.name(), 24, y + 3, 310, Ui.TEXT);
                if (visible) ui.button(340, y, 68, 13, "Restaurar", false, () -> c.excluded.remove(id));
            }
        }
        ui.g.disableScissor();
    }

    private void network() {
        SnapshotPayload s = screen.snapshot;
        ui.text("Red de almacenamiento: " + s.networkName(), 16, 46, Ui.ACCENT);
        if (!s.canManage()) {
            ui.text("Solo el propietario puede configurar esta red.", 16, 64, Ui.MUTED);
            return;
        }
        screen.drawField(screen.networkName, 12, 60, 200);
        ui.button(216, 61, 90, 14, "Renombrar", false,
                () -> screen.send(Action.RENAME, 0, 0, screen.networkName.getValue()));
        ui.button(310, 61, 98, 14, "Crear red nueva", false, () -> {
            String name = screen.networkName.getValue();
            screen.send(Action.CREATE_NETWORK, 0, 0, name.equals(s.networkName()) ? "" : name);
        });
        ui.toggle(16, 82, 190, "Red pública (multijugador)", s.publicAccess(), () -> screen.send(Action.TOGGLE_PUBLIC));
        ui.toggle(214, 82, 190, "Organizar al guardar", s.autoSort(), () -> screen.send(Action.TOGGLE_AUTOSORT));
        ui.button(16, 100, 190, 14, confirmDelete ? "Pulsa otra vez para eliminar" : "Eliminar esta red",
                confirmDelete, () -> {
                    if (confirmDelete) screen.send(Action.DELETE_NETWORK);
                    confirmDelete = !confirmDelete;
                });
        ui.text("Tus redes (clic para asignarla a este terminal):", 16, 120, Ui.MUTED);
        List<SnapshotPayload.NetworkInfo> list = s.networks();
        int offset = scroll.update(list.size() * 15, 82);
        ui.g.enableScissor(7, 131, 413, 214);
        for (int i = 0; i < list.size(); i++) {
            SnapshotPayload.NetworkInfo n = list.get(i);
            int y = 132 + i * 15 - offset;
            if (y < 131 || y + 13 > 214) continue;
            ui.button(16, y, 392, 13, n.name(), n.id().equals(s.networkId()),
                    () -> screen.send(Action.SELECT_NETWORK, 0, 0, n.id()));
        }
        ui.g.disableScissor();
    }
}
