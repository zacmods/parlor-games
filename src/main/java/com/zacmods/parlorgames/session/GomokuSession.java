package com.zacmods.parlorgames.session;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

import com.zacmods.parlorgames.gomoku.GomokuGame;

public final class GomokuSession implements BoardSession {
	private GomokuGame game;

	public GomokuSession(int size) {
		game = new GomokuGame(size);
	}

	public GomokuGame game() {
		return game;
	}

	@Override
	public String typeId() {
		return "gomoku";
	}

	@Override
	public double heightAt(int p) {
		return game.at(p) == GomokuGame.EMPTY ? 0 : GoSession.STONE_HEIGHT_PX;
	}

	@Override
	public double pieceHalfWidthPx() {
		return 1.5;
	}

	private static Component colour(boolean black) {
		return Component.translatable(black ? "parlorgames.side.black" : "parlorgames.side.white");
	}

	@Override
	public void click(Player player, int p, SessionHost host) {
		if (game.isOver()) {
			player.sendOverlayMessage(Component.translatable("parlorgames.msg.game_over", status()));
			return;
		}
		if (!game.isLegal(p)) {
			player.sendOverlayMessage(Component.translatable("parlorgames.msg.go_occupied"));
			return;
		}
		boolean black = game.isBlackToMove();
		game.play(p);
		host.sound(SoundEvents.WOOD.placeSound().orElseThrow().value(), 0.6f, 1.7f);
		if (game.isOver()) {
			host.sound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.0f);
			host.broadcast(status());
		} else {
			host.broadcast(Component.translatable("parlorgames.msg.go_played", colour(black), colour(!black)));
		}
		host.sync();
	}

	@Override
	public Component status() {
		if (game.isOver()) {
			return game.winner() == GomokuGame.EMPTY
					? Component.translatable("parlorgames.msg.gomoku_draw")
					: Component.translatable("parlorgames.msg.gomoku_win", colour(game.winner() == GomokuGame.BLACK));
		}
		return Component.translatable("parlorgames.msg.gomoku_status",
				Component.translatable(game.isBlackToMove() ? "parlorgames.msg.blacks_turn" : "parlorgames.msg.whites_turn"));
	}

	@Override
	public String save() {
		return game.serialize();
	}

	public static GomokuSession load(String data, int size) {
		GomokuSession s = new GomokuSession(size);
		s.game = GomokuGame.deserialize(data, size);
		return s;
	}
}
