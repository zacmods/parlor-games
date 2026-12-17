package com.zacmods.parlorgames.client;

import java.util.ArrayList;
import java.util.List;

import com.zacmods.parlorgames.chess.ChessGame;

/**
 * The "Turned" chess pieces: smooth meshes turned like a lathe from {@link StauntonGeometry}'s outlines,
 * with a lofted knight's head. Each mesh is built once and kept; drawing only moves it onto its square.
 * Every piece is scaled to the height clicks use, so picking works as before.
 */
final class TurnedPieces {
	/** Sides around each turned piece. */
	static final int SIDES = 16;
	/** Spacing of the points along each outline, in pixels. */
	private static final double STEP = .18;

	private static final Mesh[] LIGHT = new Mesh[ChessGame.KING + 1];
	private static final Mesh[] DARK = new Mesh[ChessGame.KING + 1];

	static {
		for (int t = ChessGame.PAWN; t <= ChessGame.KING; t++) {
			Mesh m = build(t);
			LIGHT[t] = m;
			DARK[t] = m.mirrored();
		}
	}

	private TurnedPieces() {
	}

	/** The mesh for a piece type. Dark pieces face the other way (mirrored in z), like the classic knights. */
	static Mesh mesh(int type, boolean isLight) {
		return isLight ? LIGHT[type] : DARK[type];
	}

	/**
	 * Quads in piece space (pixels). Each vertex is {x, y, z, nx, ny, nz, a, b}: position, smooth normal,
	 * and (a, b), its place on the piece's texture in pixels (projected along the quad's main axis,
	 * b measured down from the top for side faces). Each quad is wound counter-clockwise seen from outside.
	 */
	static final class Mesh {
		static final int STRIDE = 8, QUAD = 4 * STRIDE;
		final float[] v;
		/** Quads that face mostly up (crowns, collars, the top of the base), for ledge textures. */
		final boolean[] up;
		final int quads;
		/** Bounds in pixels, and the largest dimension. */
		final float minX, minY, minZ, maxX, maxY, maxZ, extent;

		Mesh(float[] v, boolean[] up) {
			this.v = v;
			this.up = up;
			this.quads = up.length;
			float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, z0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE, z1 = -Float.MAX_VALUE;
			for (int i = 0; i < v.length; i += STRIDE) {
				x0 = Math.min(x0, v[i]);
				y0 = Math.min(y0, v[i + 1]);
				z0 = Math.min(z0, v[i + 2]);
				x1 = Math.max(x1, v[i]);
				y1 = Math.max(y1, v[i + 1]);
				z1 = Math.max(z1, v[i + 2]);
			}
			minX = x0;
			minY = y0;
			minZ = z0;
			maxX = x1;
			maxY = y1;
			maxZ = z1;
			extent = Math.max(x1 - x0, Math.max(y1 - y0, z1 - z0));
			project();
		}

		/** Fills in (a, b) for every vertex, choosing one projection per quad so its texture isn't torn. */
		private void project() {
			for (int q = 0; q < quads; q++) {
				int o = q * QUAD;
				float nx = 0, ny = 0, nz = 0;
				for (int k = 0; k < 4; k++) {
					nx += v[o + k * STRIDE + 3];
					ny += v[o + k * STRIDE + 4];
					nz += v[o + k * STRIDE + 5];
				}
				float ax = Math.abs(nx), ay = Math.abs(ny), az = Math.abs(nz);
				for (int k = 0; k < 4; k++) {
					int i = o + k * STRIDE;
					float x = v[i], y = v[i + 1], z = v[i + 2];
					if (ay >= ax && ay >= az) {
						v[i + 6] = x - minX;
						v[i + 7] = z - minZ;
					} else if (az >= ax) {
						v[i + 6] = x - minX;
						v[i + 7] = maxY - y;
					} else {
						v[i + 6] = z - minZ;
						v[i + 7] = maxY - y;
					}
				}
			}
		}

