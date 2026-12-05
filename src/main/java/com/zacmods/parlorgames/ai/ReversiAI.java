package com.zacmods.parlorgames.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.zacmods.parlorgames.reversi.ReversiGame;

/**
 * Reversi computer: minimax with alpha-beta, positional weights (corners good, squares next to
 * corners bad) and mobility. Levels: 0 Novice ... 4 Grandmaster.
 */
public final class ReversiAI {
	private static final int[] WEIGHTS = {
			100, -20, 10, 5, 5, 10, -20, 100,
			-20, -50, -2, -2, -2, -2, -50, -20,
			10, -2, 1, 1, 1, 1, -2, 10,
			5, -2, 1, 0, 0, 1, -2, 5,
			5, -2, 1, 0, 0, 1, -2, 5,
			10, -2, 1, 1, 1, 1, -2, 10,
			-20, -50, -2, -2, -2, -2, -50, -20,
			100, -20, 10, 5, 5, 10, -20, 100};

	private static final class Timeout extends RuntimeException {
		Timeout() {
			super(null, null, false, false);
		}
	}

	private final long deadline;

	private ReversiAI(long deadline) {
		this.deadline = deadline;
	}

	public static int choose(ReversiGame game, int level, Random random) {
		List<Integer> moves = game.legalMoves();
		if (moves.isEmpty()) return -1;
		if (level <= 0 && random.nextInt(5) == 0) return moves.get(random.nextInt(moves.size()));
		int maxDepth = switch (level) {
			case 0 -> 1;
			case 1 -> 2;
			case 2 -> 3;
			case 3 -> 5;
			default -> 9;
		};
		long budget = switch (level) {
			case 0, 1 -> 400;
			case 2 -> 1000;
			case 3 -> 2500;
			default -> 6000;
		};
		int noise = level <= 0 ? 60 : (level == 1 ? 15 : 0);
		boolean black = game.isBlackToMove();
		ReversiAI ai = new ReversiAI(System.currentTimeMillis() + budget);
		List<Integer> ordered = new ArrayList<>(moves);
		Collections.shuffle(ordered, random);
		int best = ordered.get(0);
		for (int depth = 1; depth <= maxDepth; depth++) {
			Integer depthBest = null;
			int bestScore = Integer.MIN_VALUE;
			try {
				for (int m : ordered) {
					ReversiGame c = game.copy();
					c.play(m);
					int score = ai.minimax(c, depth - 1, Integer.MIN_VALUE + 1, Integer.MAX_VALUE - 1);
					if (!black) score = -score;
					if (noise > 0) score += random.nextInt(noise + 1);
					if (depthBest == null || score > bestScore) {
						bestScore = score;
						depthBest = m;
					}
				}
			} catch (Timeout t) {
				break;
			}
			best = depthBest;
			ordered.remove(Integer.valueOf(best));
			ordered.add(0, best);
		}
		return best;
	}

	/** Score from Black's point of view. */
	private int minimax(ReversiGame g, int depth, int alpha, int beta) {
		if (System.currentTimeMillis() > deadline) throw new Timeout();
		if (g.isOver()) return (g.count(ReversiGame.BLACK) - g.count(ReversiGame.WHITE)) * 1000;
		if (depth <= 0) return evaluate(g);
		boolean max = g.isBlackToMove();
		for (int m : g.legalMoves()) {
			ReversiGame c = g.copy();
			c.play(m);
			int s = minimax(c, depth - 1, alpha, beta);
			if (max) alpha = Math.max(alpha, s);
			else beta = Math.min(beta, s);
			if (alpha >= beta) break;
		}
		return max ? alpha : beta;
	}

	static int evaluate(ReversiGame g) {
		int score = 0;
		for (int i = 0; i < 64; i++) {
			int v = g.at(i);
			if (v == ReversiGame.BLACK) score += WEIGHTS[i];
			else if (v == ReversiGame.WHITE) score -= WEIGHTS[i];
		}
		int mobility = g.legalMoves().size();
		score += (g.isBlackToMove() ? mobility : -mobility) * 5;
		return score;
	}
}
