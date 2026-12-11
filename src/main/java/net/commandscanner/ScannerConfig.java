package net.commandscanner;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

public final class ScannerConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("commandscanner/settings.json");
    private static final Set<String> ADDONS = new LinkedHashSet<>();

    private ScannerConfig() {}

    public static void load() {
        try {
            Files.createDirectories(FILE.getParent());
            if (Files.exists(FILE)) {
                try (Reader reader = Files.newBufferedReader(FILE)) {
                    Settings settings = GSON.fromJson(reader, Settings.class);
                    if (settings != null && settings.enabledAddons != null) ADDONS.addAll(settings.enabledAddons);
                }
            } else save();
        } catch (Exception e) { System.err.println("[CommandScanner] Could not load settings: " + e.getMessage()); }
    }

    public static void setAddon(String addon, boolean enabled) {
        String normalized = addon.trim();
        if (enabled) ADDONS.add(normalized); else ADDONS.removeIf(a -> a.equalsIgnoreCase(normalized));
        save();
    }

    public static String enabledAddons() { return ADDONS.isEmpty() ? "none" : String.join(", ", ADDONS); }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Settings settings = new Settings();
            settings.enabledAddons = ADDONS;
            try (Writer writer = Files.newBufferedWriter(FILE)) { GSON.toJson(settings, writer); }
        } catch (Exception e) { System.err.println("[CommandScanner] Could not save settings: " + e.getMessage()); }
    }

    private static class Settings { Set<String> enabledAddons = new LinkedHashSet<>(); }
}
