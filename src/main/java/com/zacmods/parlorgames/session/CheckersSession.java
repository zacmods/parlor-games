package com.zacmods.parlorgames.session;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

import com.zacmods.parlorgames.checkers.CheckersGame;

public final class CheckersSession implements BoardSession {
	public static final double MAN_HEIGHT_PX = 1.0;
	public static final double KING_HEIGHT_PX = 2.0;

	private CheckersGame game = new CheckersGame();
	private int selected = -1;

	public CheckersGame game() {
		return game;
	}

	/** The selected piece; while a multi-jump is in progress this is always the jumping piece. */
	public int selected() {
		return game.jumpingPiece() >= 0 ? game.jumpingPiece() : selected;
	}

	@Override
	public String typeId() {
		return "checkers";
	}

	@Override
	public double heightAt(int square) {
		int p = game.pieceAt(square);
		if (p == 0) return 0;
		return Math.abs(p) == CheckersGame.KING ? KING_HEIGHT_PX : MAN_HEIGHT_PX;
	}

	@Override
	public double pieceHalfWidthPx() {
		return 1.6;
	}

	private boolean own(int piece) {
		return piece != 0 && (piece > 0) == game.isWhiteToMove();
	}

	@Override
	public void click(Player player, int square, SessionHost host) {
		if (game.status().isOver()) {
			player.sendOverlayMessage(Component.translatable("parlorgames.msg.game_over", status()));
			return;
		}

		int jumping = game.jumpingPiece();
		int piece = game.pieceAt(square);

		if (jumping < 0 && own(piece)) {
			if (square == selected) {
				selected = -1;
				host.sync();
				return;
			}
			if (game.targetsFrom(square).isEmpty()) {
				player.sendOverlayMessage(Component.translatable(game.captureAvailable()
						? "parlorgames.msg.must_capture" : "parlorgames.msg.cannot_move"));
				return;
			}
			selected = square;
			host.sound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 0.4f, 1.6f);
			host.sync();
			return;
		}

		int from = selected();
		if (from < 0) {
			if (piece != 0) player.sendOverlayMessage(turnText());
			return;
		}

		List<Integer> targets = game.targetsFrom(from);
		if (!targets.contains(square)) {
			if (jumping >= 0) {
				player.sendOverlayMessage(Component.translatable("parlorgames.msg.keep_jumping"));
			} else {
				player.sendOverlayMessage(Component.translatable("parlorgames.msg.illegal"));
			}
			return;
		}

		boolean white = game.isWhiteToMove();
		boolean jump = Math.abs((square >> 3) - (from >> 3)) == 2;
		int before = Math.abs(game.pieceAt(from));
		game.step(from, square);
		selected = game.jumpingPiece();
		boolean crowned = before == CheckersGame.MAN && Math.abs(game.pieceAt(square)) == CheckersGame.KING;

		host.sound(jump ? SoundEvents.WOOD.hitSound().orElseThrow().value() : SoundEvents.WOOD.placeSound().orElseThrow().value(), 0.7f, jump ? 1.1f : 1.5f);
		if (game.status().isOver()) {
			host.sound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.0f);
			host.broadcast(status());
		} else if (game.jumpingPiece() >= 0) {
			host.broadcast(Component.translatable("parlorgames.msg.keep_jumping"));
		} else {
			Component side = Component.translatable(white ? "parlorgames.side.white" : "parlorgames.side.black");
			Component next = Component.translatable(game.isWhiteToMove() ? "parlorgames.side.white" : "parlorgames.side.black");
			host.broadcast(Component.translatable(crowned ? "parlorgames.msg.checkers_crowned" : "parlorgames.msg.checkers_moved", side, next));
		}
		host.sync();
	}

	private Component turnText() {
		return Component.translatable(game.isWhiteToMove() ? "parlorgames.msg.whites_turn" : "parlorgames.msg.blacks_turn");
	}

	@Override
	public Component status() {
		return switch (game.status()) {
			case WHITE_WINS -> Component.translatable("parlorgames.msg.checkers_win", Component.translatable("parlorgames.side.white"));
			case BLACK_WINS -> Component.translatable("parlorgames.msg.checkers_win", Component.translatable("parlorgames.side.black"));
			case DRAW -> Component.translatable("parlorgames.msg.checkers_draw");
			default -> Component.translatable("parlorgames.msg.checkers_status", turnText());
		};
	}

	@Override
	public String save() {
		return game.serialize() + "#" + selected;
	}

	public static CheckersSession load(String data) {
		CheckersSession s = new CheckersSession();
		try {
			String[] p = data.split("#", -1);
			s.game = CheckersGame.deserialize(p[0]);
			s.selected = Integer.parseInt(p[1]);
		} catch (RuntimeException e) {
			return new CheckersSession();
		}
		return s;
	}
}
