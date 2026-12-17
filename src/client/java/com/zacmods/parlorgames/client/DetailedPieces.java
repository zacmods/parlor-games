package com.zacmods.parlorgames.client;

import java.util.ArrayList;
import java.util.List;

import com.zacmods.parlorgames.chess.ChessGame;

/**
 * The "Detailed" chess pieces: Staunton shapes built only from boxes, so they draw exactly like the
 * classic pieces. Round sections are octagons of three overlapping boxes, stepped in 1/8 px rings that
 * follow {@link StauntonGeometry}'s outlines; the knight's head is its side outline sliced into rows.
 * <p>
 * Each box is {x0, y0, z0, x1, y1, z1, faces}: pixels as in {@link PieceModels}, plus a bit mask of the
 * faces to draw ({@link #UP} ... {@link #EAST}, in the piece's own axes). Faces fully covered by other
 * boxes are left out. Every piece is scaled to the height clicks use, so picking works as before.
 */
final class DetailedPieces {
	/** Face bits, in piece space: up, down, -z, +z, -x, +x. */
	static final int UP = 1, DOWN = 2, NORTH = 4, SOUTH = 8, WEST = 16, EAST = 32, ALL = 63;

	/** Axis and side of each face bit: up, down, -z, +z, -x, +x. */
	private static final int[] FACE_AXIS = {1, 1, 2, 2, 0, 0};
	private static final int[] FACE_SIGN = {1, -1, -1, 1, -1, 1};

	@SuppressWarnings("unchecked")
	private static final List<float[]>[] BOXES = new List[ChessGame.KING + 1];

	static {
		for (int t = ChessGame.PAWN; t <= ChessGame.KING; t++) BOXES[t] = build(t);
	}

	private DetailedPieces() {
	}

	/** Boxes for a chess piece type (PAWN..KING). */
	static List<float[]> boxes(int type) {
		return BOXES[type];
	}

	private static double r2(double v) {
		return Math.round(v * 100) / 100.0;
	}

	/** A round section: an octagon of three overlapping boxes, or one square box when it is thin. */
	private static void round(List<double[]> out, double r, double y0, double y1) {
		if (r < .34) {
			out.add(new double[] {-r, y0, -r, r, y1, r});
			return;
		}
		double n = r2(r * .42), m = r2(r * .71);
		out.add(new double[] {-r, y0, -n, r, y1, n});
		out.add(new double[] {-n, y0, -r, n, y1, r});
		out.add(new double[] {-m, y0, -m, m, y1, m});
	}

	/** Steps a turned outline into round sections: radius in 1/8 px, no section thinner than 0.15 px. */
	private static void turned(List<double[]> out, double[][] poly, double yMax) {
		double top = 0;
		for (double[] p : poly) top = Math.max(top, p[0]);
		top = Math.min(top, yMax);
		List<double[]> bands = new ArrayList<>(); // {y0, y1, r}
		for (int i = 0; i * .05 < top - 1e-6; i++) {
			double y = i * .05, y1 = Math.min(top, y + .05);
			double r = r2(Math.round(StauntonGeometry.radiusAt(poly, (y + y1) / 2) / .125) * .125);
			double[] last = bands.isEmpty() ? null : bands.getLast();
			if (last != null && last[2] == r) last[1] = y1;
			else bands.add(new double[] {y, y1, r});
		}
		List<double[]> kept = new ArrayList<>();
		for (double[] b : bands) {
			if (!kept.isEmpty() && b[1] - b[0] < .15) kept.getLast()[1] = b[1];
			else kept.add(b.clone());
		}
		for (double[] b : kept) if (b[2] > 0) round(out, b[2], r2(b[0]), r2(b[1]));
	}

	private static List<float[]> build(int type) {
		List<double[]> out = new ArrayList<>();
		turned(out, StauntonGeometry.smooth(type, 140), type == ChessGame.ROOK ? 3.95 : Double.MAX_VALUE);
		switch (type) {
			case ChessGame.ROOK -> {
				// Eight merlons round the rim.
				double[][] m = {{0, -.84, .31, .15}, {0, .84, .31, .15}, {-.84, 0, .15, .31}, {.84, 0, .15, .31},
						{-.6, -.6, .17, .17}, {.6, -.6, .17, .17}, {-.6, .6, .17, .17}, {.6, .6, .17, .17}};
				for (double[] q : m) out.add(new double[] {r2(q[0] - q[2]), 3.95, r2(q[1] - q[3]), r2(q[0] + q[2]), 4.35, r2(q[1] + q[3])});
			}
			case ChessGame.QUEEN -> {
				// A coronet of eight points round the crown.
				for (int k = 0; k < 8; k++) {
					double t = k * Math.PI / 4, x = Math.sin(t) * .86, z = Math.cos(t) * .86;
					out.add(new double[] {r2(x - .13), 5.2, r2(z - .13), r2(x + .13), 5.48, r2(z + .13)});
				}
			}
			case ChessGame.KING -> {
				out.add(new double[] {-.2, 5.85, -.2, .2, 7, .2});
				out.add(new double[] {-.6, 6.3, -.2, .6, 6.68, .2});
				out.add(new double[] {-.26, 6.82, -.22, .26, 7.02, .22});
			}
			case ChessGame.KNIGHT -> knightHead(out);
			default -> {
			}
		}
		return finish(out, StauntonGeometry.height(type));
	}

