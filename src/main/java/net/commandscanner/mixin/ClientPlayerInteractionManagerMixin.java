package net.commandscanner.mixin;

import net.commandscanner.ScannerSession;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
public class ClientPlayerInteractionManagerMixin {
    @Inject(method = "clickSlot", at = @At("HEAD"))
    private void commandscanner$beforeClick(int syncId, int slotId, int button, SlotActionType actionType, PlayerEntity player, CallbackInfo ci) {
        if (ScannerSession.isRecording() && MinecraftClient.getInstance().player != null) {
            ScannerSession.recordClick(syncId, slotId, button, actionType.name(), MinecraftClient.getInstance().player.currentScreenHandler, "BEFORE");
        }
    }

    @Inject(method = "clickSlot", at = @At("TAIL"))
    private void commandscanner$afterClick(int syncId, int slotId, int button, SlotActionType actionType, PlayerEntity player, CallbackInfo ci) {
        if (ScannerSession.isRecording() && MinecraftClient.getInstance().player != null) {
            ScannerSession.recordClick(syncId, slotId, button, actionType.name(), MinecraftClient.getInstance().player.currentScreenHandler, "AFTER");
        }
    }
}
