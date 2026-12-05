package com.zacmods.parlorgames.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.zacmods.parlorgames.mancala.MancalaGame;

/**
 * Mancala computer: minimax with alpha-beta on the store difference (extra turns are handled
 * naturally because the same player simply moves again). Levels: 0 Novice ... 4 Grandmaster.
 */
public final class MancalaAI {
	private static final class Timeout extends RuntimeException {
		Timeout() {
			super(null, null, false, false);
		}
	}

	private final long deadline;

	private MancalaAI(long deadline) {
		this.deadline = deadline;
	}

	public static int choose(MancalaGame game, int level, Random random) {
		List<Integer> moves = game.legalMoves();
		if (moves.isEmpty()) return -1;
		if (level <= 0 && random.nextInt(4) == 0) return moves.get(random.nextInt(moves.size()));
		int maxDepth = switch (level) {
			case 0 -> 1;
			case 1 -> 2;
			case 2 -> 4;
			case 3 -> 8;
			default -> 16;
		};
		long budget = switch (level) {
			case 0, 1 -> 300;
			case 2 -> 800;
			case 3 -> 2500;
			default -> 6000;
		};
		int noise = level <= 0 ? 4 : (level == 1 ? 2 : 0);
		boolean near = game.isNearToMove();
		MancalaAI ai = new MancalaAI(System.currentTimeMillis() + budget);
		List<Integer> ordered = new ArrayList<>(moves);
		Collections.shuffle(ordered, random);
		int best = ordered.get(0);
		for (int depth = 1; depth <= maxDepth; depth++) {
			Integer depthBest = null;
			int bestScore = Integer.MIN_VALUE;
			try {
				for (int m : ordered) {
					MancalaGame c = game.copy();
					c.play(m);
					int s = ai.minimax(c, depth - 1, Integer.MIN_VALUE + 1, Integer.MAX_VALUE - 1);
					if (!near) s = -s;
					if (noise > 0) s += random.nextInt(noise + 1);
					if (depthBest == null || s > bestScore) {
						bestScore = s;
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

	/** Score from the near player's point of view. */
	private int minimax(MancalaGame g, int depth, int alpha, int beta) {
		if (System.currentTimeMillis() > deadline) throw new Timeout();
		int diff = g.seeds(MancalaGame.NEAR_STORE) - g.seeds(MancalaGame.FAR_STORE);
		if (g.isOver()) return diff * 100;
		if (depth <= 0) return diff * 4 + sideSeeds(g, true) - sideSeeds(g, false);
		boolean max = g.isNearToMove();
		for (int m : g.legalMoves()) {
			MancalaGame c = g.copy();
			c.play(m);
			int s = minimax(c, depth - 1, alpha, beta);
			if (max) alpha = Math.max(alpha, s);
			else beta = Math.min(beta, s);
			if (alpha >= beta) break;
		}
		return max ? alpha : beta;
	}

	private static int sideSeeds(MancalaGame g, boolean near) {
		int n = 0;
		for (int i = near ? 0 : 7, end = near ? 5 : 12; i <= end; i++) n += g.seeds(i);
		return n;
	}
}
