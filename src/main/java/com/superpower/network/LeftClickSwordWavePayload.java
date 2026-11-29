package com.superpower.network;

import com.superpower.SuperPower;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record LeftClickSwordWavePayload() implements CustomPacketPayload {
    public static final Type<LeftClickSwordWavePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(SuperPower.MOD_ID, "left_click_sword_wave"));

    public static final StreamCodec<FriendlyByteBuf, LeftClickSwordWavePayload> STREAM_CODEC = StreamCodec.unit(new LeftClickSwordWavePayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}