package com.smartstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Posición de un bloque en una dimensión concreta. */
public record ContainerRef(String dimension, BlockPos pos) {
    public static final Codec<ContainerRef> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("dimension").forGetter(ContainerRef::dimension),
            BlockPos.CODEC.fieldOf("pos").forGetter(ContainerRef::pos)
    ).apply(i, ContainerRef::new));

    public static ContainerRef of(Level level, BlockPos pos) {
        return new ContainerRef(level.dimension().identifier().toString(), pos.immutable());
    }
}
