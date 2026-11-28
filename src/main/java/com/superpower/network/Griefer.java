package com.superpower.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record Griefer() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<Griefer> TYPE =  new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("superpower", "griefer"));

    public static final StreamCodec<RegistryFriendlyByteBuf, Griefer> STREAM_CODEC =
            StreamCodec.unit(new Griefer());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}