package com.zacmods.parlorgames.gomoku;

import com.zacmods.parlorgames.SaveCheck;

/**
 * Five in a Row (freestyle Gomoku), no Minecraft dependencies. Played on a Go board's
 * intersections; Black goes first; five or more stones in a line wins; a full board is a draw.
 */
public final class GomokuGame {
	public static final int EMPTY = 0, BLACK = 1, WHITE = 2;

	private final int size;
	private final int[] board;
	private boolean blackToMove = true;
	private int lastMove = -1;
	private int winner = EMPTY;
	private boolean over = false;
	/** The winning line's cells, for highlighting. */
	private int[] winLine = new int[0];

	public GomokuGame(int size) {
		this.size = size;
		this.board = new int[size * size];
	}

	public GomokuGame copy() {
		GomokuGame c = new GomokuGame(size);
		System.arraycopy(board, 0, c.board, 0, board.length);
		c.blackToMove = blackToMove;
		c.lastMove = lastMove;
		c.winner = winner;
		c.over = over;
		c.winLine = winLine.clone();
		return c;
	}

	public int size() {
		return size;
	}

	public int at(int p) {
		return board[p];
	}

	public boolean isBlackToMove() {
		return blackToMove;
	}

	public int lastMove() {
		return lastMove;
	}

	public boolean isOver() {
		return over;
	}

	/** BLACK, WHITE, or EMPTY (draw / not over). */
	public int winner() {
		return winner;
	}

	public int[] winLine() {
		return winLine.clone();
	}

	public boolean isLegal(int p) {
		return !over && p >= 0 && p < board.length && board[p] == EMPTY;
	}

	public boolean play(int p) {
		if (!isLegal(p)) return false;
		int me = blackToMove ? BLACK : WHITE;
		board[p] = me;
		lastMove = p;
		int[] line = fiveThrough(p, me);
		if (line != null) {
			over = true;
			winner = me;
			winLine = line;
		} else {
			boolean full = true;
			for (int v : board) if (v == EMPTY) full = false;
			if (full) over = true;
		}
		blackToMove = !blackToMove;
		return true;
	}

	private static final int[][] DIRS = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};

	/** Length of the line of {@code colour} through {@code p} in each direction (used by the AI too). */
	public int lineLength(int p, int colour, int dir) {
		int r = p / size, c = p % size;
		int n = 1;
		for (int sign = -1; sign <= 1; sign += 2) {
			int rr = r + DIRS[dir][0] * sign, cc = c + DIRS[dir][1] * sign;
			while (rr >= 0 && rr < size && cc >= 0 && cc < size && board[rr * size + cc] == colour) {
				n++;
				rr += DIRS[dir][0] * sign;
				cc += DIRS[dir][1] * sign;
			}
		}
		return n;
	}

	private int[] fiveThrough(int p, int colour) {
		int r = p / size, c = p % size;
		for (int[] d : DIRS) {
			java.util.List<Integer> cells = new java.util.ArrayList<>();
			cells.add(p);
			for (int sign = -1; sign <= 1; sign += 2) {
				int rr = r + d[0] * sign, cc = c + d[1] * sign;
				while (rr >= 0 && rr < size && cc >= 0 && cc < size && board[rr * size + cc] == colour) {
					cells.add(rr * size + cc);
					rr += d[0] * sign;
					cc += d[1] * sign;
				}
			}
			if (cells.size() >= 5) return cells.stream().mapToInt(Integer::intValue).toArray();
		}
		return null;
	}

	public String serialize() {
		StringBuilder sb = new StringBuilder();
		for (int v : board) sb.append(v);
		StringBuilder wl = new StringBuilder();
		for (int i = 0; i < winLine.length; i++) {
			if (i > 0) wl.append(',');
			wl.append(winLine[i]);
		}
		return size + "|" + sb + "|" + (blackToMove ? 1 : 0) + "|" + lastMove + "|" + winner + "|" + (over ? 1 : 0) + "|" + wl;
	}

	public static GomokuGame deserialize(String s, int expectedSize) {
		try {
			String[] p = s.split("\\|", -1);
			int size = Integer.parseInt(p[0]);
			if (size != expectedSize) return new GomokuGame(expectedSize);
			GomokuGame g = new GomokuGame(size);
			for (int i = 0; i < size * size; i++) g.board[i] = p[1].charAt(i) - '0';
			g.blackToMove = p[2].equals("1");
			g.lastMove = Integer.parseInt(p[3]);
			g.winner = Integer.parseInt(p[4]);
			g.over = p[5].equals("1");
			if (!p[6].isEmpty()) g.winLine = java.util.Arrays.stream(p[6].split(",")).mapToInt(Integer::parseInt).toArray();
			int cells = size * size;
			boolean sane = SaveCheck.allBetween(g.board, EMPTY, WHITE) && SaveCheck.cellOrNone(g.lastMove, cells)
					&& g.winner >= EMPTY && g.winner <= WHITE && g.winLine.length <= size && SaveCheck.cells(g.winLine, cells);
			return sane ? g : new GomokuGame(expectedSize);
		} catch (RuntimeException e) {
			return new GomokuGame(expectedSize);
		}
	}
}