		/** The same mesh reflected in z (for the dark side), with its winding reversed to stay outward-facing. */
		Mesh mirrored() {
			float[] m = new float[v.length];
			for (int q = 0; q < quads; q++) {
				for (int k = 0; k < 4; k++) {
					int src = q * QUAD + k * STRIDE, dst = q * QUAD + ((4 - k) % 4) * STRIDE;
					System.arraycopy(v, src, m, dst, STRIDE);
					m[dst + 2] = -m[dst + 2];
					m[dst + 5] = -m[dst + 5];
				}
			}
			return new Mesh(m, up.clone());
		}
	}

	// ================================================================ building

	/** Quads under construction: 4 vertices of {x, y, z, nx, ny, nz}. */
	private static final class Builder {
		final List<double[]> quads = new ArrayList<>();

		/** Adds a quad, flipping its order if needed so it faces the way its normals point. */
		void quad(double[] a, double[] b, double[] c, double[] d) {
			// Diagonals' cross product: robust even when two corners coincide (a triangle at the axis).
			double ex = c[0] - a[0], ey = c[1] - a[1], ez = c[2] - a[2];
			double fx = d[0] - b[0], fy = d[1] - b[1], fz = d[2] - b[2];
			double cx = ey * fz - ez * fy, cy = ez * fx - ex * fz, cz = ex * fy - ey * fx;
			double nx = a[3] + b[3] + c[3] + d[3], ny = a[4] + b[4] + c[4] + d[4], nz = a[5] + b[5] + c[5] + d[5];
			if (cx * cx + cy * cy + cz * cz < 1e-14) return; // nothing to draw
			double[] q = new double[24];
			double[][] order = cx * nx + cy * ny + cz * nz >= 0 ? new double[][] {a, b, c, d} : new double[][] {a, d, c, b};
			for (int k = 0; k < 4; k++) System.arraycopy(order[k], 0, q, k * 6, 6);
			quads.add(q);
		}

		/** A flat-shaded box. */
		void box(double x0, double y0, double z0, double x1, double y1, double z1) {
			double[][] faces = {
					{0, 1, 0, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1},
					{0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1},
					{0, 0, -1, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0},
					{0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1},
					{-1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0},
					{1, 0, 0, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0}};
			for (double[] f : faces) {
				double[][] p = new double[4][];
				for (int k = 0; k < 4; k++) p[k] = new double[] {f[3 + k * 3], f[4 + k * 3], f[5 + k * 3], f[0], f[1], f[2]};
				quad(p[0], p[1], p[2], p[3]);
			}
		}

		/**
		 * Turns an outline of (y, radius) points round the y axis, centred at (cx, cz). Normals are smooth
		 * except where the outline turns sharply (more than 45 degrees), so rims stay crisp.
		 */
		void lathe(double[][] pts, int sides, double cx, double cz, boolean skipBottom) {
			int n = pts.length;
			double[][] seg = new double[n - 1][]; // outward normal of each segment, (nr, ny)
			for (int k = 0; k < n - 1; k++) {
				double dy = pts[k + 1][0] - pts[k][0], dr = pts[k + 1][1] - pts[k][1], l = Math.hypot(dy, dr);
				seg[k] = l < 1e-9 ? null : new double[] {dy / l, -dr / l};
			}
			for (int k = 0; k < n - 1; k++) {
				if (seg[k] == null) continue;
				if (skipBottom && pts[k][0] < .01 && pts[k + 1][0] < .01) continue; // hidden against the board
				double[] n0 = joint(seg, k - 1, k), n1 = joint(seg, k + 1, k);
				for (int j = 0; j < sides; j++) {
					double t0 = 2 * Math.PI * j / sides, t1 = 2 * Math.PI * (j + 1) / sides;
					quad(ring(pts[k], n0, t0, cx, cz), ring(pts[k], n0, t1, cx, cz), ring(pts[k + 1], n1, t1, cx, cz), ring(pts[k + 1], n1, t0, cx, cz));
				}
			}
		}

