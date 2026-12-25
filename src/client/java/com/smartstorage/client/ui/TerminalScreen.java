package com.smartstorage.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.smartstorage.client.ClientConfig;
import com.smartstorage.client.ItemList;
import com.smartstorage.client.ItemNames;
import com.smartstorage.network.Action;
import com.smartstorage.network.ActionPayload;
import com.smartstorage.network.SnapshotPayload;
import com.smartstorage.registry.ModContent;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public final class TerminalScreen extends Screen {
    static final int W = 420;
    static final int H = 264;

    enum View { ITEMS, RECENT, CHESTS, SETTINGS }

    SnapshotPayload snapshot;
    final Ui ui = new Ui();
    final ItemList items = new ItemList();
    View view = View.ITEMS;

    EditBox search;
    EditBox networkName;
    EditBox filterName;
    EditBox filterTerms;

    private final ItemsView itemsView = new ItemsView(this);
    private final RecentView recentView = new RecentView(this);
    private final ChestsView chestsView = new ChestsView(this);
    private final SettingsView settingsView = new SettingsView(this);

    private float scale = 1;
    private float originX;
    private float originY;
    private final long openedAt = System.currentTimeMillis();
    private long messageUntil;
    private int ticks;

    public TerminalScreen(SnapshotPayload snapshot) {
        super(Component.literal("Smart Storage PRO"));
        this.snapshot = snapshot;
    }

    public void update(SnapshotPayload next) {
        boolean changedNetwork = !next.networkId().equals(snapshot.networkId());
        snapshot = next;
        items.setStored(next.entries());
        itemsView.dirty();
        if (changedNetwork) {
            itemsView.container = -1;
            if (networkName != null) networkName.setValue(next.networkName());
        }
        if (itemsView.container >= next.containers().size()) itemsView.container = -1;
        if (!next.message().isEmpty()) messageUntil = System.currentTimeMillis() + 3500;
    }

    private EditBox field(int x, int y, int w, String hint, String value) {
        EditBox box = new EditBox(font, x, y, w, 10, Component.literal(hint));
        box.setBordered(false);
        box.setMaxLength(64);
        box.setHint(Component.literal(hint));
        box.setValue(value);
        return addWidget(box);
    }

    @Override
    protected void init() {
        items.setStored(snapshot.entries());
        search = field(12, 23, 366, "Buscar objetos...", search == null ? "" : search.getValue());
        search.setResponder(q -> itemsView.queryChanged());
        networkName = field(16, 63, 190, "Nombre de la red",
                networkName == null ? snapshot.networkName() : networkName.getValue());
        filterName = field(16, 63, 100, "Nombre del filtro", filterName == null ? "" : filterName.getValue());
        filterTerms = field(130, 63, 200, "Ej.: diamante, hierro, @mod",
                filterTerms == null ? "" : filterTerms.getValue());
        itemsView.dirty();
        if (view == View.ITEMS && ClientConfig.get().focusSearch) setFocused(search);
    }

    void show(View next) {
        view = next;
        if (next == View.ITEMS) itemsView.dirty();
        setFocused(null);
    }

    void showItem(int key, String id) {
        itemsView.select(key, id);
        show(View.ITEMS);
    }

    void showContainer(int index) {
        itemsView.container = index;
        itemsView.category = ItemList.ALL;
        search.setValue("");
        itemsView.queryChanged();
        show(View.ITEMS);
    }

    void send(Action action, int key, long value, String text) {
        ClientPlayNetworking.send(new ActionPayload(snapshot.terminal(), action, key, value, text));
    }

    void send(Action action) {
        send(action, 0, 0, "");
    }

    @Override
    public void tick() {
        if (minecraft.player == null || minecraft.level == null
                || !minecraft.level.getBlockState(snapshot.terminal()).is(ModContent.TERMINAL)
                || minecraft.player.distanceToSqr(snapshot.terminal().getX() + 0.5,
                        snapshot.terminal().getY() + 0.5, snapshot.terminal().getZ() + 0.5) > 64.0) {
            onClose();
            return;
        }
        // Detecta cambios hechos por tolvas u otros jugadores.
        if (++ticks % 40 == 0) send(Action.REFRESH);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, width, height, 0xB0080A0E);
    }

    private double localX(double x) {
        return (x - originX) / scale;
    }

    private double localY(double y) {
        return (y - originY) / scale;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        scale = Math.min(ClientConfig.get().scale, Math.min((width - 4F) / W, (height - 4F) / H));
        float t = Math.min(1F, (System.currentTimeMillis() - openedAt) / 180F);
        float slide = (1 - t) * (1 - t) * 14;
        originX = (width - W * scale) / 2F;
        originY = (height - H * scale) / 2F + slide;
        ui.begin(graphics, font, localX(graphics.mouseX()), localY(graphics.mouseY()));

        graphics.pose().pushMatrix();
        graphics.pose().translate(originX, originY);
        graphics.pose().scale(scale, scale);

        ui.box(0, 0, W, H, Ui.BG, Ui.BORDER);
        ui.rect(1, 1, W - 2, 1, Ui.ACCENT);
        header();
        switch (view) {
            case ITEMS -> itemsView.draw();
            case RECENT -> recentView.draw();
            case CHESTS -> chestsView.draw();
            case SETTINGS -> settingsView.draw();
        }
        inventory();
        if (view == View.ITEMS) itemsView.drawHistory();
        if (System.currentTimeMillis() < messageUntil) {
            int w = font.width(snapshot.message()) + 12;
            ui.box((W - w) / 2, 188, w, 14, Ui.RAISED, Ui.ACCENT);
            ui.text(snapshot.message(), (W - w) / 2 + 6, 191, Ui.TEXT);
        }
        graphics.pose().popMatrix();

        if (ui.tooltip != null) {
            graphics.setTooltipForNextFrame(font, ui.tooltip, Optional.empty(), graphics.mouseX(), graphics.mouseY());
        }
    }

    /** Dibuja un campo de texto con su marco, en coordenadas del panel. */
    void drawField(EditBox box, int x, int y, int w) {
        ui.box(x, y, w, 16, Ui.PANEL, box.isFocused() ? Ui.ACCENT : Ui.BORDER);
        box.extractRenderState(ui.g);
        ui.click(x, y, w, 16, () -> setFocused(box));
    }

    private void header() {
        ui.text("Smart Storage", 7, 6, Ui.ACCENT);
        ui.text("PRO", 10 + font.width("Smart Storage"), 6, Ui.TEXT);
        ui.button(106, 3, 46, 14, "Objetos", view == View.ITEMS, () -> show(View.ITEMS));
        ui.button(154, 3, 54, 14, "Recientes", view == View.RECENT, () -> show(View.RECENT));
        ui.button(210, 3, 40, 14, "Cofres", view == View.CHESTS, () -> show(View.CHESTS));
        ui.button(252, 3, 76, 14, "Configuración", view == View.SETTINGS, () -> show(View.SETTINGS));

        int used = snapshot.usedSlots();
        int total = snapshot.totalSlots();
        float ratio = total == 0 ? 0 : (float) used / total;
        ui.box(332, 4, 82, 12, Ui.PANEL, Ui.BORDER);
        ui.rect(333, 5, (int) (80 * ratio), 10, ratio >= 0.95F ? Ui.DANGER : ratio >= 0.8F ? 0xFF8A6A24 : Ui.ACCENT_DARK);
        String label = used + "/" + total + " ran.";
        ui.text(label, 373 - font.width(label) / 2, 6, Ui.TEXT);
        if (ui.over(332, 4, 82, 12)) {
            ui.tooltip = List.of(Component.literal("Capacidad de almacenamiento"),
                    Component.literal("Ranuras ocupadas: " + used + " de " + total),
                    Component.literal("Cofres conectados: " + snapshot.containers().size()),
                    Component.literal("Red: " + snapshot.networkName()));
        }
    }

    /** Inventario del jugador: un clic guarda esa pila. */
    private void inventory() {
        if (minecraft.player == null) return;
        ui.text("Tu inventario", 6, 222, Ui.MUTED);
        ui.text("Clic: guardar", 6, 240, Ui.MUTED);
        for (int i = 0; i < 36; i++) {
            int slot = i < 27 ? i + 9 : i - 27;
            int x = 88 + (i % 18) * 18;
            int y = 220 + (i / 18) * 20;
            ItemStack stack = minecraft.player.getInventory().getItem(slot);
            boolean hover = ui.over(x, y, 18, 18);
            ui.box(x, y, 18, 18, hover ? Ui.HOVER : Ui.PANEL, slot < 9 ? Ui.ACCENT_DARK : Ui.BORDER);
            if (stack.isEmpty()) continue;
            ui.item(stack, x + 1, y + 1);
            ui.g.itemDecorations(font, stack, x + 1, y + 1, null);
            if (hover) ui.tooltip = List.of(Component.literal(ItemNames.of(stack)), Component.literal("Clic para guardar"));
            ui.click(x, y, 18, 18, () -> send(Action.DEPOSIT_SLOT, 0, slot, ""));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        setFocused(null);
        return ui.dispatch(localX(event.x()), localY(event.y()));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        double lx = localX(x);
        switch (view) {
            case ITEMS -> itemsView.wheel(lx, scrollY);
            case CHESTS -> chestsView.scroll.wheel(scrollY);
            case RECENT -> recentView.scroll.wheel(scrollY);
            case SETTINGS -> settingsView.scroll.wheel(scrollY);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (search.isFocused() && event.isConfirmation()) {
            ClientConfig.get().remember(search.getValue());
            setFocused(null);
            return true;
        }
        if (event.key() == InputConstants.KEY_F5) {
            send(Action.REFRESH);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        ClientConfig.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
