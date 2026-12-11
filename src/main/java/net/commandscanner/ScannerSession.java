package net.commandscanner;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.ItemStack;

import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ScannerSession {
    private static boolean recording;
    private static String command = "unknown";
    private static StringBuilder log = new StringBuilder();
    private static int interactionCount;
    private static int lastSyncId = -1;
    private static List<String> lastSnapshot = new ArrayList<>();
    private static long tickCounter;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ScannerSession() {}

    public static void start(String input) {
        command = input;
        log = new StringBuilder();
        interactionCount = 0;
        lastSyncId = -1;
        lastSnapshot = new ArrayList<>();
        tickCounter = 0;
        recording = true;
        line("COMMAND SCAN: /" + command);
        line("Started: " + LocalDateTime.now().format(STAMP));
        line("Server: " + currentServer());
        line("Enabled Skript addon targets: " + ScannerConfig.enabledAddons());
        line("NOTE: This report contains client-observable behaviour, not server plugin source code.");
        line("\n=== INITIAL COMMAND ===\n/" + command);
    }

    public static void recordContainerOpened(String title, ScreenHandler handler) {
        if (!recording) return;
        line("\n=== CONTAINER OPENED ===\nTitle: " + clean(title) + "\nSync ID: " + handler.syncId + "\nSlots: " + handler.slots.size());
        lastSyncId = handler.syncId;
        lastSnapshot = snapshot(handler);
        recordSlots(handler, "OPEN STATE");
    }

    public static void recordClick(int syncId, int slot, int button, String action, ScreenHandler handler, String phase) {
        if (!recording) return;
        if (phase.equals("BEFORE")) {
            interactionCount++;
            line("\n=== INTERACTION " + interactionCount + " ===");
            line("Container sync ID: " + syncId + " | Slot: " + slot + " | Button: " + button + " | Action: " + action);
            if (slot >= 0 && slot < handler.slots.size()) line("Clicked item: " + describe(handler.slots.get(slot).getStack()));
            else line("Clicked outside the container");
            recordSlots(handler, "BEFORE CLICK");
        } else {
            recordSlots(handler, "CLIENT STATE AFTER CLICK (may update after server response)");
        }
    }

    public static void tick() {
        if (!recording) return;
        tickCounter++;
        if (tickCounter % 2 != 0) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        ScreenHandler handler = client.player.currentScreenHandler;
        if (handler == null) return;
        List<String> now = snapshot(handler);
        if (handler.syncId != lastSyncId) {
            line("\n=== ACTIVE CONTAINER CHANGED === Sync ID: " + handler.syncId);
            lastSyncId = handler.syncId;
            lastSnapshot = new ArrayList<>();
        }
        if (now.size() != lastSnapshot.size()) line("Container slot count changed: " + now.size());
        int max = Math.max(now.size(), lastSnapshot.size());
        for (int i = 0; i < max; i++) {
            String before = i < lastSnapshot.size() ? lastSnapshot.get(i) : "<not present>";
            String after = i < now.size() ? now.get(i) : "<not present>";
            if (!Objects.equals(before, after)) line("[SERVER/CLIENT SLOT UPDATE] Slot " + i + ": " + after);
        }
        if (!now.equals(lastSnapshot)) lastSnapshot = now;
    }

    public static void recordMessage(String type, String message) {
        if (recording) line("[" + type + "] " + clean(message));
    }

    public static Path stopAndExport() {
        if (!recording) return null;
        recording = false;
        line("\n=== SCAN END ===\nInteractions recorded: " + interactionCount);
        line("Finished: " + LocalDateTime.now().format(STAMP));
        try {
            Path dir = FabricLoader.getInstance().getConfigDir().resolve("commandscanner/commandlog");
            Files.createDirectories(dir);
            String base = command.split("\\s+", 2)[0].replaceAll("[^a-zA-Z0-9_-]", "_");
            if (base.isBlank()) base = "scan";
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
            Path file = dir.resolve(base + "-" + stamp + ".txt");
            try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) { writer.write(log.toString()); }
            return file;
        } catch (Exception e) {
            System.err.println("[CommandScanner] Export failed: " + e.getMessage());
            return null;
        }
    }

    public static String status() { return recording ? "[CommandScanner] Recording /" + command + " | interactions: " + interactionCount : "[CommandScanner] Not recording."; }
    public static boolean isRecording() { return recording; }

    private static List<String> snapshot(ScreenHandler handler) {
        List<String> result = new ArrayList<>();
        for (Slot slot : handler.slots) result.add(describe(slot.getStack()));
        result.add("CURSOR: " + describe(handler.getCursorStack()));
        return result;
    }

    private static void recordSlots(ScreenHandler handler, String label) {
        line("-- " + label + " --");
        for (int i = 0; i < handler.slots.size(); i++) {
            ItemStack stack = handler.slots.get(i).getStack();
            if (!stack.isEmpty()) line("Slot " + i + ": " + describe(stack));
        }
    }

    private static String describe(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "EMPTY";
        List<String> bits = new ArrayList<>();
        bits.add(stack.getCount() + "x " + stack.getItem().toString());
        if (stack.getName() != null) bits.add("name=\"" + clean(stack.getName().getString()) + "\"");
        if (stack.getComponents() != null) bits.add("components=" + stack.getComponents().toString());
        return String.join(" | ", bits);
    }

    private static String currentServer() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getCurrentServerEntry() != null) return client.getCurrentServerEntry().address;
        return "singleplayer / unknown";
    }
    private static String clean(String s) { return s.replace("\r", " ").replace("\n", "\\n"); }
    private static void line(String s) { log.append(s).append('\n'); }
}
