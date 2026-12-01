package com.superpower.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record LeftClickWitherStarPayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<LeftClickWitherStarPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("superpower", "left_click_wither_star"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LeftClickWitherStarPayload> STREAM_CODEC = StreamCodec.unit(new LeftClickWitherStarPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}