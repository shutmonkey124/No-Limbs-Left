package fr.nolimbsleft.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/**
 * One of the mod's packets, whatever the loader and version: its id and how it is written (each one
 * also has a static {@code read}). Since 1.20.5 every payload is also a {@code CustomPacketPayload}
 * ({@code TYPE}, {@code STREAM_CODEC}). Sending goes through {@link ModNetwork}, which works with this
 * interface only: a new packet needs its record, its registration in each loader's glue, and its
 * handler in {@code ModNetwork.handle}.
 */
public interface ModPayload {

    ResourceLocation payloadId();

    void write(FriendlyByteBuf buf);
}
