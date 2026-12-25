package com.smartstorage.client.ui;

import com.smartstorage.network.Action;
import com.smartstorage.network.SnapshotPayload;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

final class ChestsView {
    private final TerminalScreen screen;
    private final Ui ui;
    final Scroll scroll = new Scroll();

    ChestsView(TerminalScreen screen) {
        this.screen = screen;
        this.ui = screen.ui;
    }

    void draw() {
        List<SnapshotPayload.ContainerInfo> list = screen.snapshot.containers();
        ui.text("Cofres conectados: " + list.size(), 8, 24, Ui.ACCENT);
        if (screen.snapshot.canManage()) {
            ui.button(276, 20, 138, 14, "Añadir cofres cercanos", false, () -> screen.send(Action.ADD_NEARBY));
        }
        ui.text("También puedes usar el Vinculador: clic en el terminal y luego en cada cofre.", 8, 38, Ui.MUTED);
        ui.box(6, 50, 408, 166, Ui.PANEL, Ui.BORDER);
        int offset = scroll.update(list.size() * 20, 164);
        ui.g.enableScissor(7, 51, 413, 215);
        for (int i = 0; i < list.size(); i++) {
            SnapshotPayload.ContainerInfo info = list.get(i);
            int y = 51 + i * 20 - offset;
            if (y + 20 < 51 || y > 215) continue;
            ui.item(new ItemStack(Items.CHEST), 10, y + 2);
            String dim = info.dimension().substring(info.dimension().indexOf(':') + 1);
            String where = (info.isDouble() ? "Doble" : "Cofre") + "  " + info.pos().getX() + " "
                    + info.pos().getY() + " " + info.pos().getZ() + "  " + switch (dim) {
                        case "overworld" -> "Superficie";
                        case "the_nether" -> "Nether";
                        case "the_end" -> "End";
                        default -> dim;
                    };
            ui.clipped(where, 30, y + 6, 210, Ui.TEXT);
            ui.text(info.loaded() ? info.used() + "/" + info.size() : "No cargado", 244, y + 6,
                    info.loaded() ? Ui.ACCENT : Ui.WARN);
            int index = i;
            if (y >= 51 && y + 18 <= 215) {
                ui.button(310, y + 3, 46, 14, "Ver", false, () -> screen.showContainer(index));
                if (screen.snapshot.canManage()) {
                    ui.button(360, y + 3, 48, 14, "Quitar", false, () -> screen.send(Action.REMOVE_CONTAINER, 0,
                            info.pos().asLong(), info.dimension()));
                }
            }
        }
        ui.g.disableScissor();
    }
}
