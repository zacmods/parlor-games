package com.zacmods.parlorgames.wood;

import java.util.Locale;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;

/**
 * Wood types, named like "minecraft:dark_oak". Works out the wood of planks, slabs and pressure
 * plates, its planks texture, a display name and roughly how light it is (for contrast).
 */
public final class Woods {
	public static final String DEFAULT_LIGHT = "minecraft:birch";
	public static final String DEFAULT_DARK = "minecraft:dark_oak";

	/** Approximate brightness (0..1) of each vanilla planks texture. Unknown (modded) woods count as 0.5. */
	private static final Map<String, Float> LUMINANCE = Map.ofEntries(
			Map.entry("minecraft:oak", 0.52f),
			Map.entry("minecraft:spruce", 0.34f),
			Map.entry("minecraft:birch", 0.68f),
			Map.entry("minecraft:jungle", 0.47f),
			Map.entry("minecraft:acacia", 0.43f),
			Map.entry("minecraft:dark_oak", 0.18f),
			Map.entry("minecraft:mangrove", 0.27f),
			Map.entry("minecraft:cherry", 0.74f),
			Map.entry("minecraft:pale_oak", 0.84f),
			Map.entry("minecraft:bamboo", 0.65f),
			Map.entry("minecraft:crimson", 0.25f),
			Map.entry("minecraft:warped", 0.36f));

	private Woods() {
	}

	public static boolean isPlanks(ItemStack stack) {
		return !stack.isEmpty() && stack.is(ItemTags.PLANKS);
	}

	public static boolean isSlab(ItemStack stack) {
		return !stack.isEmpty() && stack.is(ItemTags.WOODEN_SLABS);
	}

	/** The wood of a planks/slab/pressure plate item, e.g. "minecraft:cherry". */
	public static String woodOf(ItemStack stack) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		String path = id.getPath();
		for (String suffix : new String[] {"_planks", "_slab", "_pressure_plate"}) {
			if (path.endsWith(suffix)) {
				path = path.substring(0, path.length() - suffix.length());
				break;
			}
		}
		if (path.endsWith("_mosaic")) path = path.substring(0, path.length() - "_mosaic".length());
		return id.getNamespace() + ":" + path;
	}

	/** Texture of the wood's planks, e.g. minecraft:block/cherry_planks. */
	public static Identifier planksTexture(String wood) {
		int colon = wood.indexOf(':');
		String ns = colon > 0 ? wood.substring(0, colon) : "minecraft";
		String path = colon > 0 ? wood.substring(colon + 1) : wood;
		return Identifier.fromNamespaceAndPath(ns, "block/" + path + "_planks");
	}

	public static float luminance(String wood) {
		return LUMINANCE.getOrDefault(wood, 0.5f);
	}

	/** "minecraft:dark_oak" -> "Dark Oak". */
	public static String displayName(String wood) {
		String path = wood.substring(wood.indexOf(':') + 1);
		StringBuilder sb = new StringBuilder();
		for (String part : path.split("_")) {
			if (part.isEmpty()) continue;
			if (sb.length() > 0) sb.append(' ');
			sb.append(part.substring(0, 1).toUpperCase(Locale.ROOT)).append(part.substring(1));
		}
		return sb.toString();
	}

	/** How to shade a two-wood checkerboard so the squares are easy to tell apart. */
	public record Contrast(String lightWood, String darkWood, float darkMultiplier, float lightWhiteAlpha) {
	}

	/** The smallest brightness difference we accept between the two kinds of square. */
	public static final float MIN_CONTRAST = 0.30f;

	/**
	 * Picks which wood goes on the light squares and, if the woods are too similar, darkens the
	 * darker one and whitens the lighter one until they differ by at least {@link #MIN_CONTRAST}.
	 */
	public static Contrast contrast(String a, String b) {
		float la = luminance(a), lb = luminance(b);
		String light = la >= lb ? a : b, dark = la >= lb ? b : a;
		float ll = Math.max(la, lb), ld = Math.min(la, lb);
		float gap = ll - ld;
		if (gap >= MIN_CONTRAST) return new Contrast(light, dark, 1f, 0f);
		float need = MIN_CONTRAST - gap;
		// Darken the dark squares as far as sensible, and lighten the light ones for the rest.
		float targetDark = Math.max(0.06f, ld - need / 2f);
		float targetLight = Math.min(0.96f, ll + (need - (ld - targetDark)));
		float darkMul = ld > 0 ? targetDark / ld : 1f;
		float whiteAlpha = ll < 1f ? Math.max(0f, (targetLight - ll) / (1f - ll)) : 0f;
		return new Contrast(light, dark, darkMul, whiteAlpha);
	}
}
