package com.zacmods.parlorgames.client;

import java.util.ArrayList;
import java.util.List;

import com.zacmods.parlorgames.chess.ChessGame;

/**
 * Chess pieces built from stacked boxes, in pixels (1/16 block).
 * Each box is {x0, y0, z0, x1, y1, z1}; x/z are centred on the square, y starts at the board surface.
 * "Forward" (toward the opponent) is -z for white. Knights are mirrored for black.
 */
public final class PieceModels {
	/** Model ids: 1-6 are chess piece types, then checkers and Go pieces. */
	public static final int CHECKER_MAN = 7, CHECKER_KING = 8, GO_STONE = 9, REVERSI_DISC = 10;
	private static final int COUNT = 11;
	private static final List<float[]>[] MODELS = buildAll();

	private PieceModels() {
	}

	public static List<float[]> boxes(int type) {
		return MODELS[type];
	}

	private static float[] cyl(float width, float y, float height) {
		float h = width / 2f;
		return new float[] {-h, y, -h, h, y + height, h};
	}

	/** A rough octagonal disc of the given width, made of three overlapping boxes. */
	private static void disc(List<float[]> out, float width, float y, float height) {
		float h = width / 2f, n = width * 0.3f, m = width * 0.43f;
		out.add(new float[] {-h, y, -n, h, y + height, n});
		out.add(new float[] {-n, y, -h, n, y + height, h});
		out.add(new float[] {-m, y, -m, m, y + height, m});
	}

	private static float[] box(float x0, float y0, float z0, float x1, float y1, float z1) {
		return new float[] {x0, y0, z0, x1, y1, z1};
	}

	@SuppressWarnings("unchecked")
	private static List<float[]>[] buildAll() {
		List<float[]>[] m = new List[COUNT];
		for (int i = 0; i < COUNT; i++) m[i] = new ArrayList<>();

		m[ChessGame.PAWN].add(cyl(2.6f, 0f, 0.6f));
		m[ChessGame.PAWN].add(cyl(1.4f, 0.6f, 1.5f));
		m[ChessGame.PAWN].add(cyl(2.0f, 2.1f, 0.3f));
		m[ChessGame.PAWN].add(cyl(1.7f, 2.4f, 1.3f));

		m[ChessGame.ROOK].add(cyl(2.8f, 0f, 0.6f));
		m[ChessGame.ROOK].add(cyl(2.2f, 0.6f, 2.6f));
		m[ChessGame.ROOK].add(cyl(2.8f, 3.2f, 0.8f));
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				float x0 = sx < 0 ? -1.4f : 0.6f;
				float z0 = sz < 0 ? -1.4f : 0.6f;
				m[ChessGame.ROOK].add(box(x0, 4.0f, z0, x0 + 0.8f, 4.7f, z0 + 0.8f));
			}
		}

		m[ChessGame.KNIGHT].add(cyl(2.8f, 0f, 0.6f));
		m[ChessGame.KNIGHT].add(cyl(2.2f, 0.6f, 0.6f));
		m[ChessGame.KNIGHT].add(box(-0.8f, 1.2f, -0.4f, 0.8f, 3.4f, 1.0f)); // neck and chest
		m[ChessGame.KNIGHT].add(box(-0.7f, 2.8f, -1.6f, 0.7f, 4.0f, 0.6f)); // head and muzzle
		m[ChessGame.KNIGHT].add(box(-0.4f, 1.6f, 0.8f, 0.4f, 4.2f, 1.25f)); // mane
		m[ChessGame.KNIGHT].add(box(-0.6f, 4.0f, 0.0f, -0.2f, 4.6f, 0.4f)); // ears
		m[ChessGame.KNIGHT].add(box(0.2f, 4.0f, 0.0f, 0.6f, 4.6f, 0.4f));

		m[ChessGame.BISHOP].add(cyl(2.8f, 0f, 0.6f));
		m[ChessGame.BISHOP].add(cyl(1.6f, 0.6f, 2.4f));
		m[ChessGame.BISHOP].add(cyl(2.2f, 3.0f, 0.3f));
		m[ChessGame.BISHOP].add(cyl(1.6f, 3.3f, 1.4f));
		m[ChessGame.BISHOP].add(cyl(0.5f, 4.7f, 0.5f));

		m[ChessGame.QUEEN].add(cyl(3.0f, 0f, 0.6f));
		m[ChessGame.QUEEN].add(cyl(2.0f, 0.6f, 0.8f));
		m[ChessGame.QUEEN].add(cyl(1.6f, 1.4f, 2.4f));
		m[ChessGame.QUEEN].add(cyl(2.4f, 3.8f, 0.3f));
		m[ChessGame.QUEEN].add(cyl(2.0f, 4.1f, 0.9f));
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				float x0 = sx < 0 ? -1.0f : 0.6f;
				float z0 = sz < 0 ? -1.0f : 0.6f;
				m[ChessGame.QUEEN].add(box(x0, 5.0f, z0, x0 + 0.4f, 5.4f, z0 + 0.4f));
			}
		}
		m[ChessGame.QUEEN].add(cyl(0.7f, 5.0f, 0.6f));

		m[ChessGame.KING].add(cyl(3.0f, 0f, 0.6f));
		m[ChessGame.KING].add(cyl(2.2f, 0.6f, 0.8f));
		m[ChessGame.KING].add(cyl(1.8f, 1.4f, 2.8f));
		m[ChessGame.KING].add(cyl(2.6f, 4.2f, 0.3f));
		m[ChessGame.KING].add(cyl(2.0f, 4.5f, 0.9f));
		m[ChessGame.KING].add(box(-0.25f, 5.4f, -0.25f, 0.25f, 7.0f, 0.25f)); // cross upright
		m[ChessGame.KING].add(box(-0.75f, 6.1f, -0.25f, 0.75f, 6.6f, 0.25f)); // cross arm

		// Checkers: a flat disc with a raised rim; kings are two stacked.
		disc(m[CHECKER_MAN], 3.2f, 0f, 0.6f);
		disc(m[CHECKER_MAN], 2.4f, 0.6f, 0.35f);
		disc(m[CHECKER_KING], 3.2f, 0f, 0.6f);
		disc(m[CHECKER_KING], 2.6f, 0.6f, 0.3f);
		disc(m[CHECKER_KING], 3.2f, 0.95f, 0.6f);
		disc(m[CHECKER_KING], 2.4f, 1.55f, 0.35f);

		// Go stone: a low dome.
		disc(m[GO_STONE], 2.4f, 0f, 0.3f);
		disc(m[GO_STONE], 3.0f, 0.3f, 0.5f);
		disc(m[GO_STONE], 2.5f, 0.8f, 0.3f);
		disc(m[GO_STONE], 1.6f, 1.1f, 0.2f);

		// Reversi: a thin flat disc.
		disc(m[REVERSI_DISC], 3.0f, 0f, 0.45f);
		disc(m[REVERSI_DISC], 2.6f, 0.45f, 0.3f);

		return m;
	}
}
