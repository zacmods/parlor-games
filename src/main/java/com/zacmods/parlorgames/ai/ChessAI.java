package com.zacmods.parlorgames.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.zacmods.parlorgames.chess.ChessGame;

/**
 * A small alpha-beta chess engine: material plus piece-square tables, captures searched to quiet
 * positions, iterative deepening within a time limit.
 * Levels: 0 Novice (Wood), 1 Beginner (Iron), 2 Medium (Gold), 3 Hard (Diamond), 4 Grandmaster (Netherite).
 */
public final class ChessAI {
	private static final int MATE = 100_000;
	private static final int[] VALUE = {0, 100, 320, 330, 500, 900, 0};

	// Piece-square tables from White's point of view, index = rank * 8 + file (rank 0 = White's back rank).
	private static final int[] PAWN_PST = {
			0, 0, 0, 0, 0, 0, 0, 0,
			5, 10, 10, -20, -20, 10, 10, 5,
			5, -5, -10, 0, 0, -10, -5, 5,
			0, 0, 0, 20, 20, 0, 0, 0,
			5, 5, 10, 25, 25, 10, 5, 5,
			10, 10, 20, 30, 30, 20, 10, 10,
			50, 50, 50, 50, 50, 50, 50, 50,
			0, 0, 0, 0, 0, 0, 0, 0};
	private static final int[] KNIGHT_PST = {
			-50, -40, -30, -30, -30, -30, -40, -50,
			-40, -20, 0, 5, 5, 0, -20, -40,
			-30, 5, 10, 15, 15, 10, 5, -30,
			-30, 0, 15, 20, 20, 15, 0, -30,
			-30, 5, 15, 20, 20, 15, 5, -30,
			-30, 0, 10, 15, 15, 10, 0, -30,
			-40, -20, 0, 0, 0, 0, -20, -40,
			-50, -40, -30, -30, -30, -30, -40, -50};
	private static final int[] BISHOP_PST = {
			-20, -10, -10, -10, -10, -10, -10, -20,
			-10, 5, 0, 0, 0, 0, 5, -10,
			-10, 10, 10, 10, 10, 10, 10, -10,
			-10, 0, 10, 10, 10, 10, 0, -10,
			-10, 5, 5, 10, 10, 5, 5, -10,
			-10, 0, 5, 10, 10, 5, 0, -10,
			-10, 0, 0, 0, 0, 0, 0, -10,
			-20, -10, -10, -10, -10, -10, -10, -20};
	private static final int[] ROOK_PST = {
			0, 0, 0, 5, 5, 0, 0, 0,
			-5, 0, 0, 0, 0, 0, 0, -5,
			-5, 0, 0, 0, 0, 0, 0, -5,
			-5, 0, 0, 0, 0, 0, 0, -5,
			-5, 0, 0, 0, 0, 0, 0, -5,
			-5, 0, 0, 0, 0, 0, 0, -5,
			5, 10, 10, 10, 10, 10, 10, 5,
			0, 0, 0, 0, 0, 0, 0, 0};
	private static final int[] QUEEN_PST = {
			-20, -10, -10, -5, -5, -10, -10, -20,
			-10, 0, 5, 0, 0, 0, 0, -10,
			-10, 5, 5, 5, 5, 5, 0, -10,
			0, 0, 5, 5, 5, 5, 0, -5,
			-5, 0, 5, 5, 5, 5, 0, -5,
			-10, 0, 5, 5, 5, 5, 0, -10,
			-10, 0, 0, 0, 0, 0, 0, -10,
			-20, -10, -10, -5, -5, -10, -10, -20};
	private static final int[] KING_PST = {
			20, 30, 10, 0, 0, 10, 30, 20,
			20, 20, 0, 0, 0, 0, 20, 20,
			-10, -20, -20, -20, -20, -20, -20, -10,
			-20, -30, -30, -40, -40, -30, -30, -20,
			-30, -40, -40, -50, -50, -40, -40, -30,
			-30, -40, -40, -50, -50, -40, -40, -30,
			-30, -40, -40, -50, -50, -40, -40, -30,
			-30, -40, -40, -50, -50, -40, -40, -30};
	private static final int[][] PST = {null, PAWN_PST, KNIGHT_PST, BISHOP_PST, ROOK_PST, QUEEN_PST, KING_PST};

	private static final class Timeout extends RuntimeException {
		Timeout() {
			super(null, null, false, false);
		}
	}

	private final long deadline;
	private final Random random;

	private ChessAI(long deadline, Random random) {
		this.deadline = deadline;
		this.random = random;
	}

