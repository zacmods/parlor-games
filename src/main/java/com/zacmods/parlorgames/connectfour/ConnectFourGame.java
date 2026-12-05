package com.zacmods.parlorgames.connectfour;

import com.zacmods.parlorgames.SaveCheck;

/**
 * Four in a Row on a 7-wide, 6-tall frame, no Minecraft dependencies. Cells are row * 7 + col with
 * row 0 at the bottom. Red goes first. Four in a row in any direction wins; a full frame is a draw.
 */
public final class ConnectFourGame {
	public static final int COLS = 7, ROWS = 6;
	public static final int EMPTY = 0, RED = 1, GOLD = 2;

	private final int[] board = new int[COLS * ROWS];
	private boolean redToMove = true;
	private int lastMove = -1;
	private int winner = EMPTY;
	private boolean over = false;
	private int[] winLine = new int[0];
	private int moves = 0;

	public ConnectFourGame copy() {
		ConnectFourGame c = new ConnectFourGame();
		System.arraycopy(board, 0, c.board, 0, board.length);
		c.redToMove = redToMove;
		c.lastMove = lastMove;
		c.winner = winner;
		c.over = over;
		c.winLine = winLine.clone();
		c.moves = moves;
		return c;
	}

	public int at(int cell) {
		return board[cell];
	}

	public boolean isRedToMove() {
		return redToMove;
	}

	public int lastMove() {
		return lastMove;
	}

	public boolean isOver() {
		return over;
	}

	public int winner() {
		return winner;
	}

	public int[] winLine() {
		return winLine.clone();
	}

	public int moveCount() {
		return moves;
	}

	/** The row a disc dropped in this column would land in, or -1 if the column is full. */
	public int dropRow(int col) {
		if (col < 0 || col >= COLS) return -1;
		for (int r = 0; r < ROWS; r++) if (board[r * COLS + col] == EMPTY) return r;
		return -1;
	}

	public boolean isLegal(int col) {
		return !over && dropRow(col) >= 0;
	}

	/** Drops a disc. Returns the cell it landed in, or -1 if illegal. */
	public int play(int col) {
		if (!isLegal(col)) return -1;
		int row = dropRow(col);
		int cell = row * COLS + col;
		int me = redToMove ? RED : GOLD;
		board[cell] = me;
		lastMove = cell;
		moves++;
		int[] line = fourThrough(row, col, me);
		if (line != null) {
			over = true;
			winner = me;
			winLine = line;
		} else if (moves == COLS * ROWS) {
			over = true;
		}
		redToMove = !redToMove;
		return cell;
	}

	private int[] fourThrough(int row, int col, int colour) {
		int[][] dirs = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};
		for (int[] d : dirs) {
			java.util.List<Integer> cells = new java.util.ArrayList<>();
			cells.add(row * COLS + col);
			for (int sign = -1; sign <= 1; sign += 2) {
				int r = row + d[0] * sign, c = col + d[1] * sign;
				while (r >= 0 && r < ROWS && c >= 0 && c < COLS && board[r * COLS + c] == colour) {
					cells.add(r * COLS + c);
					r += d[0] * sign;
					c += d[1] * sign;
				}
			}
			if (cells.size() >= 4) return cells.stream().mapToInt(Integer::intValue).toArray();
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
		return sb + "|" + (redToMove ? 1 : 0) + "|" + lastMove + "|" + winner + "|" + (over ? 1 : 0) + "|" + moves + "|" + wl;
	}

	public static ConnectFourGame deserialize(String s) {
		ConnectFourGame g = new ConnectFourGame();
		if (s == null || s.isEmpty()) return g;
		try {
			String[] p = s.split("\\|", -1);
			for (int i = 0; i < COLS * ROWS; i++) g.board[i] = p[0].charAt(i) - '0';
			g.redToMove = p[1].equals("1");
			g.lastMove = Integer.parseInt(p[2]);
			g.winner = Integer.parseInt(p[3]);
			g.over = p[4].equals("1");
			g.moves = Integer.parseInt(p[5]);
			if (!p[6].isEmpty()) g.winLine = java.util.Arrays.stream(p[6].split(",")).mapToInt(Integer::parseInt).toArray();
		} catch (RuntimeException e) {
			return new ConnectFourGame();
		}
		int cells = COLS * ROWS;
		boolean sane = SaveCheck.allBetween(g.board, EMPTY, GOLD) && SaveCheck.cellOrNone(g.lastMove, cells)
				&& g.winner >= EMPTY && g.winner <= GOLD && g.moves >= 0 && g.moves <= cells
				&& g.winLine.length <= COLS && SaveCheck.cells(g.winLine, cells);
		return sane ? g : new ConnectFourGame();
	}
}
