package com.zacmods.parlorgames.session;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

import com.zacmods.parlorgames.chess.ChessGame;

public final class ChessSession implements BoardSession {
	/** Height of each piece type in pixels, indexed by piece type. */
	public static final double[] PIECE_HEIGHT_PX = {0, 3.7, 4.6, 5.2, 4.7, 5.6, 7.0};
	/** Piece types offered by the promotion picker, nearest the promotion square first. */
	public static final int[] PROMOTION_CHOICES = {ChessGame.QUEEN, ChessGame.KNIGHT, ChessGame.ROOK, ChessGame.BISHOP};

	private ChessGame game = new ChessGame();
	private int selected = -1;
	private int promoFrom = -1;
	private int promoTo = -1;

	public ChessGame game() {
		return game;
	}

	public int selected() {
		return selected;
	}

	public int promoTo() {
		return promoTo;
	}

	@Override
	public String typeId() {
		return "chess";
	}

	/** Squares of the promotion picker, matching {@link #PROMOTION_CHOICES}. */
	public static int[] promotionSquares(int to) {
		int file = ChessGame.file(to);
		boolean white = ChessGame.rank(to) == 7;
		int[] squares = new int[4];
		for (int i = 0; i < 4; i++) {
			squares[i] = ChessGame.square(file, white ? 7 - i : i);
		}
		return squares;
	}

	@Override
	public double heightAt(int square) {
		if (promoTo >= 0) {
			int[] squares = promotionSquares(promoTo);
			for (int i = 0; i < 4; i++) {
				if (squares[i] == square) return PIECE_HEIGHT_PX[PROMOTION_CHOICES[i]];
			}
		}
		int piece = game.pieceAt(square);
		return piece == 0 ? 0 : PIECE_HEIGHT_PX[ChessGame.type(piece)];
	}

	@Override
	public double pieceHalfWidthPx() {
		return 1.5;
	}

	@Override
	public void click(Player player, int square, SessionHost host) {
		if (game.status().isOver()) {
			player.sendOverlayMessage(Component.translatable("parlorgames.msg.game_over", status()));
			return;
		}

		if (promoTo >= 0) {
			int[] squares = promotionSquares(promoTo);
			for (int i = 0; i < 4; i++) {
				if (squares[i] == square) {
					ChessGame.Move move = game.findLegal(promoFrom, promoTo, PROMOTION_CHOICES[i]);
					promoFrom = promoTo = -1;
					if (move != null) playMove(move, host);
					host.sync();
					return;
				}
			}
			// Clicked elsewhere: cancel the promotion and keep the pawn selected.
			promoFrom = promoTo = -1;
			host.sync();
			return;
		}

		int piece = game.pieceAt(square);
		boolean ownPiece = piece != 0 && ChessGame.isWhite(piece) == game.isWhiteToMove();

		if (selected < 0 || ownPiece) {
			if (ownPiece && square != selected) {
				selected = square;
				host.sound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 0.4f, 1.6f);
				host.sync();
			} else if (ownPiece) {
				selected = -1;
				host.sync();
			} else if (piece != 0) {
				player.sendOverlayMessage(turnText());
			}
			return;
		}

		if (square == selected) {
			selected = -1;
			host.sync();
			return;
		}

		ChessGame.Move move = game.findLegal(selected, square, 0);
		if (move == null) {
			player.sendOverlayMessage(Component.translatable("parlorgames.msg.illegal"));
			return;
		}

		if (game.isPromotionMove(selected, square)) {
			promoFrom = selected;
			promoTo = square;
			host.sync();
			return;
		}

		playMove(move, host);
		host.sync();
	}

	private Component turnText() {
		return Component.translatable(game.isWhiteToMove() ? "parlorgames.msg.whites_turn" : "parlorgames.msg.blacks_turn");
	}

	private void playMove(ChessGame.Move move, SessionHost host) {
		boolean white = game.isWhiteToMove();
		boolean capture = game.pieceAt(move.to()) != 0
				|| (ChessGame.type(game.pieceAt(move.from())) == ChessGame.PAWN && ChessGame.file(move.from()) != ChessGame.file(move.to()));
		game.play(move);
		selected = -1;

		if (game.status().isOver()) {
			host.sound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.0f);
			host.broadcast(status());
			return;
		}
		Component side = Component.translatable(white ? "parlorgames.side.white" : "parlorgames.side.black");
		Component next = Component.translatable(game.isWhiteToMove() ? "parlorgames.side.white" : "parlorgames.side.black");
		String moveText = ChessGame.squareName(move.from()) + " → " + ChessGame.squareName(move.to());
		String key = game.isInCheck(game.isWhiteToMove()) ? "parlorgames.msg.moved_check" : "parlorgames.msg.moved";
		host.sound(capture ? SoundEvents.WOOD.hitSound().orElseThrow().value() : SoundEvents.WOOD.placeSound().orElseThrow().value(), 0.7f, capture ? 1.1f : 1.5f);
		host.broadcast(Component.translatable(key, side, moveText, next));
	}

	@Override
	public Component status() {
		return switch (game.status()) {
			case CHECKMATE -> Component.translatable("parlorgames.msg.checkmate",
					Component.translatable(game.isWhiteToMove() ? "parlorgames.side.black" : "parlorgames.side.white"));
			case STALEMATE -> Component.translatable("parlorgames.msg.stalemate");
			case DRAW_FIFTY_MOVES -> Component.translatable("parlorgames.msg.draw_fifty");
			case DRAW_REPETITION -> Component.translatable("parlorgames.msg.draw_repetition");
			case DRAW_MATERIAL -> Component.translatable("parlorgames.msg.draw_material");
			default -> Component.translatable("parlorgames.msg.chess_status", turnText());
		};
	}

	@Override
	public String save() {
		return game.serialize() + "#" + selected + "#" + promoFrom + "#" + promoTo;
	}

	public static ChessSession load(String data) {
		ChessSession s = new ChessSession();
		try {
			String[] p = data.split("#", -1);
			s.game = ChessGame.deserialize(p[0]);
			s.selected = Integer.parseInt(p[1]);
			s.promoFrom = Integer.parseInt(p[2]);
			s.promoTo = Integer.parseInt(p[3]);
		} catch (RuntimeException e) {
			return new ChessSession();
		}
		return s;
	}
}