		/** Normal where segment k meets its neighbour: shared if the turn is gentle, else segment k's own. */
		private static double[] joint(double[][] seg, int other, int k) {
			if (other < 0 || other >= seg.length || seg[other] == null) return seg[k];
			double dot = seg[other][0] * seg[k][0] + seg[other][1] * seg[k][1];
			if (dot < Math.cos(Math.toRadians(45))) return seg[k];
			double a = seg[other][0] + seg[k][0], b = seg[other][1] + seg[k][1], l = Math.hypot(a, b);
			return new double[] {a / l, b / l};
		}

		private static double[] ring(double[] p, double[] n, double t, double cx, double cz) {
			double s = Math.sin(t), c = Math.cos(t);
			return new double[] {cx + p[1] * s, p[0], cz + p[1] * c, n[0] * s, n[1], n[0] * c};
		}

		/** Turns the given part's quads about the z axis by angle (radians) around (px, py), in place. */
		void rotateZ(int from, double angle, double px, double py) {
			double s = Math.sin(angle), c = Math.cos(angle);
			for (int q = from; q < quads.size(); q++) {
				double[] v = quads.get(q);
				for (int k = 0; k < 4; k++) {
					int i = k * 6;
					double x = v[i] - px, y = v[i + 1] - py;
					v[i] = px + x * c - y * s;
					v[i + 1] = py + x * s + y * c;
					double nx = v[i + 3], ny = v[i + 4];
					v[i + 3] = nx * c - ny * s;
					v[i + 4] = nx * s + ny * c;
				}
			}
		}

		/** Scales every y by k (normals adjusted to match), then packs the mesh. */
		Mesh finish(double k) {
			float[] out = new float[quads.size() * Mesh.QUAD];
			boolean[] up = new boolean[quads.size()];
			for (int q = 0; q < quads.size(); q++) {
				double[] v = quads.get(q);
				double fny = 0;
				for (int i = 0; i < 4; i++) {
					double nx = v[i * 6 + 3], ny = v[i * 6 + 4] / k, nz = v[i * 6 + 5], l = Math.sqrt(nx * nx + ny * ny + nz * nz);
					int o = q * Mesh.QUAD + i * Mesh.STRIDE;
					out[o] = (float) v[i * 6];
					out[o + 1] = (float) (v[i * 6 + 1] * k);
					out[o + 2] = (float) v[i * 6 + 2];
					out[o + 3] = (float) (nx / l);
					out[o + 4] = (float) (ny / l);
					out[o + 5] = (float) (nz / l);
					fny += ny / l;
				}
				up[q] = fny / 4 > .7;
			}
			return new Mesh(out, up);
		}

		double top() {
			double t = 0;
			for (double[] v : quads) for (int k = 0; k < 4; k++) t = Math.max(t, v[k * 6 + 1]);
			return t;
		}
	}

	private static double[][] outline(int type) {
		int count = Math.max(16, (int) Math.round(StauntonGeometry.length(type) / STEP));
		return StauntonGeometry.smooth(type, count);
	}

	private static Mesh build(int type) {
		Builder b = new Builder();
		b.lathe(outline(type), SIDES, 0, 0, true);
		switch (type) {
			case ChessGame.ROOK -> {
				// Six merlons on the rim, each a short curved block.
				for (int k = 0; k < 6; k++) merlon(b, k * Math.PI / 3 + .2, .62, .74, 1, 3.95, 4.35);
			}
			case ChessGame.QUEEN -> {
				for (int k = 0; k < 8; k++) {
					double a = k * Math.PI / 4;
					b.lathe(ballOutline(.15, 5.36), 8, Math.sin(a) * .9, Math.cos(a) * .9, false);
				}
			}
			case ChessGame.KING -> {
				b.box(-.2, 5.8, -.2, .2, 7, .2);
				b.box(-.6, 6.3, -.2, .6, 6.68, .2);
			}
			case ChessGame.KNIGHT -> knightHead(b);
			default -> {
			}
		}
		return b.finish(StauntonGeometry.height(type) / b.top());
	}

