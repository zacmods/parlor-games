package com.zacmods.parlorgames.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.zacmods.parlorgames.gomoku.GomokuGame;

/**
 * Five in a Row computer: scores every point near the stones by the lines it would make for
 * itself (attack) and take away from the opponent (defence). Hard and Grandmaster also check the
 * opponent's best reply. Levels: 0 Novice ... 4 Grandmaster.
 */
public final class GomokuAI {
	private GomokuAI() {
	}

	public static int choose(GomokuGame game, int level, Random random) {
		int size = game.size();
		int me = game.isBlackToMove() ? GomokuGame.BLACK : GomokuGame.WHITE;
		int them = me == GomokuGame.BLACK ? GomokuGame.WHITE : GomokuGame.BLACK;
		List<Integer> cands = candidates(game);
		if (cands.isEmpty()) return -1;

		List<long[]> scored = new ArrayList<>();
		for (int p : cands) {
			long s = score(game, p, me) + score(game, p, them) * 95 / 100;
			scored.add(new long[] {p, s});
		}
		scored.sort((a, b) -> Long.compare(b[1], a[1]));

		if (level <= 1) {
			// Novice and Beginner miss things: noise on the scores, and sometimes a random decent move.
			long noise = level == 0 ? 60_000 : 15_000;
			if (level == 0 && random.nextInt(5) == 0) return (int) scored.get(random.nextInt(Math.min(8, scored.size())))[0];
			for (long[] s : scored) {
				if (s[1] < 5_000_000) s[1] += (long) (random.nextDouble() * noise);
			}
			scored.sort((a, b) -> Long.compare(b[1], a[1]));
			return (int) scored.get(0)[0];
		}
		if (level == 2) {
			// Medium: the best-looking point, choosing randomly between near-equal ones.
			for (long[] s : scored) if (s[1] < 5_000_000) s[1] += random.nextInt(600);
			scored.sort((a, b) -> Long.compare(b[1], a[1]));
			return (int) scored.get(0)[0];
		}

		// Hard / Grandmaster: an immediate five, or blocking one, comes first; otherwise look one reply ahead.
		if (scored.get(0)[1] >= 9_000_000 || scored.get(0)[1] >= 180_000) return (int) scored.get(0)[0];
		int limit = Math.min(level >= 4 ? 16 : 8, scored.size());
		long bestValue = Long.MIN_VALUE;
		int best = (int) scored.get(0)[0];
		for (int i = 0; i < limit; i++) {
			int p = (int) scored.get(i)[0];
			GomokuGame after = game.copy();
			after.play(p);
			if (after.isOver()) return p;
			long reply = 0;
			for (int q : candidates(after)) {
				long s = score(after, q, them) + score(after, q, me) * 95 / 100;
				reply = Math.max(reply, s);
			}
			long value = scored.get(i)[1] - reply * 8 / 10 + random.nextInt(50);
			if (value > bestValue) {
				bestValue = value;
				best = p;
			}
		}
		return best;
	}

	/** Empty points within two of any stone (the centre if the board is empty). */
	static List<Integer> candidates(GomokuGame g) {
		int size = g.size();
		List<Integer> out = new ArrayList<>();
		boolean any = false;
		for (int p = 0; p < size * size; p++) if (g.at(p) != GomokuGame.EMPTY) any = true;
		if (!any) {
			out.add((size / 2) * size + size / 2);
			return out;
		}
		for (int p = 0; p < size * size; p++) {
			if (g.at(p) != GomokuGame.EMPTY) continue;
			int r = p / size, c = p % size;
			boolean near = false;
			for (int dr = -2; dr <= 2 && !near; dr++) {
				for (int dc = -2; dc <= 2; dc++) {
					int rr = r + dr, cc = c + dc;
					if (rr >= 0 && rr < size && cc >= 0 && cc < size && g.at(rr * size + cc) != GomokuGame.EMPTY) {
						near = true;
						break;
					}
				}
			}
			if (near) out.add(p);
		}
		return out;
	}

	private static final int[][] DIRS = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};

	/**
	 * Value of the lines {@code colour} would have through {@code p} if it played there: every
	 * five-cell window through the point that has no enemy stones counts, by how many of its own
	 * stones it holds. This also sees broken lines like X_XX.
	 */
	static long score(GomokuGame g, int p, int colour) {
		int size = g.size();
		int r0 = p / size, c0 = p % size;
		long total = 0;
		for (int[] d : DIRS) {
			for (int start = -4; start <= 0; start++) {
				int own = 0;
				boolean blocked = false;
				for (int k = 0; k < 5 && !blocked; k++) {
					int r = r0 + d[0] * (start + k), c = c0 + d[1] * (start + k);
					if (r < 0 || r >= size || c < 0 || c >= size) {
						blocked = true;
					} else {
						int v = (start + k == 0) ? colour : g.at(r * size + c);
						if (v == colour) own++;
						else if (v != GomokuGame.EMPTY) blocked = true;
					}
				}
				if (!blocked) total += windowValue(own);
			}
		}
		return total;
	}

	private static long windowValue(int own) {
		return switch (own) {
			case 5 -> 10_000_000;
			case 4 -> 100_000;
			case 3 -> 3_000;
			case 2 -> 100;
			default -> 5;
		};
	}
}
