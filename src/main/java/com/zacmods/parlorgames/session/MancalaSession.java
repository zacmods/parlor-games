package com.zacmods.parlorgames.session;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

import com.zacmods.parlorgames.mancala.MancalaGame;

/** Mancala on the 2x1 board. Cells: cols 0-7 by rows 0-1 (row 0 = near side). */
public final class MancalaSession implements BoardSession {
	private MancalaGame game = new MancalaGame();

	public MancalaGame game() {
		return game;
	}

	/** The pit (0-13) shown in a board cell; stores fill both rows of columns 0 and 7. */
	public static int pitOfCell(int cell) {
		int col = cell % 8, row = cell / 8;
		if (col == 7) return MancalaGame.NEAR_STORE;
		if (col == 0) return MancalaGame.FAR_STORE;
		return row == 0 ? col - 1 : 7 + (6 - col);
	}

	@Override
	public String typeId() {
		return "mancala";
	}

	@Override
	public double heightAt(int cell) {
		return 0;
	}

	@Override
	public double pieceHalfWidthPx() {
		return 1.0;
	}

	private static Component side(boolean near) {
		return Component.translatable(near ? "parlorgames.side.near" : "parlorgames.side.far");
	}

	@Override
	public void click(Player player, int cell, SessionHost host) {
		if (game.isOver()) {
			player.sendOverlayMessage(Component.translatable("parlorgames.msg.game_over", status()));
			return;
		}
		int pit = pitOfCell(cell);
		if (!game.isLegal(pit)) {
			player.sendOverlayMessage(Component.translatable(pit == MancalaGame.NEAR_STORE || pit == MancalaGame.FAR_STORE
					? "parlorgames.msg.mancala_store" : (game.seeds(pit) == 0 ? "parlorgames.msg.mancala_empty" : "parlorgames.msg.mancala_not_yours"),
					side(game.isNearToMove())));
			return;
		}
		boolean near = game.isNearToMove();
		game.play(pit);
		host.sound(SoundEvents.WOOD.hitSound().orElseThrow().value(), 0.5f, 1.8f);
		if (game.isOver()) {
			host.sound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.0f);
			host.broadcast(status());
		} else if (game.lastEvent() == 1) {
			host.broadcast(Component.translatable("parlorgames.msg.mancala_again", side(near)));
		} else if (game.lastEvent() == 2) {
			host.broadcast(Component.translatable("parlorgames.msg.mancala_capture", side(near), game.lastCaptured(), side(!near)));
		} else {
			host.broadcast(Component.translatable("parlorgames.msg.mancala_moved", side(near), side(game.isNearToMove())));
		}
		host.sync();
	}

	@Override
	public Component status() {
		int n = game.seeds(MancalaGame.NEAR_STORE), f = game.seeds(MancalaGame.FAR_STORE);
		if (game.isOver()) {
			int r = game.result();
			return r == 0 ? Component.translatable("parlorgames.msg.mancala_draw", n, f)
					: Component.translatable("parlorgames.msg.mancala_win", side(r > 0), Math.max(n, f), Math.min(n, f));
		}
		return Component.translatable("parlorgames.msg.mancala_status", side(game.isNearToMove()), n, f);
	}

	@Override
	public String save() {
		return game.serialize();
	}

	public static MancalaSession load(String data) {
		MancalaSession s = new MancalaSession();
		s.game = MancalaGame.deserialize(data);
		return s;
	}
}
