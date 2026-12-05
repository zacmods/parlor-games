package com.zacmods.parlorgames;

/** Buttons in the board menu, sent from client to server. */
public final class BoardAction {
	public static final int NEW_CHESS = 1;
	public static final int NEW_CHECKERS = 2;
	public static final int GO_PASS = 3;
	public static final int GO_RESIGN_BLACK = 4;
	public static final int GO_RESIGN_WHITE = 5;
	public static final int GO_ACCEPT = 6;
	public static final int GO_RESUME = 7;
	public static final int GO_NEW = 8;
	public static final int NEW_REVERSI = 9;
	public static final int NEW_GOMOKU = 10;
	/** New game on a one-game board (Mancala, Four in a Row). */
	public static final int NEW_GAME = 11;

	private BoardAction() {
	}
}
