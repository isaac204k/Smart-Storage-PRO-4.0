package com.smartstorage.network;

import com.smartstorage.SmartStorageMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Petición del cliente. No contiene objetos: el servidor solo acepta claves que él mismo asignó. */
public record ActionPayload(BlockPos terminal, Action action, int key, long value, String text)
        implements CustomPacketPayload {
    public static final Type<ActionPayload> TYPE = new Type<>(SmartStorageMod.id("action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ActionPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.terminal);
                buf.writeVarInt(p.action.ordinal());
                buf.writeVarInt(p.key);
                buf.writeLong(p.value);
                buf.writeUtf(p.text, 128);
            },
            buf -> {
                BlockPos pos = buf.readBlockPos();
                int ordinal = buf.readVarInt();
                Action action = ordinal >= 0 && ordinal < Action.values().length ? Action.values()[ordinal] : Action.REFRESH;
                return new ActionPayload(pos, action, buf.readVarInt(), buf.readLong(), buf.readUtf(128));
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