	/** Outline of a small ball of radius r centred at height cy, bottom to top. */
	private static double[][] ballOutline(double r, double cy) {
		double[][] p = new double[7][];
		for (int i = 0; i <= 6; i++) {
			double t = -Math.PI / 2 + Math.PI * i / 6;
			p[i] = new double[] {cy + r * Math.sin(t), Math.max(0, r * Math.cos(t))};
		}
		p[0][1] = 0;
		p[6][1] = 0;
		return p;
	}

	/** A curved block on a ring: angles a0 to a0 + len, radii r0 to r1, heights y0 to y1. */
	private static void merlon(Builder b, double a0, double len, double r0, double r1, double y0, double y1) {
		final int steps = 3;
		for (int i = 0; i < steps; i++) {
			double t0 = a0 + len * i / steps, t1 = a0 + len * (i + 1) / steps;
			double s0 = Math.sin(t0), c0 = Math.cos(t0), s1 = Math.sin(t1), c1 = Math.cos(t1);
			// Outer and inner walls, then the top.
			b.quad(new double[] {r1 * s0, y0, r1 * c0, s0, 0, c0}, new double[] {r1 * s1, y0, r1 * c1, s1, 0, c1},
					new double[] {r1 * s1, y1, r1 * c1, s1, 0, c1}, new double[] {r1 * s0, y1, r1 * c0, s0, 0, c0});
			b.quad(new double[] {r0 * s0, y0, r0 * c0, -s0, 0, -c0}, new double[] {r0 * s0, y1, r0 * c0, -s0, 0, -c0},
					new double[] {r0 * s1, y1, r0 * c1, -s1, 0, -c1}, new double[] {r0 * s1, y0, r0 * c1, -s1, 0, -c1});
			b.quad(new double[] {r0 * s0, y1, r0 * c0, 0, 1, 0}, new double[] {r1 * s0, y1, r1 * c0, 0, 1, 0},
					new double[] {r1 * s1, y1, r1 * c1, 0, 1, 0}, new double[] {r0 * s1, y1, r0 * c1, 0, 1, 0});
		}
		// End caps, facing along the ring.
		for (int e = 0; e < 2; e++) {
			double t = e == 0 ? a0 : a0 + len, s = Math.sin(t), c = Math.cos(t), sign = e == 0 ? -1 : 1;
			double nx = c * sign, nz = -s * sign;
			b.quad(new double[] {r0 * s, y0, r0 * c, nx, 0, nz}, new double[] {r1 * s, y0, r1 * c, nx, 0, nz},
					new double[] {r1 * s, y1, r1 * c, nx, 0, nz}, new double[] {r0 * s, y1, r0 * c, nx, 0, nz});
		}
	}

