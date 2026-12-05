package com.zacmods.parlorgames.mancala;

/**
 * The look of a Mancala board's pieces, chosen by the seeds it was crafted with:
 * wheat = mixed glass beads, beetroot = deep red, pumpkin = pale cream seeds, melon = dark stones.
 */
public final class SeedStyle {
	public static final String WHEAT = "wheat", BEETROOT = "beetroot", PUMPKIN = "pumpkin", MELON = "melon";

	private static final int[] BEADS = {0xFF3FA34D, 0xFF2F62C9, 0xFFC63B3B, 0xFFE8E0D0, 0xFFE0B23A, 0xFF8E54C8};
	private static final int[] RED = {0xFF8E1A22, 0xFFA82530, 0xFF6E1018, 0xFFB8323C, 0xFF7C1620};
	private static final int[] CREAM = {0xFFEEE3C0, 0xFFE2D2A4, 0xFFF4ECD2, 0xFFD8C690, 0xFFE8DAB0};
	private static final int[] DARK = {0xFF1E1A18, 0xFF2C2622, 0xFF3A322C, 0xFF141210, 0xFF262220};

	private SeedStyle() {
	}

	/** Colours to cycle through for the pieces. An empty or unknown id means wheat (beads). */
	public static int[] colors(String seeds) {
		if (seeds == null) return BEADS;
		return switch (seeds) {
			case BEETROOT -> RED;
			case PUMPKIN -> CREAM;
			case MELON -> DARK;
			default -> BEADS;
		};
	}
}
