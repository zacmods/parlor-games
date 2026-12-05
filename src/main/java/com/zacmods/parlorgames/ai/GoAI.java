package com.zacmods.parlorgames.ai;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.zacmods.parlorgames.go.GoGame;

/**
 * A heuristic Go player: it captures, escapes ataris, avoids self-atari and filling its own eyes,
 * and otherwise plays toward the boundary between its area and the opponent's. Hard and Grandmaster
 * also check the opponent's capturing replies and, on 9x9 and 13x13, weigh the best candidates with
 * Monte Carlo playouts. It plays a sensible casual game, not a strong one.
 * Levels: 0 Novice (Wood), 1 Beginner (Iron), 2 Medium (Gold), 3 Hard (Diamond), 4 Grandmaster (Netherite).
 */
public final class GoAI {
	/** Returned instead of a point when the computer wants to pass. */
	public static final int PASS = -1;

	/** How much a candidate's playout win rate counts compared with the heuristic score. */
	static double MC_WEIGHT = 20;

	private GoAI() {
	}

	/** Stones {@code who} could capture with one move. */
	private static int bestCapture(GoGame game, int who) {
		int best = 0;
		int n = game.size() * game.size();
		for (int p = 0; p < n; p++) {
			// Only points next to a group in atari can capture.
			boolean candidate = false;
			for (int q : game.neighboursOf(p)) {
				if (game.stoneAt(q) != GoGame.EMPTY && game.stoneAt(q) != who && game.libertiesAt(q) == 1) candidate = true;
			}
			if (!candidate || game.check(p) != GoGame.PlayResult.OK) continue;
			GoGame after = game.copy();
			int before = who == GoGame.BLACK ? game.capturedByBlack() : game.capturedByWhite();
			after.play(p);
			best = Math.max(best, (who == GoGame.BLACK ? after.capturedByBlack() : after.capturedByWhite()) - before);
		}
		return best;
	}

	public static int choose(GoGame game, int level, Random random) {
		int n = game.size() * game.size();
		int me = game.isBlackToMove() ? GoGame.BLACK : GoGame.WHITE;
		double[] influence = influence(game);
		int stones = 0;
		for (int p = 0; p < n; p++) if (game.stoneAt(p) != GoGame.EMPTY) stones++;
		double fill = (double) stones / n;

		List<int[]> scored = new ArrayList<>();
		for (int p = 0; p < n; p++) {
			if (game.check(p) != GoGame.PlayResult.OK) continue;
			double s = score(game, p, me, influence, fill);
			double noise = switch (level) {
				case 0 -> 14;
				case 1 -> 6;
				default -> 1.5;
			};
			s += random.nextDouble() * noise;
			scored.add(new int[] {p, (int) Math.round(s * 100)});
		}
		scored.sort((a, b) -> Integer.compare(b[1], a[1]));

		// Decide about passing from the plain heuristic, before any search adjustments.
		double heuristicBest = scored.isEmpty() ? 0 : scored.get(0)[1] / 100.0;

		if (level >= 3 && !scored.isEmpty()) {
			boolean grandmaster = level >= 4;
			int them = me == GoGame.BLACK ? GoGame.WHITE : GoGame.BLACK;
			int k = Math.min(grandmaster ? 14 : 10, scored.size());
			List<int[]> candidates = new ArrayList<>(scored.subList(0, k));
			// Look at the opponent's best capture in reply to each candidate.
			for (int[] c : candidates) {
				GoGame after = game.copy();
				after.play(c[0]);
				c[1] -= (int) Math.round(bestCapture(after, them) * 1200);
			}
			// On smaller boards, add Monte Carlo playouts as a tie-breaker between similar candidates.
			if (game.size() <= 13) {
				long budget = game.size() <= 9 ? (grandmaster ? 2500 : 1000) : (grandmaster ? 3500 : 1500);
				long deadline = System.currentTimeMillis() + budget;
				GoPlayouts playouts = new GoPlayouts(game.size(), random);
				int[] wins = new int[k];
				int runs = 0;
				while (System.currentTimeMillis() < deadline) {
					for (int i = 0; i < k; i++) wins[i] += playouts.run(game, candidates.get(i)[0], me);
					runs++;
				}
				if (runs > 0) {
					for (int i = 0; i < k; i++) {
						double rate = (double) wins[i] / runs;
						candidates.get(i)[1] += (int) Math.round((rate - 0.5) * MC_WEIGHT * 100);
					}
				}
			}
			candidates.sort((x, y) -> Integer.compare(y[1], x[1]));
			for (int i = 0; i < k; i++) scored.set(i, candidates.get(i));
		}

		boolean opponentPassed = game.passes() > 0;
		if (scored.isEmpty()) return PASS;
		int[] best = scored.get(0);
		double bestValue = heuristicBest;
		if (bestValue < 1.0) return PASS;
		// If the opponent passed and we are ahead with nothing urgent, pass too.
		if (opponentPassed && bestValue < 6.0 && estimatedLead(game, me, influence) > 0) return PASS;
		return best[0];
	}

