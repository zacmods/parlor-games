package com.zacmods.parlorgames;

/**
 * Range checks for loaded games. A mini set's game comes from a player's client, so a modified
 * client could send numbers that would crash everyone who sees the set. Anything out of range makes
 * the game load as a fresh one instead.
 */
public final class SaveCheck {
	private SaveCheck() {
	}

	/** A cell index in 0..cells-1, or -1 for "none". */
	public static boolean cellOrNone(int value, int cells) {
		return value >= -1 && value < cells;
	}

	/** Every entry is a cell index in 0..cells-1. */
	public static boolean cells(int[] values, int cells) {
		if (values == null) return false;
		for (int v : values) {
			if (v < 0 || v >= cells) return false;
		}
		return true;
	}

	/** Every entry is in min..max. */
	public static boolean allBetween(int[] values, int min, int max) {
		for (int v : values) {
			if (v < min || v > max) return false;
		}
		return true;
	}
}
