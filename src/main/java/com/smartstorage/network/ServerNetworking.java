package com.smartstorage.network;

import com.smartstorage.storage.NetworkService;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ServerNetworking {
    private static final Logger LOGGER = LoggerFactory.getLogger("SmartStoragePRO");

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(ActionPayload.TYPE, ActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().registerLarge(SnapshotPayload.TYPE, SnapshotPayload.CODEC, 8 * 1024 * 1024);

        // Los receptores de juego de Fabric se ejecutan en el hilo del servidor.
        ServerPlayNetworking.registerGlobalReceiver(ActionPayload.TYPE, (payload, context) -> {
            try {
                NetworkService.handle(context.player(), payload);
            } catch (RuntimeException e) {
                LOGGER.error("Error al procesar {} de {}", payload.action(), context.player().getName().getString(), e);
            }
        });

        UseBlockCallback.EVENT.register(NetworkService::useLinker);
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) ->
                NetworkService.blockBroken(level, pos, state));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                NetworkService.forget(handler.getPlayer().getUUID()));
    }
}
