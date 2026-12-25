package com.smartstorage.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Implementa esta interfaz y añádela a ContainerAdapters para admitir otro contenedor. */
public interface ContainerAdapter {
    record Located(BlockPos canonical, List<BlockPos> parts, Container container) {}

    boolean supports(BlockState state);

    /** Devuelve null si alguna parte del contenedor no está cargada. */
    Located locate(ServerLevel level, BlockPos pos);
}
