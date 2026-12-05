package com.zacmods.parlorgames.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.zacmods.parlorgames.checkers.CheckersGame;

/**
 * Alpha-beta checkers engine over complete moves (a multi-jump counts as one move).
 * Levels: 0 Novice (Wood), 1 Beginner (Iron), 2 Medium (Gold), 3 Hard (Diamond), 4 Grandmaster (Netherite).
 */
public final class CheckersAI {
	private static final int WIN = 100_000;

	/** A complete move: the squares visited, starting with the piece's square. */
	public record Line(List<Integer> path, CheckersGame result) {
	}

	private static final class Timeout extends RuntimeException {
		Timeout() {
			super(null, null, false, false);
		}
	}

	private final long deadline;

	private CheckersAI(long deadline) {
		this.deadline = deadline;
	}

	/** All complete moves for the side to move. */
	public static List<Line> lines(CheckersGame g) {
		List<Line> out = new ArrayList<>();
		for (int sq = 0; sq < 64; sq++) {
			if (!g.targetsFrom(sq).isEmpty()) {
				List<Integer> path = new ArrayList<>();
				path.add(sq);
				expand(g, sq, path, out);
			}
		}
		return out;
	}

	private static void expand(CheckersGame g, int from, List<Integer> path, List<Line> out) {
		for (int to : g.targetsFrom(from)) {
			CheckersGame c = g.copy();
			c.step(from, to);
			List<Integer> next = new ArrayList<>(path);
			next.add(to);
			if (c.jumpingPiece() >= 0) {
				expand(c, to, next, out);
			} else {
				out.add(new Line(next, c));
			}
		}
	}

	/** Picks a complete move (list of squares) for the side to move, or null if there is none. */
	public static List<Integer> choose(CheckersGame game, int level, Random random) {
		List<Line> lines = lines(game);
		if (lines.isEmpty()) return null;
		if (level <= 0 && random.nextInt(4) == 0) return lines.get(random.nextInt(lines.size())).path();

		int maxDepth = switch (level) {
			case 0 -> 2;
			case 1 -> 3;
			case 2 -> 5;
			case 3 -> 9;
			default -> 20;
		};
		long budget = switch (level) {
			case 0 -> 300;
			case 1 -> 400;
			case 2 -> 800;
			case 3 -> 2500;
			default -> 6000;
		};
		int noise = level <= 0 ? 60 : (level == 1 ? 25 : 0);
		CheckersAI ai = new CheckersAI(System.currentTimeMillis() + budget);
		List<Line> ordered = new ArrayList<>(lines);
		java.util.Collections.shuffle(ordered, random);
		Line best = ordered.get(random.nextInt(ordered.size()));
		for (int depth = 1; depth <= maxDepth; depth++) {
			try {
				Line depthBest = null;
				int alpha = -WIN - 1;
				for (Line l : ordered) {
					int score;
					if (noise > 0) {
						// Lower levels: full-window search so the added noise can't corrupt the pruning bounds.
						score = -ai.negamax(l.result(), depth - 1, -WIN - 1, WIN + 1, 1) + random.nextInt(noise + 1);
					} else {
						score = -ai.negamax(l.result(), depth - 1, -WIN - 1, -alpha, 1);
					}
					if (depthBest == null || score > alpha) {
						alpha = score;
						depthBest = l;
					}
				}
				best = depthBest;
				ordered.remove(best);
				ordered.add(0, best);
				if (alpha > WIN / 2) break;
			} catch (Timeout t) {
				break;
			}
		}
		return best.path();
	}

	private int negamax(CheckersGame g, int depth, int alpha, int beta, int ply) {
		if (System.currentTimeMillis() > deadline) throw new Timeout();
		switch (g.status()) {
			case WHITE_WINS -> {
				return g.isWhiteToMove() ? WIN - ply : -WIN + ply;
			}
			case BLACK_WINS -> {
				return g.isWhiteToMove() ? -WIN + ply : WIN - ply;
			}
			case DRAW -> {
				return 0;
			}
			default -> {
			}
		}
		if (depth <= 0) return evaluate(g);
		List<Line> lines = lines(g);
		if (lines.isEmpty()) return -WIN + ply;
		for (Line l : lines) {
			int score = -negamax(l.result(), depth - 1, -beta, -alpha, ply + 1);
			if (score >= beta) return beta;
			if (score > alpha) alpha = score;
		}
		return alpha;
	}

	/** Static evaluation from the point of view of the side to move. */
	static int evaluate(CheckersGame g) {
		int score = 0;
		for (int sq = 0; sq < 64; sq++) {
			int p = g.pieceAt(sq);
			if (p == 0) continue;
			int rank = sq >> 3, file = sq & 7;
			int v;
			if (Math.abs(p) == CheckersGame.KING) {
				v = 175 + (3 - Math.abs(3 - file)) * 2 + (3 - Math.abs(3 - rank)) * 2;
			} else {
				int advance = p > 0 ? rank : 7 - rank;
				boolean backRow = advance == 0;
				v = 100 + advance * 4 + (backRow ? 8 : 0) + (file >= 2 && file <= 5 ? 3 : 0);
			}
			score += p > 0 ? v : -v;
		}
		return g.isWhiteToMove() ? score : -score;
	}
}