	/**
	 * The knight's head, lofted from its side outline: each row across is a rounded rectangle whose
	 * half-width follows {@link StauntonGeometry#halfWidth}, closed at the crown, plus two ears.
	 */
	private static void knightHead(Builder b) {
		double[][] poly = StauntonGeometry.headOutline(12);
		double yTop = 0;
		for (double[] p : poly) yTop = Math.max(yTop, p[1]);
		final int rows = 24, around = 16;
		double[][][] g = new double[rows + 1][around][];
		double zc = 0;
		for (int k = 0; k <= rows; k++) {
			double y = StauntonGeometry.HEAD_BOTTOM + (yTop - .03 - StauntonGeometry.HEAD_BOTTOM) * k / rows;
			double[] xs = StauntonGeometry.scan(poly, y);
			double z0 = xs[0], z1 = xs[xs.length - 1];
			zc = (z0 + z1) / 2;
			double hz = (z1 - z0) / 2;
			double cap = y > yTop - .28 ? Math.sqrt(Math.max(.12, 1 - Math.pow((y - yTop + .28) / .3, 2))) : 1;
			for (int i = 0; i < around; i++) {
				double t = 2 * Math.PI * i / around, z = zc + hz * sp(Math.cos(t));
				g[k][i] = new double[] {StauntonGeometry.halfWidth(z, y) * cap * sp(Math.sin(t)), y, z};
			}
		}
		double[] apex = {0, yTop, zc};
		// Smooth normals: sum the face normals around each grid point.
		double[][][] n = new double[rows + 1][around][3];
		for (int k = 0; k < rows; k++) {
			for (int i = 0; i < around; i++) {
				int i1 = (i + 1) % around;
				double[] f = normal(g[k][i], g[k][i1], g[k + 1][i1], g[k + 1][i]);
				for (int[] c : new int[][] {{k, i}, {k, i1}, {k + 1, i1}, {k + 1, i}}) {
					for (int d = 0; d < 3; d++) n[c[0]][c[1]][d] += f[d];
				}
			}
		}
		for (int i = 0; i < around; i++) {
			double[] f = normal(g[rows][i], g[rows][(i + 1) % around], apex, apex);
			for (int d = 0; d < 3; d++) {
				n[rows][i][d] += f[d];
				n[rows][(i + 1) % around][d] += f[d];
			}
		}
		for (int k = 0; k < rows; k++) {
			for (int i = 0; i < around; i++) {
				int i1 = (i + 1) % around;
				b.quad(vtx(g[k][i], n[k][i]), vtx(g[k][i1], n[k][i1]), vtx(g[k + 1][i1], n[k + 1][i1]), vtx(g[k + 1][i], n[k + 1][i]));
			}
		}
		double[] up = {0, 1, 0};
		for (int i = 0; i < around; i++) {
			int i1 = (i + 1) % around;
			b.quad(vtx(g[rows][i], n[rows][i]), vtx(g[rows][i1], n[rows][i1]), vtx(apex, up), vtx(apex, up));
		}
		// Ears: small cones, tipped slightly outward.
		for (int s = -1; s <= 1; s += 2) {
			int from = b.quads.size();
			b.lathe(new double[][] {{0, 0}, {0, .12}, {.5, 0}}, 6, 0, 0, false);
			for (int q = from; q < b.quads.size(); q++) {
				double[] v = b.quads.get(q);
				for (int k = 0; k < 4; k++) {
					v[k * 6] += s * .23;
					v[k * 6 + 1] += 4.3;
					v[k * 6 + 2] += .02;
				}
			}
			b.rotateZ(from, -s * .18, s * .23, 4.3);
		}
	}

	/** Signed square root, used to round the head's cross-section into a soft-cornered rectangle. */
	private static double sp(double v) {
		return Math.signum(v) * Math.sqrt(Math.abs(v));
	}

	private static double[] normal(double[] a, double[] b, double[] c, double[] d) {
		double ex = c[0] - a[0], ey = c[1] - a[1], ez = c[2] - a[2];
		double fx = d[0] - b[0], fy = d[1] - b[1], fz = d[2] - b[2];
		double x = ey * fz - ez * fy, y = ez * fx - ex * fz, z = ex * fy - ey * fx, l = Math.sqrt(x * x + y * y + z * z);
		return l < 1e-12 ? new double[] {0, 0, 0} : new double[] {x / l, y / l, z / l};
	}

	private static double[] vtx(double[] p, double[] n) {
		double l = Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
		return l < 1e-12 ? new double[] {p[0], p[1], p[2], 0, 1, 0} : new double[] {p[0], p[1], p[2], n[0] / l, n[1] / l, n[2] / l};
	}
}
