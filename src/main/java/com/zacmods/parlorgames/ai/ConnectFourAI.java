package com.zacmods.parlorgames.ai;

import java.util.Random;

import com.zacmods.parlorgames.connectfour.ConnectFourGame;

/**
 * Four in a Row computer: negamax with alpha-beta, centre-first move ordering and a score for
 * every window of four cells. Levels: 0 Novice ... 4 Grandmaster.
 */
public final class ConnectFourAI {
	private static final int[] ORDER = {3, 2, 4, 1, 5, 0, 6};
	private static final int WIN = 1_000_000;

	private static final class Timeout extends RuntimeException {
		Timeout() {
			super(null, null, false, false);
		}
	}

	private final long deadline;

	private ConnectFourAI(long deadline) {
		this.deadline = deadline;
	}

	public static int choose(ConnectFourGame game, int level, Random random) {
		int legal = 0;
		for (int c = 0; c < 7; c++) if (game.isLegal(c)) legal++;
		if (legal == 0) return -1;
		if (level <= 0 && random.nextInt(4) == 0) {
			int pick = random.nextInt(legal);
			for (int c = 0; c < 7; c++) if (game.isLegal(c) && pick-- == 0) return c;
		}
		int maxDepth = switch (level) {
			case 0 -> 1;
			case 1 -> 2;
			case 2 -> 4;
			case 3 -> 7;
			default -> 12;
		};
		long budget = switch (level) {
			case 0, 1 -> 300;
			case 2 -> 800;
			case 3 -> 2500;
			default -> 6000;
		};
		int noise = level <= 0 ? 40 : (level == 1 ? 10 : 0);
		ConnectFourAI ai = new ConnectFourAI(System.currentTimeMillis() + budget);
		int best = -1;
		for (int depth = 1; depth <= maxDepth; depth++) {
			int depthBest = -1;
			int alpha = -WIN * 10;
			try {
				for (int col : ORDER) {
					if (!game.isLegal(col)) continue;
					ConnectFourGame c = game.copy();
					c.play(col);
					int s = -ai.negamax(c, depth - 1, -WIN * 10, noise > 0 ? WIN * 10 : -alpha, 1);
					if (noise > 0) s += random.nextInt(noise + 1);
					if (depthBest < 0 || s > alpha) {
						alpha = s;
						depthBest = col;
					}
				}
			} catch (Timeout t) {
				break;
			}
			best = depthBest;
			if (alpha >= WIN / 2) break;
		}
		if (best < 0) {
			for (int col : ORDER) if (game.isLegal(col)) return col;
		}
		return best;
	}

	/** Score from the point of view of the player to move. */
	private int negamax(ConnectFourGame g, int depth, int alpha, int beta, int ply) {
		if (System.currentTimeMillis() > deadline) throw new Timeout();
		if (g.isOver()) {
			// The previous player made the last move; if they won, we lost.
			return g.winner() == ConnectFourGame.EMPTY ? 0 : -(WIN - ply);
		}
		if (depth <= 0) return evaluate(g);
		for (int col : ORDER) {
			if (!g.isLegal(col)) continue;
			ConnectFourGame c = g.copy();
			c.play(col);
			int s = -negamax(c, depth - 1, -beta, -alpha, ply + 1);
			if (s >= beta) return beta;
			if (s > alpha) alpha = s;
		}
		return alpha;
	}

	static int evaluate(ConnectFourGame g) {
		int me = g.isRedToMove() ? ConnectFourGame.RED : ConnectFourGame.GOLD;
		int score = 0;
		for (int r = 0; r < 6; r++) {
			if (g.at(r * 7 + 3) == me) score += 3;
			else if (g.at(r * 7 + 3) != ConnectFourGame.EMPTY) score -= 3;
		}
		int[][] dirs = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};
		for (int r = 0; r < 6; r++) {
			for (int c = 0; c < 7; c++) {
				for (int[] d : dirs) {
					int er = r + 3 * d[0], ec = c + 3 * d[1];
					if (er < 0 || er >= 6 || ec < 0 || ec >= 7) continue;
					int mine = 0, theirs = 0;
					for (int k = 0; k < 4; k++) {
						int v = g.at((r + k * d[0]) * 7 + c + k * d[1]);
						if (v == me) mine++;
						else if (v != ConnectFourGame.EMPTY) theirs++;
					}
					if (theirs == 0) score += mine == 3 ? 5 : (mine == 2 ? 2 : 0);
					if (mine == 0) score -= theirs == 3 ? 4 : (theirs == 2 ? 1 : 0);
				}
			}
		}
		return score;
	}
}
