package com.smartstorage.client;

import com.smartstorage.client.ui.TerminalScreen;
import com.smartstorage.network.SnapshotPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class SmartStorageClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientConfig.load();
        ClientPlayNetworking.registerGlobalReceiver(SnapshotPayload.TYPE, (payload, context) -> {
            if (context.client().gui.screen() instanceof TerminalScreen screen && !payload.open()) {
                screen.update(payload);
            } else if (payload.open()) {
                context.client().gui.setScreen(new TerminalScreen(payload));
            }
        });
    }
}
