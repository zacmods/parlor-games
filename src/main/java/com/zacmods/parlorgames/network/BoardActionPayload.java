package com.zacmods.parlorgames.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.zacmods.parlorgames.ParlorGames;

/** Sent when a player clicks a button in the board menu. */
public record BoardActionPayload(BlockPos origin, int action) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<BoardActionPayload> TYPE = new CustomPacketPayload.Type<>(ParlorGames.id("board_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BoardActionPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC,
			BoardActionPayload::origin,
			ByteBufCodecs.VAR_INT,
			BoardActionPayload::action,
			BoardActionPayload::new
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
