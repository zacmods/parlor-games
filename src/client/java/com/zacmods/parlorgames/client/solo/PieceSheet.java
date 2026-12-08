package com.zacmods.parlorgames.client.solo;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import com.zacmods.parlorgames.ParlorGames;
import com.zacmods.parlorgames.wood.PieceMaterials;

/**
 * The 2D piece sprites in the chosen piece materials. The plain sheet (textures/gui/pieces.png) is recoloured
 * pixel by pixel with the material blocks' own textures, keeping its shading and outlines, and registered as a
 * texture once per material pair. If anything goes wrong the plain sheet is used.
 */
final class PieceSheet {
	static final Identifier PLAIN = ParlorGames.id("textures/gui/pieces.png");
	private static final Map<String, Identifier> CACHE = new HashMap<>();

	/** Shading factor for each colour used in the plain sheet's light and dark pieces; negative = keep as is. */
	private static final Map<Integer, Float> FACTORS = new HashMap<>();

	static {
		// Chess pieces: body, shaded side, outline.
		f(244, 236, 220, 1f); f(214, 200, 175, 0.86f); f(58, 46, 38, -1f);
		f(66, 54, 48, 1f); f(30, 24, 21, 0.7f); f(190, 175, 150, -1f);
		// Checkers: body, rim, ring; the king's gold crown stays gold.
		f(240, 230, 210, 1f); f(180, 166, 140, 0.78f); f(215, 203, 180, 0.9f);
		f(70, 56, 50, 1f); f(35, 28, 25, 0.7f); f(52, 42, 37, 0.85f); f(232, 182, 40, -1f);
		// Go stones and Reversi discs: body, rim, highlight, outline.
		f(36, 36, 40, 1f); f(20, 20, 22, 0.7f); f(90, 90, 96, 1.45f);
		f(244, 242, 234, 1f); f(205, 200, 190, 0.85f); f(255, 255, 255, 1.15f); f(150, 146, 138, -1f);
	}

	private PieceSheet() {
	}

	private static void f(int r, int g, int b, float factor) {
		FACTORS.put((r << 16) | (g << 8) | b, factor);
	}

	/** The sheet for a board's stored "light,dark" materials. */
	static Identifier get(String stones) {
		String[] m = PieceMaterials.pair(stones);
		return CACHE.computeIfAbsent(m[0] + "_" + m[1], key -> build(m[0], m[1]));
	}

