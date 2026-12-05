package com.zacmods.parlorgames.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.zacmods.parlorgames.ParlorGames;

/** Sent after each move in a game against the computer played on a mini set. */
public record SoloStatePayload(BlockPos pos, String data) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SoloStatePayload> TYPE = new CustomPacketPayload.Type<>(ParlorGames.id("solo_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SoloStatePayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC,
			SoloStatePayload::pos,
			ByteBufCodecs.STRING_UTF8,
			SoloStatePayload::data,
			SoloStatePayload::new
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