	/** Heuristic value of playing at {@code p}. */
	private static double score(GoGame game, int p, int me, double[] influence, double fill) {
		int size = game.size();
		int them = me == GoGame.BLACK ? GoGame.WHITE : GoGame.BLACK;
		double s = 0;

		// Liberties of neighbouring groups before the move.
		Set<Integer> ownAtari = new HashSet<>();
		int ownNeighbours = 0, edges = 0;
		for (int q : game.neighboursOf(p)) {
			int st = game.stoneAt(q);
			if (st == me) {
				ownNeighbours++;
				if (game.libertiesAt(q) == 1) ownAtari.addAll(game.group(q));
			}
		}
		edges = 4 - game.neighboursOf(p).size();

		// Don't fill our own eyes.
		if (ownNeighbours + edges == 4 && isEyeLike(game, p, me)) return -50;

		GoGame after = game.copy();
		int capturedBefore = me == GoGame.BLACK ? game.capturedByBlack() : game.capturedByWhite();
		after.play(p);
		int captured = (me == GoGame.BLACK ? after.capturedByBlack() : after.capturedByWhite()) - capturedBefore;
		s += captured * 12;

		int myLibs = after.libertiesAt(p);
		int mySize = after.group(p).size();
		if (myLibs == 1 && captured == 0) s -= 30 + 4 * mySize;
		else if (myLibs == 2 && captured == 0) s -= 2;

		if (!ownAtari.isEmpty()) {
			boolean saved = true;
			for (int q : ownAtari) if (after.stoneAt(q) == me && after.libertiesAt(q) < 2) saved = false;
			if (saved) s += 10 + 3 * ownAtari.size();
		}

		Set<Integer> counted = new HashSet<>();
		for (int q : after.neighboursOf(p)) {
			if (after.stoneAt(q) == them && !counted.contains(q)) {
				List<Integer> g = after.group(q);
				counted.addAll(g);
				int libs = after.libertiesAt(q);
				if (libs == 1) s += 4 + 3 * g.size();
				else if (libs == 2) s += 1;
			}
		}

		// Shape and position.
		int r = p / size, c = p % size;
		int line = Math.min(Math.min(r, c), Math.min(size - 1 - r, size - 1 - c)) + 1;
		if (fill < 0.25) {
			if (line == 1) s -= 6;
			else if (line == 2) s -= 2;
			else if (line == 3 || line == 4) s += 3;
		} else if (line == 1) {
			s -= 1;
		}

		// Play near the boundary between areas, not deep inside our own or the opponent's.
		double inf = influence[p] * (me == GoGame.BLACK ? 1 : -1);
		if (inf > 3) s -= 8;
		else if (inf > 1.5) s -= 3;
		else if (inf < -3) s -= 3;
		else s += 4;

		boolean nearStone = false;
		for (int dr = -2; dr <= 2 && !nearStone; dr++) {
			for (int dc = -2; dc <= 2; dc++) {
				int rr = r + dr, cc = c + dc;
				if (rr >= 0 && rr < size && cc >= 0 && cc < size && game.stoneAt(rr * size + cc) != GoGame.EMPTY) {
					nearStone = true;
					break;
				}
			}
		}
		if (nearStone) s += 1.5;
		return s;
	}

	private static boolean isEyeLike(GoGame game, int p, int me) {
		int size = game.size();
		int r = p / size, c = p % size;
		int bad = 0, diagonals = 0;
		for (int dr = -1; dr <= 1; dr += 2) {
			for (int dc = -1; dc <= 1; dc += 2) {
				int rr = r + dr, cc = c + dc;
				if (rr < 0 || rr >= size || cc < 0 || cc >= size) continue;
				diagonals++;
				int st = game.stoneAt(rr * size + cc);
				if (st != me && st != GoGame.EMPTY) bad++;
			}
		}
		return diagonals == 4 ? bad <= 1 : bad == 0;
	}

	/** Simple influence map: positive = Black's area, negative = White's. */
	public static double[] influence(GoGame game) {
		int size = game.size();
		double[] inf = new double[size * size];
		for (int p = 0; p < inf.length; p++) {
			int st = game.stoneAt(p);
			if (st == GoGame.EMPTY || game.isDead(p)) continue;
			double sign = st == GoGame.BLACK ? 1 : -1;
			int r = p / size, c = p % size;
			for (int dr = -3; dr <= 3; dr++) {
				for (int dc = -3; dc <= 3; dc++) {
					int rr = r + dr, cc = c + dc;
					if (rr < 0 || rr >= size || cc < 0 || cc >= size) continue;
					int d = Math.abs(dr) + Math.abs(dc);
					if (d > 3) continue;
					inf[rr * size + cc] += sign * (4 - d);
				}
			}
		}
		return inf;
	}

	private static double estimatedLead(GoGame game, int me, double[] influence) {
		double black = 0, white = 0;
		for (int p = 0; p < influence.length; p++) {
			int st = game.stoneAt(p);
			if (st == GoGame.BLACK || (st == GoGame.EMPTY && influence[p] > 1)) black++;
			else if (st == GoGame.WHITE || (st == GoGame.EMPTY && influence[p] < -1)) white++;
		}
		white += GoGame.KOMI;
		return me == GoGame.BLACK ? black - white : white - black;
	}

	/**
	 * Guesses which groups are dead at the end of the game: groups with few liberties standing
	 * in the opponent's area. Players can correct it by clicking.
	 */
	public static void markLikelyDead(GoGame game) {
		if (game.phase() != GoGame.Phase.SCORING) return;
		double[] inf = influence(game);
		int n = game.size() * game.size();
		boolean[] seen = new boolean[n];
		for (int p = 0; p < n; p++) {
			if (seen[p] || game.stoneAt(p) == GoGame.EMPTY) continue;
			List<Integer> g = game.group(p);
			for (int q : g) seen[q] = true;
			int colour = game.stoneAt(p);
			double sign = colour == GoGame.BLACK ? 1 : -1;
			double total = 0;
			for (int q : g) total += inf[q] * sign;
			boolean dead = total / g.size() < 0 && game.libertiesAt(p) <= 3;
			if (dead) for (int q : g) game.setDead(q, true);
		}
	}
}
