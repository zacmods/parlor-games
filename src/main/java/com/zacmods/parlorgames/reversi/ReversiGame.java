package com.zacmods.parlorgames.reversi;

import com.zacmods.parlorgames.SaveCheck;

import java.util.ArrayList;
import java.util.List;

/**
 * Reversi (Othello) on an 8x8 board, no Minecraft dependencies. Cells are row * 8 + col; row 0 is
 * the near side. Black moves first. A move must flip at least one enemy disc; a player with no
 * legal move passes automatically, and the game ends when neither player can move.
 */
public final class ReversiGame {
	public static final int EMPTY = 0, BLACK = 1, WHITE = 2;
	private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

	private final int[] board = new int[64];
	private boolean blackToMove = true;
	private int lastMove = -1;
	/** True if the previous player had to pass (shown as a message). */
	private boolean lastWasPass = false;
	private boolean over = false;

	public ReversiGame() {
		board[3 * 8 + 3] = WHITE;
		board[4 * 8 + 4] = WHITE;
		board[3 * 8 + 4] = BLACK;
		board[4 * 8 + 3] = BLACK;
	}

	public ReversiGame copy() {
		ReversiGame c = new ReversiGame();
		System.arraycopy(board, 0, c.board, 0, 64);
		c.blackToMove = blackToMove;
		c.lastMove = lastMove;
		c.lastWasPass = lastWasPass;
		c.over = over;
		return c;
	}

	public int at(int cell) {
		return board[cell];
	}

	public boolean isBlackToMove() {
		return blackToMove;
	}

	public int lastMove() {
		return lastMove;
	}

	public boolean lastWasPass() {
		return lastWasPass;
	}

	public boolean isOver() {
		return over;
	}

	public int count(int colour) {
		int n = 0;
		for (int v : board) if (v == colour) n++;
		return n;
	}

	/** BLACK, WHITE, or EMPTY for a draw. Only meaningful once the game is over. */
	public int winner() {
		int b = count(BLACK), w = count(WHITE);
		return b > w ? BLACK : (w > b ? WHITE : EMPTY);
	}

	private int me() {
		return blackToMove ? BLACK : WHITE;
	}

	/** Cells that would be flipped by playing here (empty list if illegal). */
	public List<Integer> flips(int cell, int colour) {
		List<Integer> out = new ArrayList<>();
		if (cell < 0 || cell >= 64 || board[cell] != EMPTY) return out;
		int r = cell / 8, c = cell % 8;
		int them = colour == BLACK ? WHITE : BLACK;
		for (int[] d : DIRS) {
			List<Integer> run = new ArrayList<>();
			int rr = r + d[0], cc = c + d[1];
			while (rr >= 0 && rr < 8 && cc >= 0 && cc < 8 && board[rr * 8 + cc] == them) {
				run.add(rr * 8 + cc);
				rr += d[0];
				cc += d[1];
			}
			if (!run.isEmpty() && rr >= 0 && rr < 8 && cc >= 0 && cc < 8 && board[rr * 8 + cc] == colour) out.addAll(run);
		}
		return out;
	}

	public boolean isLegal(int cell) {
		return !over && !flips(cell, me()).isEmpty();
	}

	public List<Integer> legalMoves() {
		return movesFor(me());
	}

	private List<Integer> movesFor(int colour) {
		List<Integer> out = new ArrayList<>();
		if (over) return out;
		for (int i = 0; i < 64; i++) if (board[i] == EMPTY && !flips(i, colour).isEmpty()) out.add(i);
		return out;
	}

	/** Plays a legal move. Returns the number of discs flipped, or -1 if illegal. */
	public int play(int cell) {
		List<Integer> f = flips(cell, me());
		if (over || f.isEmpty()) return -1;
		int colour = me();
		board[cell] = colour;
		for (int x : f) board[x] = colour;
		lastMove = cell;
		blackToMove = !blackToMove;
		lastWasPass = false;
		if (movesFor(me()).isEmpty()) {
			if (movesFor(colour).isEmpty()) {
				over = true;
			} else {
				// The next player can't move: they pass, and the same player goes again.
				blackToMove = !blackToMove;
				lastWasPass = true;
			}
		}
		return f.size();
	}

	public String serialize() {
		StringBuilder sb = new StringBuilder();
		for (int v : board) sb.append(v);
		return sb + "|" + (blackToMove ? 1 : 0) + "|" + lastMove + "|" + (lastWasPass ? 1 : 0) + "|" + (over ? 1 : 0);
	}

	public static ReversiGame deserialize(String s) {
		ReversiGame g = new ReversiGame();
		if (s == null || s.isEmpty()) return g;
		try {
			String[] p = s.split("\\|", -1);
			for (int i = 0; i < 64; i++) g.board[i] = p[0].charAt(i) - '0';
			g.blackToMove = p[1].equals("1");
			g.lastMove = Integer.parseInt(p[2]);
			g.lastWasPass = p[3].equals("1");
			g.over = p[4].equals("1");
		} catch (RuntimeException e) {
			return new ReversiGame();
		}
		boolean sane = SaveCheck.allBetween(g.board, EMPTY, WHITE) && SaveCheck.cellOrNone(g.lastMove, 64);
		return sane ? g : new ReversiGame();
	}
}
