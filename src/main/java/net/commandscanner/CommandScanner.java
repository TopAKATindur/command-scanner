package net.commandscanner;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.nio.file.Path;

public class CommandScanner implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ScannerConfig.load();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("scancommand")
                .then(ClientCommandManager.argument("command", StringArgumentType.greedyString())
                    .executes(ctx -> {
                        String command = StringArgumentType.getString(ctx, "command").trim();
                        if (command.startsWith("/")) command = command.substring(1);
                        if (command.isBlank()) return 0;
                        ScannerSession.start(command);
                        MinecraftClient client = MinecraftClient.getInstance();
                        if (client.player != null) {
                            client.player.networkHandler.sendChatCommand(command);
                            client.player.sendMessage(Text.literal("[CommandScanner] Recording started. Interact normally, then run /scanstop.").formatted(Formatting.GREEN), false);
                        }
                        return 1;
                    })));

            dispatcher.register(ClientCommandManager.literal("scanstop").executes(ctx -> {
                Path file = ScannerSession.stopAndExport();
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player != null) {
                    if (file == null) client.player.sendMessage(Text.literal("[CommandScanner] No active scan.").formatted(Formatting.RED), false);
                    else {
                        Text link = Text.literal("[Open scan report: " + file.getFileName() + "]")
                            .formatted(Formatting.GREEN, Formatting.UNDERLINE)
                            .styled(style -> style.withClickEvent(new ClickEvent.OpenFile(file.toAbsolutePath().toString()))
                                .withHoverEvent(new net.minecraft.text.HoverEvent.ShowText(Text.literal("Open the generated TXT report"))));
                        client.player.sendMessage(Text.literal("[CommandScanner] Scan exported. ").append(link), false);
                    }
                }
                return 1;
            }));

            dispatcher.register(ClientCommandManager.literal("scanstatus").executes(ctx -> {
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player != null) client.player.sendMessage(Text.literal(ScannerSession.status()), false);
                return 1;
            }));

            dispatcher.register(ClientCommandManager.literal("scansettings")
                .then(ClientCommandManager.literal("enable").then(ClientCommandManager.argument("addon", StringArgumentType.word())
                    .executes(ctx -> setAddon(StringArgumentType.getString(ctx, "addon"), true))))
                .then(ClientCommandManager.literal("disable").then(ClientCommandManager.argument("addon", StringArgumentType.word())
                    .executes(ctx -> setAddon(StringArgumentType.getString(ctx, "addon"), false))))
                .then(ClientCommandManager.literal("list").executes(ctx -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player != null) client.player.sendMessage(Text.literal("[CommandScanner] Enabled addon targets: " + ScannerConfig.enabledAddons()), false);
                    return 1;
                })));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> ScannerSession.tick());

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof HandledScreen<?> handled) {
                ScannerSession.recordContainerOpened(handled.getTitle().getString(), handled.getScreenHandler());
            }
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> ScannerSession.recordMessage(overlay ? "ACTION_BAR" : "GAME_CHAT", message.getString()));
    }

    private static int setAddon(String addon, boolean enabled) {
        ScannerConfig.setAddon(addon, enabled);
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) client.player.sendMessage(Text.literal("[CommandScanner] " + addon + " target " + (enabled ? "enabled" : "disabled") + "."), false);
        return 1;
    }
}
