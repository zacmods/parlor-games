package com.zacmods.parlorgames.wood;

/**
 * The blocks the light and dark pieces can be made from. The recipe's light slot takes any light material
 * and its dark slot any dark one; the pieces are drawn with that block's own texture.
 * Stored as "light,dark" (e.g. "calcite,blackstone"); empty means quartz and polished deepslate.
 */
public final class PieceMaterials {
	public static final String[] LIGHT = {"quartz", "calcite", "bone_block", "polished_diorite", "end_stone"};
	public static final String[] DARK = {"polished_deepslate", "blackstone", "polished_blackstone", "gilded_blackstone", "obsidian"};
	public static final String DEFAULT_LIGHT = "quartz", DEFAULT_DARK = "polished_deepslate";

	private PieceMaterials() {
	}

	/** The block item id that counts as this material, e.g. "minecraft:quartz_block". */
	public static String itemId(String material) {
		return "minecraft:" + (material.equals("quartz") ? "quartz_block" : material);
	}

	/** The block texture the pieces use, e.g. "block/quartz_block_side" (vanilla namespace). */
	public static String texture(String material) {
		return switch (material) {
			case "quartz" -> "block/quartz_block_side";
			case "bone_block" -> "block/bone_block_side";
			default -> "block/" + material;
		};
	}

	/**
	 * Texture for the upward-facing ledges of chess pieces in this material in the world (crown, collars,
	 * top of the base), so very dark pieces keep their shape: a purple sheen on Obsidian. Null for none.
	 * (Gilded Blackstone shows only its own gold flecks in the world; see {@link #textureSpan}.)
	 */
	public static String ledgeTexture(String material) {
		return material.equals("obsidian") ? "block/amethyst_block" : null;
	}

	/**
	 * How many texels of the block texture a piece spans in the world (at most 16, the whole texture).
	 * Gilded Blackstone uses less of its texture per piece, so each piece shows only a few gold flecks.
	 */
	public static float textureSpan(String material) {
		return material.equals("gilded_blackstone") ? 9f : 16f;
	}

	/**
	 * On the 2D screen, whether the sprite's light outline takes the piece's own colour instead: on very
	 * dark pieces with an accent the pale outline would fight the look.
	 */
	public static boolean outlineInPieceColor(String material) {
		return material.equals("gilded_blackstone") || material.equals("obsidian");
	}

	/** Tint (ARGB) for those ledges in the world; Obsidian's is darkened so the purple stays subtle. */
	public static int ledgeTint(String material) {
		return material.equals("obsidian") ? 0xFF8A8A8A : 0xFFFFFFFF;
	}

	/** Colour (ARGB) of ledge accents on the 2D screen (gold on Gilded Blackstone, purple on Obsidian), or 0. */
	public static int ledgeColor2d(String material) {
		return switch (material) {
			case "gilded_blackstone" -> 0xFFF0B83A;
			case "obsidian" -> 0xFF8A5EC0;
			default -> 0;
		};
	}

	/** Which light material an item id is, or null. */
	public static String lightOf(String itemId) {
		for (String m : LIGHT) if (itemId(m).equals(itemId)) return m;
		return null;
	}

	/** Which dark material an item id is, or null. */
	public static String darkOf(String itemId) {
		for (String m : DARK) if (itemId(m).equals(itemId)) return m;
		return null;
	}

	/** The light and dark material of a stored "light,dark" string, falling back to the defaults. */
	public static String[] pair(String spec) {
		String light = DEFAULT_LIGHT, dark = DEFAULT_DARK;
		if (spec != null) {
			int comma = spec.indexOf(',');
			if (comma > 0) {
				String a = spec.substring(0, comma), b = spec.substring(comma + 1);
				for (String m : LIGHT) if (m.equals(a)) light = a;
				for (String m : DARK) if (m.equals(b)) dark = b;
			}
		}
		return new String[] {light, dark};
	}

	public static String spec(String light, String dark) {
		return light + "," + dark;
	}
}
