package com.zacmods.parlorgames.session;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

import com.zacmods.parlorgames.reversi.ReversiGame;

public final class ReversiSession implements BoardSession {
	public static final double DISC_HEIGHT_PX = 0.8;

	private ReversiGame game = new ReversiGame();

	public ReversiGame game() {
		return game;
	}

	@Override
	public String typeId() {
		return "reversi";
	}

	@Override
	public double heightAt(int cell) {
		return game.at(cell) == ReversiGame.EMPTY ? 0 : DISC_HEIGHT_PX;
	}

	@Override
	public double pieceHalfWidthPx() {
		return 1.5;
	}

	private static Component colour(boolean black) {
		return Component.translatable(black ? "parlorgames.side.black" : "parlorgames.side.white");
	}

	@Override
	public void click(Player player, int cell, SessionHost host) {
		if (game.isOver()) {
			player.sendOverlayMessage(Component.translatable("parlorgames.msg.game_over", status()));
			return;
		}
		if (!game.isLegal(cell)) {
			player.sendOverlayMessage(Component.translatable("parlorgames.msg.reversi_illegal"));
			return;
		}
		boolean black = game.isBlackToMove();
		int flipped = game.play(cell);
		host.sound(SoundEvents.WOOD.placeSound().orElseThrow().value(), 0.7f, 1.5f);
		if (game.isOver()) {
			host.sound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.0f);
			host.broadcast(status());
		} else if (game.lastWasPass()) {
			host.broadcast(Component.translatable("parlorgames.msg.reversi_pass", colour(!black), colour(black)));
		} else {
			host.broadcast(Component.translatable("parlorgames.msg.reversi_moved", colour(black), flipped, colour(game.isBlackToMove())));
		}
		host.sync();
	}

	@Override
	public Component status() {
		int b = game.count(ReversiGame.BLACK), w = game.count(ReversiGame.WHITE);
		if (game.isOver()) {
			if (b == w) return Component.translatable("parlorgames.msg.reversi_draw", b, w);
			return Component.translatable("parlorgames.msg.reversi_win", colour(b > w), b, w);
		}
		return Component.translatable("parlorgames.msg.reversi_status",
				Component.translatable(game.isBlackToMove() ? "parlorgames.msg.blacks_turn" : "parlorgames.msg.whites_turn"), b, w);
	}

	@Override
	public String save() {
		return game.serialize();
	}

	public static ReversiSession load(String data) {
		ReversiSession s = new ReversiSession();
		s.game = ReversiGame.deserialize(data);
		return s;
	}
}
