package com.zacmods.parlorgames.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;

import com.zacmods.parlorgames.ParlorGames;
import com.zacmods.parlorgames.block.GameBoardBlockEntity;
import com.zacmods.parlorgames.block.MiniSetBlockEntity;

public final class ModNetworking {
	/** Players must be this close (in blocks) to use a board's menu. */
	private static final double MAX_DISTANCE = 8.0;

	private static Channel<CustomPacketPayload> channel;

	private ModNetworking() {
	}

	/** Called from the mod constructor: Forge only accepts new channels while mods are loading. */
	public static void initialize() {
		// addMain runs each handler on the server thread.
		channel = ChannelBuilder.named(ParlorGames.id("main"))
				.networkProtocolVersion(1)
				.payloadChannel()
				.play()
				.serverbound()
				.addMain(BoardActionPayload.TYPE, BoardActionPayload.CODEC, (payload, context) -> {
					ServerPlayer player = context.getSender();
					if (player == null || player.isSpectator()) return;
					if (player.distanceToSqr(Vec3.atCenterOf(payload.origin())) > MAX_DISTANCE * MAX_DISTANCE) return;
					if (player.level().getBlockEntity(payload.origin()) instanceof GameBoardBlockEntity board && board.isOrigin()) {
						board.handleAction(player, payload.action());
					}
				})
				.addMain(SoloStatePayload.TYPE, SoloStatePayload.CODEC, (payload, context) -> {
					ServerPlayer player = context.getSender();
					// Spectators can't touch blocks, so they can't change a set's game either.
					if (player == null || player.isSpectator()) return;
					if (player.distanceToSqr(Vec3.atCenterOf(payload.pos())) > MAX_DISTANCE * MAX_DISTANCE) return;
					if (payload.data().length() > MiniSetBlockEntity.MAX_DATA) return;
					if (player.level().getBlockEntity(payload.pos()) instanceof MiniSetBlockEntity mini) {
						mini.setData(payload.data());
					}
				})
				.build();
	}

	/** Sends a payload from the client to the server. */
	public static void sendToServer(CustomPacketPayload payload) {
		channel.send(payload, PacketDistributor.SERVER.noArg());
	}
}
