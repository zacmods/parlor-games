package com.zacmods.parlorgames.network;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import com.zacmods.parlorgames.block.GameBoardBlockEntity;
import com.zacmods.parlorgames.block.MiniSetBlockEntity;

public final class ModNetworking {
	/** Players must be this close (in blocks) to use a board's menu. */
	private static final double MAX_DISTANCE = 8.0;

	private ModNetworking() {
	}

	public static void registerPayloads(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar registrar = event.registrar("1");

		// NeoForge runs these handlers on the server thread.
		registrar.playToServer(BoardActionPayload.TYPE, BoardActionPayload.CODEC, (payload, context) -> {
			if (!(context.player() instanceof ServerPlayer player)) return;
			if (player.isSpectator()) return;
			if (player.distanceToSqr(Vec3.atCenterOf(payload.origin())) > MAX_DISTANCE * MAX_DISTANCE) return;
			if (player.level().getBlockEntity(payload.origin()) instanceof GameBoardBlockEntity board && board.isOrigin()) {
				board.handleAction(player, payload.action());
			}
		});

		registrar.playToServer(SoloStatePayload.TYPE, SoloStatePayload.CODEC, (payload, context) -> {
			if (!(context.player() instanceof ServerPlayer player)) return;
			// Spectators can't touch blocks, so they can't change a set's game either.
			if (player.isSpectator()) return;
			if (player.distanceToSqr(Vec3.atCenterOf(payload.pos())) > MAX_DISTANCE * MAX_DISTANCE) return;
			if (payload.data().length() > MiniSetBlockEntity.MAX_DATA) return;
			if (player.level().getBlockEntity(payload.pos()) instanceof MiniSetBlockEntity mini) {
				mini.setData(payload.data());
			}
		});
	}
}
