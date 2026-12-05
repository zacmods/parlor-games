package com.zacmods.parlorgames.connectfour;

/**
 * Four in a Row disc colours, chosen by the two dyes in the recipe. The first dye (the top dye slot)
 * is the side that moves first. Stored as "first,second" (e.g. "blue,orange"); empty means red and yellow.
 */
public final class DiscColors {
	public static final String[] DYES = {"white", "light_gray", "gray", "black", "brown", "red", "orange", "yellow",
			"lime", "green", "cyan", "light_blue", "blue", "purple", "magenta", "pink"};
	private static final int[] COLORS = {0xFFEDEDED, 0xFFA0A09A, 0xFF5A5E61, 0xFF303036, 0xFF7A4E2E, 0xFFC62828, 0xFFEF7D1A, 0xFFF2C230,
			0xFF7CC524, 0xFF4E7A1A, 0xFF169C9C, 0xFF4AB4DE, 0xFF3442A8, 0xFF8434B4, 0xFFC44EBA, 0xFFF08CAC};
	public static final String DEFAULT_FIRST = "red", DEFAULT_SECOND = "yellow";

	private DiscColors() {
	}

	/** The two dye names, first-moving side first. */
	public static String[] dyes(String spec) {
		if (spec != null) {
			int comma = spec.indexOf(',');
			if (comma > 0) {
				String a = spec.substring(0, comma), b = spec.substring(comma + 1);
				if (index(a) >= 0 && index(b) >= 0 && !a.equals(b)) return new String[] {a, b};
			}
		}
		return new String[] {DEFAULT_FIRST, DEFAULT_SECOND};
	}

	public static String spec(String first, String second) {
		return first + "," + second;
	}

	private static int index(String dye) {
		for (int i = 0; i < DYES.length; i++) if (DYES[i].equals(dye)) return i;
		return -1;
	}

	/** Disc colour (ARGB) for a dye name. */
	public static int color(String dye) {
		int i = index(dye);
		return i >= 0 ? COLORS[i] : COLORS[5];
	}

	/** The two disc colours, first-moving side first. */
	public static int[] colors(String spec) {
		String[] d = dyes(spec);
		return new int[] {color(d[0]), color(d[1])};
	}

	/** A mark that shows up on a disc of this colour: dark on pale discs, white on the rest. */
	public static int markColor(int discColor, int alpha) {
		int r = (discColor >> 16) & 0xFF, g = (discColor >> 8) & 0xFF, b = discColor & 0xFF;
		boolean pale = r * 0.3 + g * 0.59 + b * 0.11 > 170;
		return (alpha << 24) | (pale ? 0x202020 : 0xFFFFFF);
	}
}
