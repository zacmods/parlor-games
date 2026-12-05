package com.zacmods.parlorgames.go;

import com.zacmods.parlorgames.SaveCheck;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The game of Go with no Minecraft dependencies.
 *
 * <p>Points are numbered row * size + col; row 0 is the side nearest the board's front. Black plays
 * first. Suicide is illegal and simple ko is enforced. Two passes in a row start scoring: players
 * mark dead groups, then accept. Scoring is area scoring (stones on the board plus surrounded
 * empty points) with komi for White.
 */
public final class GoGame {
	public static final int EMPTY = 0, BLACK = 1, WHITE = 2;
	public static final double KOMI = 7.5;

	public enum Phase { PLAYING, SCORING, FINISHED }

	public enum PlayResult { OK, OCCUPIED, KO, SUICIDE, NOT_PLAYING }

	private final int size;
	private final int[] stones;
	private final boolean[] dead;
	private boolean blackToMove = true;
	private int koPoint = -1;
	private int passes = 0;
	/** Last point played, -1 for none, -2 for a pass. */
	private int lastMove = -1;
	private Phase phase = Phase.PLAYING;
	private int capturedByBlack = 0, capturedByWhite = 0;
	/** Final result once finished: winner colour (0 = none), whether by resignation, and the margin. */
	private int winner = EMPTY;
	private boolean byResignation = false;
	private double margin = 0;

	public GoGame(int size) {
		this.size = size;
		this.stones = new int[size * size];
		this.dead = new boolean[size * size];
	}

	public GoGame copy() {
		GoGame c = new GoGame(size);
		System.arraycopy(stones, 0, c.stones, 0, stones.length);
		System.arraycopy(dead, 0, c.dead, 0, dead.length);
		c.blackToMove = blackToMove;
		c.koPoint = koPoint;
		c.passes = passes;
		c.lastMove = lastMove;
		c.phase = phase;
		c.capturedByBlack = capturedByBlack;
		c.capturedByWhite = capturedByWhite;
		c.winner = winner;
		c.byResignation = byResignation;
		c.margin = margin;
		return c;
	}

	/** Number of liberties of the group at {@code p} (0 for an empty point). */
	public int libertiesAt(int p) {
		return stones[p] == EMPTY ? 0 : liberties(group(p));
	}

	/** The orthogonal neighbours of a point. */
	public List<Integer> neighboursOf(int p) {
		return neighbours(p);
	}

	/** Sets a stone's dead mark directly (used by automatic dead-stone guessing). */
	public void setDead(int p, boolean value) {
		if (phase == Phase.SCORING && stones[p] != EMPTY) dead[p] = value;
	}

	public int passes() {
		return passes;
	}

	public int size() {
		return size;
	}

	public int stoneAt(int p) {
		return stones[p];
	}

	public boolean isDead(int p) {
		return dead[p];
	}

	public boolean isBlackToMove() {
		return blackToMove;
	}

	public int lastMove() {
		return lastMove;
	}

	public Phase phase() {
		return phase;
	}

	public int capturedByBlack() {
		return capturedByBlack;
	}

	public int capturedByWhite() {
		return capturedByWhite;
	}

	public int winner() {
		return winner;
	}

	public boolean byResignation() {
		return byResignation;
	}

	public double margin() {
		return margin;
	}

	public int koPoint() {
		return koPoint;
	}

	// ---------------------------------------------------------------- helpers

	private List<Integer> neighbours(int p) {
		List<Integer> n = new ArrayList<>(4);
		int r = p / size, c = p % size;
		if (r > 0) n.add(p - size);
		if (r < size - 1) n.add(p + size);
		if (c > 0) n.add(p - 1);
		if (c < size - 1) n.add(p + 1);
		return n;
	}

	/** The group containing {@code p} (same colour, connected). */
	public List<Integer> group(int p) {
		List<Integer> out = new ArrayList<>();
		int colour = stones[p];
		if (colour == EMPTY) return out;
		boolean[] seen = new boolean[stones.length];
		Deque<Integer> stack = new ArrayDeque<>();
		stack.push(p);
		seen[p] = true;
		while (!stack.isEmpty()) {
			int q = stack.pop();
			out.add(q);
			for (int n : neighbours(q)) {
				if (!seen[n] && stones[n] == colour) {
					seen[n] = true;
					stack.push(n);
				}
			}
		}
		return out;
	}

