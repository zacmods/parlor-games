package com.zacmods.parlorgames;

/** Games that can be played against the computer on the 2D screen. */
public enum SoloGameType {
	CHESS, CHECKERS, GO, REVERSI, GOMOKU, MANCALA, CONNECT_FOUR;

	public static SoloGameType byIndex(int i) {
		SoloGameType[] v = values();
		return i >= 0 && i < v.length ? v[i] : CHESS;
	}
}
