package com.zacmods.parlorgames.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.minecraft.network.chat.Component;

import net.fabricmc.loader.api.FabricLoader;

import com.zacmods.parlorgames.ParlorGames;

/**
 * How chess pieces look on the full-size boards. A per-player setting, kept in
 * config/parlorgames-client.properties: it only changes what this player sees, so each player can choose.
 * Far-away boards fall back to simpler pieces (see {@link #forDistance}); mini sets always use Classic.
 */
public enum PieceStyle {
	/** The original stacked-box pieces: the cheapest to draw. */
	CLASSIC("classic"),
	/** Staunton shapes made of boxes. */
	DETAILED("detailed"),
	/** Smooth, lathe-turned meshes. */
	TURNED("turned");

	/** Beyond this many blocks from the board, Turned pieces are drawn as Detailed ones. */
	public static final double TURNED_RANGE = 8;
	/** Beyond this many blocks, every style is drawn as Classic: the shapes can't be told apart there. */
	public static final double DETAILED_RANGE = 24;

	private static final String KEY = "piece_style";
	private static PieceStyle chosen;

	private final String id;

	PieceStyle(String id) {
		this.id = id;
	}

	public Component label() {
		return Component.translatable("parlorgames.piece_style." + id);
	}

	public PieceStyle next() {
		return values()[(ordinal() + 1) % values().length];
	}

	/** The style to draw at this distance (in blocks) from the board. */
	public PieceStyle forDistance(double blocks) {
		if (blocks > DETAILED_RANGE) return CLASSIC;
		if (this == TURNED && blocks > TURNED_RANGE) return DETAILED;
		return this;
	}

	/** The player's chosen style (Classic until they pick another). */
	public static PieceStyle get() {
		if (chosen == null) chosen = load();
		return chosen;
	}

	public static void set(PieceStyle style) {
		chosen = style;
		save(style);
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("parlorgames-client.properties");
	}

	private static PieceStyle load() {
		Path f = file();
		if (Files.exists(f)) {
			Properties p = new Properties();
			try (InputStream in = Files.newInputStream(f)) {
				p.load(in);
				String id = p.getProperty(KEY, "");
				for (PieceStyle s : values()) if (s.id.equals(id)) return s;
			} catch (IOException | IllegalArgumentException e) {
				ParlorGames.LOGGER.warn("Could not read {}", f, e);
			}
		}
		return CLASSIC;
	}

	private static void save(PieceStyle style) {
		Path f = file();
		Properties p = new Properties();
		if (Files.exists(f)) {
			try (InputStream in = Files.newInputStream(f)) {
				p.load(in);
			} catch (IOException | IllegalArgumentException e) {
				ParlorGames.LOGGER.warn("Could not read {}", f, e);
			}
		}
		p.setProperty(KEY, style.id);
		try {
			Files.createDirectories(f.getParent());
			try (OutputStream out = Files.newOutputStream(f)) {
				p.store(out, "Parlor Games: settings for this player (piece_style: classic, detailed or turned)");
			}
		} catch (IOException e) {
			ParlorGames.LOGGER.warn("Could not save {}", f, e);
		}
	}
}
