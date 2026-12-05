package com.zacmods.parlorgames;

import java.util.Map;
import java.util.TreeMap;

/**
 * Saved state of games against the computer, as simple "key=value" lines. Used both for the config
 * file and for the game stored in a mini set block.
 */
public final class SoloData {
	private SoloData() {
	}

	public static Map<String, String> parse(String text) {
		Map<String, String> map = new TreeMap<>();
		if (text == null) return map;
		for (String line : text.split("\n")) {
			int eq = line.indexOf('=');
			if (eq > 0) map.put(line.substring(0, eq), line.substring(eq + 1));
		}
		return map;
	}

	public static String format(Map<String, String> map) {
		StringBuilder sb = new StringBuilder();
		for (Map.Entry<String, String> e : new TreeMap<>(map).entrySet()) {
			sb.append(e.getKey()).append('=').append(e.getValue()).append('\n');
		}
		return sb.toString();
	}

	public static int goSize(Map<String, String> map) {
		return size(map, "go.size", 9);
	}

	/** A 9, 13 or 19 board size saved under {@code key}. */
	public static int size(Map<String, String> map, String key, int fallback) {
		String s = map.getOrDefault(key, String.valueOf(fallback));
		return s.equals("9") ? 9 : s.equals("13") ? 13 : s.equals("19") ? 19 : fallback;
	}
}
