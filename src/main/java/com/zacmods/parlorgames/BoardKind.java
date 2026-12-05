package com.zacmods.parlorgames;

/**
 * The physical boards. A board is {@code blocksX} blocks wide (to the placer's right),
 * {@code blocksZ} deep (forward) and {@code blocksY} tall, divided into {@code cols} x {@code rows}
 * cells. Flat boards have their cells on top; a vertical board (Four in a Row) stands up, with
 * rows counting upward.
 */
public enum BoardKind {
	/** 8x8 board for chess, checkers and Reversi. */
	CHECKERBOARD(0, 2, 2, 1, 8, 8, false, 2),
	GO_9(1, 2, 2, 1, 9, 9, false, 2),
	GO_13(2, 3, 3, 1, 13, 13, false, 2),
	GO_19(3, 4, 4, 1, 19, 19, false, 2),
	/** Two rows of six pits with a store at each end (stores are columns 0 and 7). */
	MANCALA(4, 2, 1, 1, 8, 2, false, 3),
	/** A standing frame, 7 columns by 6 rows. */
	CONNECT_FOUR(5, 2, 1, 2, 7, 6, true, 0);

	public final int id;
	public final int blocksX, blocksZ, blocksY;
	public final int cols, rows;
	public final boolean vertical;
	/** Height of a flat board's playing surface, in pixels. */
	public final int surfacePx;

	BoardKind(int id, int blocksX, int blocksZ, int blocksY, int cols, int rows, boolean vertical, int surfacePx) {
		this.id = id;
		this.blocksX = blocksX;
		this.blocksZ = blocksZ;
		this.blocksY = blocksY;
		this.cols = cols;
		this.rows = rows;
		this.vertical = vertical;
		this.surfacePx = surfacePx;
	}

	public boolean isGo() {
		return this == GO_9 || this == GO_13 || this == GO_19;
	}

	public int partCount() {
		return blocksX * blocksZ * blocksY;
	}

	public int cellCount() {
		return cols * rows;
	}

	public static BoardKind byId(int id) {
		for (BoardKind k : values()) {
			if (k.id == id) return k;
		}
		return CHECKERBOARD;
	}
}