	private int liberties(List<Integer> group) {
		boolean[] seen = new boolean[stones.length];
		int count = 0;
		for (int q : group) {
			for (int n : neighbours(q)) {
				if (stones[n] == EMPTY && !seen[n]) {
					seen[n] = true;
					count++;
				}
			}
		}
		return count;
	}

	// ---------------------------------------------------------------- playing

	/** Checks a move without playing it. */
	public PlayResult check(int p) {
		if (phase != Phase.PLAYING) return PlayResult.NOT_PLAYING;
		if (stones[p] != EMPTY) return PlayResult.OCCUPIED;
		if (p == koPoint) return PlayResult.KO;
		int me = blackToMove ? BLACK : WHITE;
		stones[p] = me;
		boolean captures = false;
		for (int n : neighbours(p)) {
			if (stones[n] != EMPTY && stones[n] != me && liberties(group(n)) == 0) captures = true;
		}
		boolean suicide = !captures && liberties(group(p)) == 0;
		stones[p] = EMPTY;
		return suicide ? PlayResult.SUICIDE : PlayResult.OK;
	}

	public PlayResult play(int p) {
		PlayResult r = check(p);
		if (r != PlayResult.OK) return r;
		int me = blackToMove ? BLACK : WHITE;
		stones[p] = me;
		int captured = 0;
		int lastCaptured = -1;
		for (int n : neighbours(p)) {
			if (stones[n] != EMPTY && stones[n] != me) {
				List<Integer> g = group(n);
				if (liberties(g) == 0) {
					for (int q : g) {
						stones[q] = EMPTY;
						captured++;
						lastCaptured = q;
					}
				}
			}
		}
		if (me == BLACK) capturedByBlack += captured;
		else capturedByWhite += captured;

		List<Integer> mine = group(p);
		koPoint = (captured == 1 && mine.size() == 1 && liberties(mine) == 1) ? lastCaptured : -1;
		passes = 0;
		lastMove = p;
		blackToMove = !blackToMove;
		return PlayResult.OK;
	}

	public void pass() {
		if (phase != Phase.PLAYING) return;
		passes++;
		koPoint = -1;
		lastMove = -2;
		blackToMove = !blackToMove;
		if (passes >= 2) {
			phase = Phase.SCORING;
			java.util.Arrays.fill(dead, false);
		}
	}

	public void resign(int colour) {
		if (phase == Phase.FINISHED) return;
		phase = Phase.FINISHED;
		winner = colour == BLACK ? WHITE : BLACK;
		byResignation = true;
		margin = 0;
	}

	/** During scoring, marks or unmarks the whole group at {@code p} as dead. */
	public boolean toggleDead(int p) {
		if (phase != Phase.SCORING || stones[p] == EMPTY) return false;
		boolean value = !dead[p];
		for (int q : group(p)) dead[q] = value;
		return true;
	}

	/** Leaves scoring and continues the game (e.g. players disagree about dead stones). */
	public void resume() {
		if (phase != Phase.SCORING) return;
		phase = Phase.PLAYING;
		passes = 0;
		java.util.Arrays.fill(dead, false);
	}

	/** Ends the game with the current score. */
	public void accept() {
		if (phase != Phase.SCORING) return;
		double[] s = score();
		phase = Phase.FINISHED;
		byResignation = false;
		double diff = s[0] - s[1];
		winner = diff > 0 ? BLACK : (diff < 0 ? WHITE : EMPTY);
		margin = Math.abs(diff);
	}