	private static Identifier build(String light, String dark) {
		ResourceManager resources = resourceManager();
		if (resources == null) return PLAIN;
		try (NativeImage base = read(resources, PLAIN);
				NativeImage lightTex = read(resources, materialTexture(light));
				NativeImage darkTex = read(resources, materialTexture(dark))) {
			if (base == null || lightTex == null || darkTex == null) return PLAIN;
			Identifier id = ParlorGames.id("dynamic/pieces_" + light + "_" + dark);
			int w = base.getWidth(), h = base.getHeight();
			// The texture takes ownership of this image, so it is not closed here.
			NativeImage out = new NativeImage(w, h, true);
			int cellW = w / 8, cellH = h / 4;
			int lightLedge = PieceMaterials.ledgeColor2d(light), darkLedge = PieceMaterials.ledgeColor2d(dark);
			boolean lightFill = PieceMaterials.outlineInPieceColor(light), darkFill = PieceMaterials.outlineInPieceColor(dark);
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int argb = base.getPixel(x, y);
					int row = y / cellH, col = x / cellW;
					NativeImage tex = materialFor(row, col, lightTex, darkTex);
					int out1 = tex == null ? argb : recolor(argb, tex, x % cellW, y % cellH, cellW, cellH);
					// Chess pieces in a material with ledges (Gilded Blackstone, Obsidian): the top-facing pixels
					// just inside the outline take the ledge colour, so the dark shape stays readable.
					int ledge = row == 0 ? lightLedge : (row == 1 ? darkLedge : 0);
					if (ledge != 0 && col < 6 && isLedge(base, x, y, cellW, cellH)) out1 = ledgePixel(argb, ledge);
					// On those very dark pieces the pale outline fights the look, so it takes the piece's own colour.
					boolean fillOutline = row == 0 ? lightFill : (row == 1 && darkFill);
					if (fillOutline && col < 6 && tex != null && (argb >>> 24) != 0 && factor(argb) < 0) {
						out1 = recolorWith(argb, tex, x % cellW, y % cellH, cellW, cellH, 0.85f);
					}
					out.setPixel(x, y, out1);
				}
			}
			TextureResources texture = TextureResources.from2dImage(id::toString, out);
			Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
			return id;
		} catch (Exception e) {
			ParlorGames.LOGGER.warn("Couldn't build piece sprites for {} and {}: {}", light, dark, e.toString());
			return PLAIN;
		}
	}

	/** Which material a sheet cell uses: row 0 light chess/checkers, row 1 dark, row 2 stones; row 3 is left alone. */
	private static NativeImage materialFor(int row, int col, NativeImage light, NativeImage dark) {
		return switch (row) {
			case 0 -> col < 8 ? light : null;
			case 1 -> col < 8 ? dark : null;
			case 2 -> col == 0 || col == 2 ? dark : (col == 1 || col == 3 ? light : null);
			default -> null;
		};
	}

	private static int recolor(int argb, NativeImage tex, int x, int y, int cellW, int cellH) {
		int alpha = argb >>> 24;
		if (alpha == 0) return argb;
		Float factor = FACTORS.get(argb & 0xFFFFFF);
		float k = factor == null ? 1f : factor;
		if (k < 0) return argb;
		return recolorWith(argb, tex, x, y, cellW, cellH, k);
	}

	/** The material's texel under this sprite pixel, scaled by {@code k}, keeping the pixel's alpha. */
	private static int recolorWith(int argb, NativeImage tex, int x, int y, int cellW, int cellH, float k) {
		int alpha = argb >>> 24;
		int size = tex.getWidth();
		int t = tex.getPixel(x * size / cellW, y * size / cellH);
		int r = clamp(((t >> 16) & 0xFF) * k), g = clamp(((t >> 8) & 0xFF) * k), b = clamp((t & 0xFF) * k);
		return (alpha << 24) | (r << 16) | (g << 8) | b;
	}

	/**
	 * A flat ledge pixel: a ledge candidate with another one beside it, so diagonal edges (single steps)
	 * stay plain and the accent only marks the real ledges.
	 */
	private static boolean isLedge(NativeImage base, int x, int y, int cellW, int cellH) {
		if (!isLedgeCandidate(base, x, y, cellH)) return false;
		boolean left = x % cellW > 0 && isLedgeCandidate(base, x - 1, y, cellH);
		boolean right = x % cellW < cellW - 1 && isLedgeCandidate(base, x + 1, y, cellH);
		return left || right;
	}

	/** A body pixel whose pixel above (in the same sprite) is empty or part of the outline. */
	private static boolean isLedgeCandidate(NativeImage base, int x, int y, int cellH) {
		int argb = base.getPixel(x, y);
		if ((argb >>> 24) == 0 || factor(argb) < 0) return false;
		if (y % cellH == 0) return true;
		int above = base.getPixel(x, y - 1);
		return (above >>> 24) == 0 || factor(above) < 0;
	}

	private static int ledgePixel(int argb, int ledge) {
		float k = Math.max(0.7f, factor(argb));
		int r = clamp(((ledge >> 16) & 0xFF) * k), g = clamp(((ledge >> 8) & 0xFF) * k), b = clamp((ledge & 0xFF) * k);
		return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
	}

	private static float factor(int argb) {
		Float f = FACTORS.get(argb & 0xFFFFFF);
		return f == null ? 1f : f;
	}

	private static int clamp(float v) {
		return Math.max(0, Math.min(255, Math.round(v)));
	}

	/** The client's resource manager, looked up by name so a renamed getter only costs the material colours. */
	private static ResourceManager resourceManager() {
		try {
			Object rm = Minecraft.class.getMethod("getResourceManager").invoke(Minecraft.getInstance());
			return rm instanceof ResourceManager r ? r : null;
		} catch (ReflectiveOperationException | RuntimeException e) {
			ParlorGames.LOGGER.warn("Couldn't reach the resource manager for piece sprites: {}", e.toString());
			return null;
		}
	}

	private static Identifier materialTexture(String material) {
		return Identifier.withDefaultNamespace("textures/" + PieceMaterials.texture(material) + ".png");
	}

	private static NativeImage read(ResourceManager resources, Identifier id) throws java.io.IOException {
		Optional<Resource> resource = resources.getResource(id);
		if (resource.isEmpty()) return null;
		try (InputStream in = resource.get().open()) {
			return NativeImage.read(in);
		}
	}
}
