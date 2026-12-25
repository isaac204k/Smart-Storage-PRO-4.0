package com.smartstorage.client.ui;

import com.smartstorage.client.ItemList;
import com.smartstorage.storage.RecentEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

final class RecentView {
    private final TerminalScreen screen;
    private final Ui ui;
    final Scroll scroll = new Scroll();

    RecentView(TerminalScreen screen) {
        this.screen = screen;
        this.ui = screen.ui;
    }

    void draw() {
        List<RecentEntry> in = screen.snapshot.deposited();
        List<RecentEntry> out = screen.snapshot.withdrawn();
        int offset = scroll.update(Math.max(in.size(), out.size()) * 18, 180);
        column(6, "Guardados recientemente", in, offset);
        column(212, "Retirados recientemente", out, offset);
    }

    private void column(int x, String title, List<RecentEntry> list, int offset) {
        ui.box(x, 20, 202, 196, Ui.PANEL, Ui.BORDER);
        ui.text(title, x + 6, 25, Ui.ACCENT);
        if (list.isEmpty()) ui.text("Todavía no hay nada", x + 6, 42, Ui.MUTED);
        ui.g.enableScissor(x + 1, 36, x + 201, 215);
        for (int i = 0; i < list.size(); i++) {
            int y = 36 + i * 18 - offset;
            if (y + 18 < 36 || y > 215) continue;
            RecentEntry entry = list.get(i);
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(entry.item())));
            ItemList.Row row = screen.items.find(-1, entry.item());
            if (row == null) continue;
            if (ui.over(x, 36, 202, 179) && ui.over(x + 1, y, 200, 18)) ui.rect(x + 1, y, 200, 18, Ui.HOVER);
            ui.item(stack, x + 4, y + 1);
            ui.clipped(row.name(), x + 24, y + 5, 134, Ui.TEXT);
            String qty = "×" + entry.count();
            ui.text(qty, x + 196 - ui.font.width(qty), y + 5, Ui.ACCENT);
            int from = Math.max(y, 36);
            int to = Math.min(y + 18, 215);
            if (to > from) ui.click(x + 1, from, 200, to - from, () -> screen.showItem(row.key(), row.id()));
        }
        ui.g.disableScissor();
    }
}