	/**
	 * Owner of each point for scoring: BLACK or WHITE for living stones and their territory,
	 * EMPTY for neutral points. Dead stones count as empty and go to whoever surrounds them.
	 */
	public int[] ownership() {
		int[] owner = new int[stones.length];
		boolean[] seen = new boolean[stones.length];
		for (int p = 0; p < stones.length; p++) {
			if (stones[p] != EMPTY && !dead[p]) {
				owner[p] = stones[p];
				continue;
			}
			if (seen[p]) continue;
			// Flood fill a region of empty points and dead stones.
			List<Integer> region = new ArrayList<>();
			boolean touchesBlack = false, touchesWhite = false;
			Deque<Integer> stack = new ArrayDeque<>();
			stack.push(p);
			seen[p] = true;
			while (!stack.isEmpty()) {
				int q = stack.pop();
				region.add(q);
				for (int n : neighbours(q)) {
					boolean alive = stones[n] != EMPTY && !dead[n];
					if (alive) {
						if (stones[n] == BLACK) touchesBlack = true;
						else touchesWhite = true;
					} else if (!seen[n]) {
						seen[n] = true;
						stack.push(n);
					}
				}
			}
			int regionOwner = touchesBlack && !touchesWhite ? BLACK : (touchesWhite && !touchesBlack ? WHITE : EMPTY);
			for (int q : region) owner[q] = regionOwner;
		}
		return owner;
	}

	/** Area score: {black, white including komi}. */
	public double[] score() {
		int black = 0, white = 0;
		for (int o : ownership()) {
			if (o == BLACK) black++;
			else if (o == WHITE) white++;
		}
		return new double[] {black, white + KOMI};
	}

	// ---------------------------------------------------------------- saving

	public String serialize() {
		StringBuilder st = new StringBuilder(), dd = new StringBuilder();
		for (int p = 0; p < stones.length; p++) {
			st.append(stones[p]);
			dd.append(dead[p] ? '1' : '0');
		}
		return size + "|" + st + "|" + dd + "|" + (blackToMove ? 1 : 0) + "|" + koPoint + "|" + passes + "|" + lastMove
				+ "|" + phase.name() + "|" + capturedByBlack + "|" + capturedByWhite + "|" + winner + "|"
				+ (byResignation ? 1 : 0) + "|" + margin;
	}

	public static GoGame deserialize(String s, int expectedSize) {
		try {
			String[] p = s.split("\\|", -1);
			int size = Integer.parseInt(p[0]);
			if (size != expectedSize) return new GoGame(expectedSize);
			GoGame g = new GoGame(size);
			for (int i = 0; i < size * size; i++) {
				g.stones[i] = p[1].charAt(i) - '0';
				g.dead[i] = p[2].charAt(i) == '1';
			}
			g.blackToMove = p[3].equals("1");
			g.koPoint = Integer.parseInt(p[4]);
			g.passes = Integer.parseInt(p[5]);
			g.lastMove = Integer.parseInt(p[6]);
			g.phase = Phase.valueOf(p[7]);
			g.capturedByBlack = Integer.parseInt(p[8]);
			g.capturedByWhite = Integer.parseInt(p[9]);
			g.winner = Integer.parseInt(p[10]);
			g.byResignation = p[11].equals("1");
			g.margin = Double.parseDouble(p[12]);
			int cells = size * size;
			boolean sane = SaveCheck.allBetween(g.stones, EMPTY, WHITE) && SaveCheck.cellOrNone(g.koPoint, cells)
					&& (g.lastMove == -2 || SaveCheck.cellOrNone(g.lastMove, cells)) && g.passes >= 0
					&& g.winner >= EMPTY && g.winner <= WHITE && g.capturedByBlack >= 0 && g.capturedByWhite >= 0
					&& Double.isFinite(g.margin);
			return sane ? g : new GoGame(expectedSize);
		} catch (RuntimeException e) {
			return new GoGame(expectedSize);
		}
	}

	/** Star points (hoshi) for drawing the board. */
	public static int[] starPoints(int size) {
		int[] lines = switch (size) {
			case 9 -> new int[] {2, 4, 6};
			case 13 -> new int[] {3, 6, 9};
			case 19 -> new int[] {3, 9, 15};
			default -> new int[0];
		};
		if (size == 9) {
			return new int[] {2 * 9 + 2, 2 * 9 + 6, 6 * 9 + 2, 6 * 9 + 6, 4 * 9 + 4};
		}
		int[] out = new int[lines.length * lines.length];
		int i = 0;
		for (int r : lines) for (int c : lines) out[i++] = r * size + c;
		return out;
	}
}