	/**
	 * The knight's head: each 0.2 px row of the side outline becomes boxes, split where the head narrows
	 * (muzzle, mane), and rows that match the one below are merged into taller boxes.
	 */
	private static void knightHead(List<double[]> out) {
		double[][] poly = StauntonGeometry.headOutline(40);
		double[] cuts = {-1.15, -.8, .5, .78};
		List<double[]> prev = new ArrayList<>(); // {a, b, w, y0, y1}
		for (int k = 0; StauntonGeometry.HEAD_BOTTOM + k * .2 < 4.45; k++) {
			double y = StauntonGeometry.HEAD_BOTTOM + k * .2, y1 = Math.min(4.45, y + .2), ym = (y + y1) / 2;
			double[] xs = StauntonGeometry.scan(poly, ym);
			List<double[]> cur = new ArrayList<>();
			for (int i = 0; i + 1 < xs.length; i += 2) {
				double z0 = Math.round(xs[i] * 10) / 10.0, z1 = Math.round(xs[i + 1] * 10) / 10.0;
				List<Double> edges = new ArrayList<>();
				edges.add(z0);
				for (double c : cuts) if (c > z0 && c < z1) edges.add(c);
				edges.add(z1);
				for (int j = 0; j + 1 < edges.size(); j++) {
					double a = edges.get(j), b = edges.get(j + 1);
					double w = r2(Math.round(StauntonGeometry.halfWidth((a + b) / 2, ym) / .05) * .05);
					double[] same = null;
					for (double[] p : prev) if (p[0] == a && p[1] == b && p[2] == w) same = p;
					if (same != null) {
						same[4] = r2(y1);
						cur.add(same);
					} else {
						double[] box = {a, b, w, r2(y), r2(y1)};
						cur.add(box);
						out.add(box);
					}
				}
			}
			prev = cur;
		}
		// The head rows were stored as {a, b, w, y0, y1}; turn them into boxes.
		for (int i = 0; i < out.size(); i++) {
			double[] b = out.get(i);
			if (b.length == 5) out.set(i, new double[] {-b[2], b[3], b[0], b[2], b[4], b[1]});
		}
		out.add(new double[] {-.36, 4.3, -.12, -.14, 4.85, .14}); // ears
		out.add(new double[] {.14, 4.3, -.12, .36, 4.85, .14});
	}

	/** Scales the piece to the given height and works out which faces can be seen. */
	private static List<float[]> finish(List<double[]> boxes, double height) {
		double top = 0;
		for (double[] b : boxes) top = Math.max(top, b[4]);
		double k = height / top;
		List<double[]> scaled = new ArrayList<>();
		for (double[] b : boxes) scaled.add(new double[] {b[0], r2(b[1] * k), b[2], b[3], r2(b[4] * k), b[5]});
		List<float[]> result = new ArrayList<>();
		for (int i = 0; i < scaled.size(); i++) {
			double[] b = scaled.get(i);
			int faces = 0;
			for (int f = 0; f < 6; f++) if (!covered(scaled, i, f)) faces |= 1 << f;
			if (faces == 0) continue;
			result.add(new float[] {(float) b[0], (float) b[1], (float) b[2], (float) b[3], (float) b[4], (float) b[5], faces});
		}
		return List.copyOf(result);
	}

	/**
	 * True if face f of box i is entirely hidden: every point of it is touched or enclosed by other boxes
	 * that fill the space just outside it.
	 */
	static boolean covered(List<double[]> boxes, int i, int f) {
		final double eps = 1e-4;
		double[] b = boxes.get(i);
		int a = FACE_AXIS[f], sign = FACE_SIGN[f];
		int u = a == 0 ? 1 : 0, v = a == 2 ? 1 : 2;
		double plane = sign > 0 ? b[a + 3] : b[a];
		double u0 = b[u], u1 = b[u + 3], v0 = b[v], v1 = b[v + 3];
		List<double[]> rects = new ArrayList<>();
		for (int j = 0; j < boxes.size(); j++) {
			if (j == i) continue;
			double[] o = boxes.get(j);
			boolean outside = sign > 0 ? o[a] <= plane + eps && o[a + 3] > plane + eps : o[a + 3] >= plane - eps && o[a] < plane - eps;
			if (!outside) continue;
			double ru0 = Math.max(u0, o[u]), ru1 = Math.min(u1, o[u + 3]), rv0 = Math.max(v0, o[v]), rv1 = Math.min(v1, o[v + 3]);
			if (ru1 > ru0 + eps && rv1 > rv0 + eps) rects.add(new double[] {ru0, ru1, rv0, rv1});
		}
		if (rects.isEmpty()) return false;
		// Exact union test: split the face along every rectangle edge and check each cell's centre.
		double[] us = edges(u0, u1, rects, 0), vs = edges(v0, v1, rects, 2);
		for (int x = 0; x + 1 < us.length; x++) {
			double cu = (us[x] + us[x + 1]) / 2;
			for (int y = 0; y + 1 < vs.length; y++) {
				double cv = (vs[y] + vs[y + 1]) / 2;
				boolean in = false;
				for (double[] r : rects) {
					if (cu >= r[0] && cu <= r[1] && cv >= r[2] && cv <= r[3]) {
						in = true;
						break;
					}
				}
				if (!in) return false;
			}
		}
		return true;
	}

	private static double[] edges(double lo, double hi, List<double[]> rects, int k) {
		java.util.TreeSet<Double> set = new java.util.TreeSet<>();
		set.add(lo);
		set.add(hi);
		for (double[] r : rects) {
			if (r[k] > lo && r[k] < hi) set.add(r[k]);
			if (r[k + 1] > lo && r[k + 1] < hi) set.add(r[k + 1]);
		}
		return set.stream().mapToDouble(Double::doubleValue).toArray();
	}
}
