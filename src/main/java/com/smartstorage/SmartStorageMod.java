package com.smartstorage;

import com.smartstorage.network.ServerNetworking;
import com.smartstorage.registry.ModContent;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;

public final class SmartStorageMod implements ModInitializer {
    public static final String MOD_ID = "smartstoragepro";

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModContent.register();
        ServerNetworking.register();
    }
}