	/** Picks a move for the side to move, or null if there is none. */
	public static ChessGame.Move choose(ChessGame game, int level, Random random) {
		ChessGame root = game.searchCopy();
		List<ChessGame.Move> moves = root.legalMoves();
		if (moves.isEmpty()) return null;

		if (level <= 0) {
			// Novice: one ply with lots of noise, sometimes a random move.
			if (random.nextInt(5) == 0) return moves.get(random.nextInt(moves.size()));
			ChessAI ai = new ChessAI(Long.MAX_VALUE, random);
			ChessGame.Move best = null;
			int bestScore = Integer.MIN_VALUE;
			for (ChessGame.Move m : moves) {
				ChessGame c = root.searchCopy();
				c.applyFast(m);
				int score = -ai.quiesce(c, -MATE, MATE, 2) + random.nextInt(161) - 80;
				if (score > bestScore) {
					bestScore = score;
					best = m;
				}
			}
			return best;
		}

		int maxDepth = switch (level) {
			case 1 -> 2;
			case 2 -> 3;
			case 3 -> 4;
			default -> 8;
		};
		long budget = switch (level) {
			case 1 -> 400;
			case 2 -> 1000;
			case 3 -> 2500;
			default -> 6000;
		};
		ChessAI ai = new ChessAI(System.currentTimeMillis() + budget, random);
		ChessGame.Move best = moves.get(random.nextInt(moves.size()));
		java.util.Set<ChessGame.Move> repeats = new java.util.HashSet<>();
		for (ChessGame.Move m : moves) if (game.wouldRepeat(m)) repeats.add(m);
		List<ChessGame.Move> ordered = new ArrayList<>(moves);
		// Shuffle first so equally good moves vary between games (the sort below is stable).
		java.util.Collections.shuffle(ordered, random);
		ai.order(root, ordered);
		for (int depth = 1; depth <= maxDepth; depth++) {
			ChessGame.Move depthBest = null;
			int alpha = -MATE - 1;
			try {
				for (ChessGame.Move m : ordered) {
					ChessGame c = root.searchCopy();
					c.applyFast(m);
					int score = -ai.negamax(c, depth - 1, -MATE - 1, -alpha, 1);
					// Repeating an earlier position heads for a draw: avoid it when ahead, accept it when behind.
					if (score > 0 && repeats.contains(m)) score = 0;
					if (score > alpha || depthBest == null) {
						alpha = score;
						depthBest = m;
					}
				}
			} catch (Timeout t) {
				// The previous best move is searched first, so any move that has already beaten it
				// in this unfinished iteration is a safe improvement.
				if (depthBest != null) best = depthBest;
				break;
			}
			best = depthBest;
			// Search the best move first next time.
			ordered.remove(best);
			ordered.add(0, best);
			if (alpha > MATE / 2) break;
		}
		return best;
	}

	private void checkTime() {
		if (System.currentTimeMillis() > deadline) throw new Timeout();
	}

	private int negamax(ChessGame g, int depth, int alpha, int beta, int ply) {
		checkTime();
		if (depth <= 0) return quiesce(g, alpha, beta, 4);
		List<ChessGame.Move> moves = g.legalMoves();
		if (moves.isEmpty()) {
			return g.isInCheck(g.isWhiteToMove()) ? -MATE + ply : 0;
		}
		order(g, moves);
		for (ChessGame.Move m : moves) {
			ChessGame c = g.searchCopy();
			c.applyFast(m);
			int score = -negamax(c, depth - 1, -beta, -alpha, ply + 1);
			if (score >= beta) return beta;
			if (score > alpha) alpha = score;
		}
		return alpha;
	}

	private int quiesce(ChessGame g, int alpha, int beta, int depthLeft) {
		checkTime();
		int standPat = evaluate(g);
		if (standPat >= beta) return beta;
		if (standPat > alpha) alpha = standPat;
		if (depthLeft <= 0) return alpha;
		List<ChessGame.Move> captures = new ArrayList<>();
		for (ChessGame.Move m : g.legalMoves()) {
			if (g.pieceAt(m.to()) != 0 || m.promotion() != 0) captures.add(m);
		}
		order(g, captures);
		for (ChessGame.Move m : captures) {
			ChessGame c = g.searchCopy();
			c.applyFast(m);
			int score = -quiesce(c, -beta, -alpha, depthLeft - 1);
			if (score >= beta) return beta;
			if (score > alpha) alpha = score;
		}
		return alpha;
	}

	/** Captures of valuable pieces by cheap pieces first, then promotions, then the rest. */
	private void order(ChessGame g, List<ChessGame.Move> moves) {
		moves.sort((a, b) -> Integer.compare(orderScore(g, b), orderScore(g, a)));
	}

	private static int orderScore(ChessGame g, ChessGame.Move m) {
		int victim = ChessGame.type(g.pieceAt(m.to()));
		int attacker = ChessGame.type(g.pieceAt(m.from()));
		int score = 0;
		if (victim != 0) score += 10 * VALUE[victim] - VALUE[attacker];
		if (m.promotion() != 0) score += VALUE[m.promotion()];
		return score;
	}

	/** Static evaluation from the point of view of the side to move. */
	static int evaluate(ChessGame g) {
		int score = 0;
		for (int sq = 0; sq < 64; sq++) {
			int p = g.pieceAt(sq);
			if (p == 0) continue;
			int t = ChessGame.type(p);
			int idx = p > 0 ? sq : (7 - ChessGame.rank(sq)) * 8 + ChessGame.file(sq);
			int v = VALUE[t] + PST[t][idx];
			score += p > 0 ? v : -v;
		}
		return g.isWhiteToMove() ? score : -score;
	}
}
