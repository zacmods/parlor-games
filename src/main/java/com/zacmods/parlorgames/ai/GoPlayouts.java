package com.zacmods.parlorgames.ai;

import java.util.Random;

import com.zacmods.parlorgames.go.GoGame;

/**
 * Fast random playouts for Monte Carlo move evaluation. Both sides play random legal moves that
 * don't fill their own eyes until neither can move, then the board is scored by area.
 */
final class GoPlayouts {
	private final int size;
	private final int n;
	private final int[][] adj;
	private final int[] board;
	private final int[] stamp;
	private int stampId = 0;
	private final int[] stack;
	private final int[] groupBuf;
	private final int[] empties;
	private final Random random;

	GoPlayouts(int size, Random random) {
		this.size = size;
		this.n = size * size;
		this.random = random;
		this.board = new int[n];
		this.stamp = new int[n];
		this.stack = new int[n];
		this.groupBuf = new int[n];
		this.empties = new int[n];
		this.adj = new int[n][];
		for (int p = 0; p < n; p++) {
			int r = p / size, c = p % size;
			int k = 0;
			int[] tmp = new int[4];
			if (r > 0) tmp[k++] = p - size;
			if (r < size - 1) tmp[k++] = p + size;
			if (c > 0) tmp[k++] = p - 1;
			if (c < size - 1) tmp[k++] = p + 1;
			adj[p] = java.util.Arrays.copyOf(tmp, k);
		}
	}

	/**
	 * Plays {@code first} for {@code me} from the given position, then random moves to the end.
	 * Returns +1 if {@code me} wins, 0 otherwise. Dead stones in the real game are ignored.
	 */
	int run(GoGame game, int first, int me) {
		for (int p = 0; p < n; p++) board[p] = game.stoneAt(p);
		int toMove = me;
		if (first >= 0) {
			place(first, me);
			toMove = 3 - me;
		}
		int passes = 0;
		int limit = n * 3;
		for (int moves = 0; moves < limit && passes < 2; moves++) {
			int count = 0;
			for (int p = 0; p < n; p++) if (board[p] == 0) empties[count++] = p;
			boolean played = false;
			while (count > 0) {
				int i = random.nextInt(count);
				int p = empties[i];
				empties[i] = empties[--count];
				if (!isOwnEye(p, toMove) && isLegal(p, toMove)) {
					place(p, toMove);
					played = true;
					break;
				}
			}
			passes = played ? 0 : passes + 1;
			toMove = 3 - toMove;
		}
		double black = 0, white = GoGame.KOMI;
		for (int p = 0; p < n; p++) {
			int c = board[p];
			if (c == GoGame.BLACK) black++;
			else if (c == GoGame.WHITE) white++;
			else {
				int owner = -1;
				for (int q : adj[p]) {
					if (board[q] == 0) continue;
					if (owner == -1) owner = board[q];
					else if (owner != board[q]) owner = 0;
				}
				if (owner == GoGame.BLACK) black++;
				else if (owner == GoGame.WHITE) white++;
			}
		}
		boolean blackWins = black > white;
		return (blackWins == (me == GoGame.BLACK)) ? 1 : 0;
	}

	private boolean isOwnEye(int p, int colour) {
		for (int q : adj[p]) if (board[q] != colour) return false;
		return true;
	}

	/** Not suicide: has a liberty, captures, or joins a group that keeps a liberty. */
	private boolean isLegal(int p, int colour) {
		for (int q : adj[p]) {
			int c = board[q];
			if (c == 0) return true;
			int libs = libertiesExcept(q, p);
			if (c == colour && libs > 0) return true;
			if (c != colour && libs == 0) return true;
		}
		return false;
	}

	/** Liberties of the group at q, not counting point {@code except}. */
	private int libertiesExcept(int q, int except) {
		int colour = board[q];
		stampId++;
		int sp = 0, libs = 0;
		stack[sp++] = q;
		stamp[q] = stampId;
		while (sp > 0) {
			int x = stack[--sp];
			for (int y : adj[x]) {
				if (stamp[y] == stampId) continue;
				if (board[y] == 0) {
					stamp[y] = stampId;
					if (y != except) libs++;
				} else if (board[y] == colour) {
					stamp[y] = stampId;
					stack[sp++] = y;
				}
			}
		}
		return libs;
	}

	private void place(int p, int colour) {
		board[p] = colour;
		for (int q : adj[p]) {
			if (board[q] == 3 - colour && libertiesExcept(q, -1) == 0) removeGroup(q);
		}
	}

	private void removeGroup(int q) {
		int colour = board[q];
		int sp = 0, count = 0;
		stack[sp++] = q;
		board[q] = 0;
		groupBuf[count++] = q;
		while (sp > 0) {
			int x = stack[--sp];
			for (int y : adj[x]) {
				if (board[y] == colour) {
					board[y] = 0;
					stack[sp++] = y;
					groupBuf[count++] = y;
				}
			}
		}
	}
}
