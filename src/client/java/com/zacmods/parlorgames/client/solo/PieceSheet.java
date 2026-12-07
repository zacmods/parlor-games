package com.zacmods.parlorgames.client.solo;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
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
			DynamicTexture texture = new DynamicTexture(id::toString, w, h, true);
			NativeImage out = texture.getPixels();
			int cellW = w / 8, cellH = h / 4;
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int argb = base.getPixel(x, y);
					int row = y / cellH, col = x / cellW;
					NativeImage tex = materialFor(row, col, lightTex, darkTex);
					out.setPixel(x, y, tex == null ? argb : recolor(argb, tex, x % cellW, y % cellH, cellW, cellH));
				}
			}
			texture.upload();
			Minecraft.getInstance().getTextureManager().register(id, texture);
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
		int size = tex.getWidth();
		int t = tex.getPixel(x * size / cellW, y * size / cellH);
		int r = clamp(((t >> 16) & 0xFF) * k), g = clamp(((t >> 8) & 0xFF) * k), b = clamp((t & 0xFF) * k);
		return (alpha << 24) | (r << 16) | (g << 8) | b;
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
