package com.smartstorage.registry;

import com.smartstorage.SmartStorageMod;
import com.smartstorage.block.TerminalBlock;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModContent {
    public static Block TERMINAL;
    public static Item TERMINAL_ITEM;
    public static Item LINKER;

    public static void register() {
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, SmartStorageMod.id("storage_terminal"));
        TERMINAL = Registry.register(BuiltInRegistries.BLOCK, blockKey,
                new TerminalBlock(BlockBehaviour.Properties.of().strength(2.5F, 6.0F).setId(blockKey)));

        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, SmartStorageMod.id("storage_terminal"));
        TERMINAL_ITEM = Registry.register(BuiltInRegistries.ITEM, itemKey,
                new BlockItem(TERMINAL, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));

        ResourceKey<Item> linkerKey = ResourceKey.create(Registries.ITEM, SmartStorageMod.id("storage_linker"));
        LINKER = Registry.register(BuiltInRegistries.ITEM, linkerKey,
                new Item(new Item.Properties().setId(linkerKey).stacksTo(1)));

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(output -> {
            output.accept(TERMINAL_ITEM);
            output.accept(LINKER);
        });
    }
}
