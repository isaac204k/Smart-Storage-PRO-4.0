package com.smartstorage.client.ui;

import com.smartstorage.client.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Dibujo en coordenadas del panel. Cada botón registra su zona al dibujarse,
 * así que lo que se ve es exactamente lo que responde al clic.
 */
final class Ui {
    static final int BG = 0xFF17191F;
    static final int PANEL = 0xFF20232B;
    static final int RAISED = 0xFF2B2F3A;
    static final int HOVER = 0xFF3A4050;
    static final int BORDER = 0xFF414758;
    static final int ACCENT = 0xFF48DCC8;
    static final int ACCENT_DARK = 0xFF1F5A58;
    static final int TEXT = 0xFFE6E8EE;
    static final int MUTED = 0xFF8C93A6;
    static final int WARN = 0xFFF0BE46;
    static final int DANGER = 0xFFE0605A;

    private record Hit(int x, int y, int w, int h, Runnable action) {}

    GuiGraphicsExtractor g;
    Font font;
    double mx;
    double my;
    List<Component> tooltip;
    private final List<Hit> hits = new ArrayList<>();

    void begin(GuiGraphicsExtractor graphics, Font font, double mx, double my) {
        this.g = graphics;
        this.font = font;
        this.mx = mx;
        this.my = my;
        this.tooltip = null;
        hits.clear();
    }

    boolean over(int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    void rect(int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + h, color);
    }

    void box(int x, int y, int w, int h, int fill, int border) {
        rect(x, y, w, h, border);
        rect(x + 1, y + 1, w - 2, h - 2, fill);
    }

    void text(String s, int x, int y, int color) {
        g.text(font, s, x, y, color, false);
    }

    void clipped(String s, int x, int y, int width, int color) {
        if (font.width(s) > width) s = font.plainSubstrByWidth(s, Math.max(0, width - font.width("…"))) + "…";
        text(s, x, y, color);
    }

    void item(ItemStack stack, int x, int y) {
        g.item(stack, x, y);
    }

    void click(int x, int y, int w, int h, Runnable action) {
        hits.add(new Hit(x, y, w, h, action));
    }

    void button(int x, int y, int w, int h, String label, boolean active, Runnable action) {
        boolean hover = over(x, y, w, h);
        box(x, y, w, h, active ? ACCENT_DARK : hover ? HOVER : RAISED, active || hover ? ACCENT : BORDER);
        int width = Math.min(font.width(label), w - 4);
        clipped(label, x + (w - width) / 2, y + (h - 8) / 2, w - 4, TEXT);
        click(x, y, w, h, action);
    }

    void toggle(int x, int y, int w, String label, boolean on, Runnable action) {
        button(x, y, w, 14, label + ": " + (on ? "Sí" : "No"), on, action);
    }

    boolean dispatch(double x, double y) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x >= h.x && x < h.x + h.w && y >= h.y && y < h.y + h.h) {
                if (ClientConfig.get().sounds) {
                    Minecraft.getInstance().getSoundManager()
                            .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F, 1.0F));
                }
                h.action.run();
                return true;
            }
        }
        return false;
    }
}
