package com.smartstorage.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Preferencias personales, guardadas en config/smartstoragepro.json. */
public final class ClientConfig {
    public enum SortMode {
        NAME("Nombre"), COUNT("Cantidad"), CATEGORY("Categoría"), ID("Mod/ID");
        public final String label;
        SortMode(String label) { this.label = label; }
    }

    public record Filter(String name, String terms) {}

    public float scale = 1.0F;
    public boolean sounds = true;
    public SortMode sort = SortMode.NAME;
    public boolean descending = false;
    public boolean startsWith = false;
    public boolean searchIds = true;
    public boolean searchCatalog = true;
    public boolean alwaysCatalog = false;
    public boolean keepHistory = true;
    public boolean focusSearch = true;
    public boolean categoryCounts = true;
    public Set<String> hiddenCategories = new LinkedHashSet<>();
    public Set<String> favorites = new LinkedHashSet<>();
    public Set<String> excluded = new LinkedHashSet<>();
    public Map<String, Integer> minimums = new LinkedHashMap<>();
    public List<String> history = new ArrayList<>();
    public List<Filter> filters = new ArrayList<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ClientConfig instance = new ClientConfig();

    public static ClientConfig get() {
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("smartstoragepro.json");
    }

    public static void load() {
        if (!Files.exists(file())) return;
        try {
            ClientConfig read = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), ClientConfig.class);
            if (read != null) instance = read;
            if (instance.sort == null) instance.sort = SortMode.NAME;
        } catch (IOException | RuntimeException e) {
            LoggerFactory.getLogger("SmartStoragePRO").warn("Configuración ilegible; se usan los valores por defecto", e);
        }
    }

    public static void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(instance), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LoggerFactory.getLogger("SmartStoragePRO").warn("No se pudo guardar la configuración", e);
        }
    }

    public void remember(String query) {
        String q = query.strip();
        if (!keepHistory || q.isEmpty()) return;
        history.remove(q);
        history.add(0, q);
        while (history.size() > 6) history.remove(history.size() - 1);
    }
}
