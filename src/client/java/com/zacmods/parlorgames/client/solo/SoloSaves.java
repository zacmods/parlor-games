package com.zacmods.parlorgames.client.solo;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;

import com.zacmods.parlorgames.ParlorGames;

/** Keeps games against the computer between sessions, in config/parlorgames-solo.properties. */
final class SoloSaves {
	private static Properties cache;

	private SoloSaves() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("parlorgames-solo.properties");
	}

	private static Properties props() {
		if (cache == null) {
			cache = new Properties();
			Path f = file();
			if (Files.exists(f)) {
				try (InputStream in = Files.newInputStream(f)) {
					cache.load(in);
				} catch (IOException | IllegalArgumentException e) {
					ParlorGames.LOGGER.warn("Could not read {}", f, e);
				}
			}
		}
		return cache;
	}

	static String get(String key, String fallback) {
		return props().getProperty(key, fallback);
	}

	static int getInt(String key, int fallback) {
		try {
			return Integer.parseInt(props().getProperty(key, String.valueOf(fallback)));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	static void put(String key, String value) {
		props().setProperty(key, value);
	}

	static void save() {
		Path f = file();
		try {
			Files.createDirectories(f.getParent());
			try (OutputStream out = Files.newOutputStream(f)) {
				props().store(out, "Parlor Games: games against the computer");
			}
		} catch (IOException e) {
			ParlorGames.LOGGER.warn("Could not save {}", f, e);
		}
	}
}
