package com.zacmods.parlorgames.mancala;

import com.zacmods.parlorgames.SaveCheck;

/**
 * Mancala (Kalah rules, six pits per side, four seeds per pit), no Minecraft dependencies.
 *
 * <p>Pits 0-5 belong to the near player (left to right as they see it) and 6 is their store
 * (on their right). Pits 7-12 belong to the far player and 13 is their store. Seeds are sown
 * counter-clockwise, skipping the opponent's store. Ending in your own store earns another turn.
 * Ending in an empty pit of your own captures it and the seeds in the opposite pit (if any).
 * When one side's pits are all empty, the other player puts their remaining seeds in their store
 * and the game ends. The near player moves first unless chosen otherwise.
 */
public final class MancalaGame {
	public static final int NEAR_STORE = 6, FAR_STORE = 13;
	public static final int SEEDS_PER_PIT = 4;

	private final int[] pits = new int[14];
	private boolean nearToMove = true;
	private int lastPit = -1;
	private boolean over = false;
	/** What the last move did, for messages: 0 nothing special, 1 extra turn, 2 capture. */
	private int lastEvent = 0;
	private int lastCaptured = 0;

	public MancalaGame() {
		this(true);
	}

	/** A new game; {@code nearFirst} says which side moves first. */
	public MancalaGame(boolean nearFirst) {
		for (int i = 0; i < 14; i++) if (i != NEAR_STORE && i != FAR_STORE) pits[i] = SEEDS_PER_PIT;
		nearToMove = nearFirst;
	}

	public MancalaGame copy() {
		MancalaGame c = new MancalaGame();
		System.arraycopy(pits, 0, c.pits, 0, 14);
		c.nearToMove = nearToMove;
		c.lastPit = lastPit;
		c.over = over;
		c.lastEvent = lastEvent;
		c.lastCaptured = lastCaptured;
		return c;
	}

	public int seeds(int pit) {
		return pits[pit];
	}

	public boolean isNearToMove() {
		return nearToMove;
	}

	public boolean isOver() {
		return over;
	}

	public int lastPit() {
		return lastPit;
	}

	public int lastEvent() {
		return lastEvent;
	}

	public int lastCaptured() {
		return lastCaptured;
	}

	public static boolean isNearPit(int pit) {
		return pit >= 0 && pit <= 5;
	}

	public static boolean isFarPit(int pit) {
		return pit >= 7 && pit <= 12;
	}

	/** 1 = near player won, -1 = far player won, 0 = draw / not over. */
	public int result() {
		if (!over) return 0;
		return Integer.compare(pits[NEAR_STORE], pits[FAR_STORE]);
	}

	public boolean isLegal(int pit) {
		if (over || pits[pit] == 0) return false;
		return nearToMove ? isNearPit(pit) : isFarPit(pit);
	}

	public java.util.List<Integer> legalMoves() {
		java.util.List<Integer> out = new java.util.ArrayList<>();
		for (int i = 0; i < 14; i++) if (isLegal(i)) out.add(i);
		return out;
	}

	public boolean play(int pit) {
		if (!isLegal(pit)) return false;
		boolean near = nearToMove;
		int skip = near ? FAR_STORE : NEAR_STORE;
		int ownStore = near ? NEAR_STORE : FAR_STORE;
		int seeds = pits[pit];
		pits[pit] = 0;
		int i = pit;
		while (seeds > 0) {
			i = (i + 1) % 14;
			if (i == skip) continue;
			pits[i]++;
			seeds--;
		}
		lastPit = i;
		lastEvent = 0;
		lastCaptured = 0;
		boolean ownPit = near ? isNearPit(i) : isFarPit(i);
		if (ownPit && pits[i] == 1) {
			int opposite = 12 - i;
			if (pits[opposite] > 0) {
				lastCaptured = pits[opposite] + 1;
				pits[ownStore] += lastCaptured;
				pits[opposite] = 0;
				pits[i] = 0;
				lastEvent = 2;
			}
		}
		if (i == ownStore) {
			lastEvent = 1;
		} else {
			nearToMove = !nearToMove;
		}
		checkEnd();
		return true;
	}

	private void checkEnd() {
		int near = 0, far = 0;
		for (int i = 0; i <= 5; i++) near += pits[i];
		for (int i = 7; i <= 12; i++) far += pits[i];
		if (near == 0 || far == 0) {
			pits[NEAR_STORE] += near;
			pits[FAR_STORE] += far;
			for (int i = 0; i < 14; i++) if (i != NEAR_STORE && i != FAR_STORE) pits[i] = 0;
			over = true;
		}
	}

	public String serialize() {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 14; i++) {
			if (i > 0) sb.append(',');
			sb.append(pits[i]);
		}
		return sb + "|" + (nearToMove ? 1 : 0) + "|" + lastPit + "|" + (over ? 1 : 0) + "|" + lastEvent + "|" + lastCaptured;
	}

	public static MancalaGame deserialize(String s) {
		MancalaGame g = new MancalaGame();
		if (s == null || s.isEmpty()) return g;
		try {
			String[] p = s.split("\\|", -1);
			String[] n = p[0].split(",");
			for (int i = 0; i < 14; i++) g.pits[i] = Integer.parseInt(n[i]);
			g.nearToMove = p[1].equals("1");
			g.lastPit = Integer.parseInt(p[2]);
			g.over = p[3].equals("1");
			g.lastEvent = Integer.parseInt(p[4]);
			g.lastCaptured = Integer.parseInt(p[5]);
		} catch (RuntimeException e) {
			return new MancalaGame();
		}
		// Seeds are never added or removed, so a real game always holds the 12 pits x 4 it started with.
		long total = 0;
		for (int n : g.pits) {
			if (n < 0) return new MancalaGame();
			total += n;
		}
		boolean sane = total == 12L * SEEDS_PER_PIT && SaveCheck.cellOrNone(g.lastPit, 14) && g.lastEvent >= 0 && g.lastEvent <= 2
				&& g.lastCaptured >= 0 && g.lastCaptured <= 12 * SEEDS_PER_PIT;
		return sane ? g : new MancalaGame();
	}
}
