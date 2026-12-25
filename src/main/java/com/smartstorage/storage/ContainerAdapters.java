package com.smartstorage.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.util.ArrayList;
import java.util.List;

public final class ContainerAdapters {
    private static final List<ContainerAdapter> ADAPTERS = new ArrayList<>(List.of(new Chests()));

    public static void register(ContainerAdapter adapter) {
        ADAPTERS.add(adapter);
    }

    public static ContainerAdapter find(BlockState state) {
        for (ContainerAdapter adapter : ADAPTERS) {
            if (adapter.supports(state)) return adapter;
        }
        return null;
    }

    /** Cofres normales, trampa y de cobre, simples o dobles. */
    private static final class Chests implements ContainerAdapter {
        @Override
        public boolean supports(BlockState state) {
            return state.getBlock() instanceof ChestBlock;
        }

        @Override
        public Located locate(ServerLevel level, BlockPos pos) {
            if (!level.isLoaded(pos)) return null;
            BlockState state = level.getBlockState(pos);
            List<BlockPos> parts = new ArrayList<>();
            parts.add(pos);
            BlockPos canonical = pos;
            if (state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
                if (!level.isLoaded(other)) return null;
                if (level.getBlockState(other).getBlock() == state.getBlock()) {
                    parts.add(other);
                    if (other.asLong() < pos.asLong()) canonical = other;
                }
            }
            Container container = ChestBlock.getContainer((ChestBlock) state.getBlock(), state, level, pos, true);
            return container == null ? null : new Located(canonical, parts, container);
        }
    }
}
