package com.zacmods.parlorgames.client;

import java.util.ArrayList;
import java.util.List;

import com.zacmods.parlorgames.chess.ChessGame;
import com.zacmods.parlorgames.session.ChessSession;

/**
 * Shapes shared by the Detailed and Turned chess pieces, in pixels (1/16 block), centred on the square
 * with y starting at the board surface. Each piece but the knight is a turned (lathe) outline, given as
 * (y, radius) points and smoothed with a centripetal Catmull-Rom curve. The knight's head is a side
 * outline (z, y) facing -z, with a half-width that narrows toward the muzzle and the mane.
 * Pure geometry, no Minecraft types; everything here is built once.
 */
final class StauntonGeometry {
	private StauntonGeometry() {
	}

	/** The height clicks use for each piece type (ChessSession); every style is scaled to match it. */
	static double height(int type) {
		return ChessSession.PIECE_HEIGHT_PX[type];
	}

	// ---------------------------------------------------------------- turned outlines

	/** Foot of radius R: a flat base, a bead, then a cove up into the stem. Ends at y = 1. */
	private static List<double[]> base(double r) {
		List<double[]> p = new ArrayList<>();
		double[][] pts = {{0, 0}, {0, r}, {.2, r}, {.28, r * .97}, {.33, r * .9}, {.38, r * .9}, {.48, r * .93}, {.58, r * .9},
				{.65, r * .8}, {.72, r * .7}, {.85, r * .62}, {1, r * .57}};
		for (double[] q : pts) p.add(q);
		return p;
	}

	private static List<double[]> add(List<double[]> p, double... yr) {
		for (int i = 0; i + 1 < yr.length; i += 2) p.add(new double[] {yr[i], yr[i + 1]});
		return p;
	}

	/** Continues the outline over the top half of a ball centred at cy, from height fromY to the top. */
	private static List<double[]> ball(List<double[]> p, double cy, double rad, double fromY) {
		double t0 = Math.asin(Math.max(-1, Math.min(1, (fromY - cy) / rad)));
		for (int i = 1; i <= 12; i++) {
			double t = t0 + (Math.PI / 2 - t0) * i / 12;
			p.add(new double[] {cy + rad * Math.sin(t), Math.max(0, rad * Math.cos(t))});
		}
		return p;
	}

	/** Raw outline points (y, radius) for a chess piece type, before smoothing. */
	static List<double[]> outline(int type) {
		return switch (type) {
			case ChessGame.PAWN -> ball(add(base(1.25), 1.15, .62, 1.5, .52, 1.9, .44, 2.08, .42, 2.12, .66, 2.2, .74, 2.3, .74,
					2.36, .6, 2.4, .44), 2.98, .7, 2.42);
			case ChessGame.ROOK -> add(base(1.42), 1.1, .8, 1.4, .74, 2.4, .68, 2.9, .68, 3.05, .74, 3.12, .86, 3.22, .88, 3.3, .84,
					3.36, .94, 3.5, 1, 3.95, 1, 3.95, .74, 3.82, .74, 3.82, 0);
			case ChessGame.KNIGHT -> add(base(1.35), 1.08, .78, 1.15, .8, 1.22, .76, 1.26, .6, 1.28, 0);
			case ChessGame.BISHOP -> ball(add(base(1.32), 1.1, .66, 1.6, .55, 2.3, .46, 2.8, .44, 2.98, .48, 3.04, .64, 3.12, .7,
					3.2, .68, 3.25, .52, 3.3, .66, 3.38, .72, 3.45, .68, 3.5, .5, 3.6, .48, 3.8, .58, 4.05, .66, 4.3, .66, 4.55, .58,
					4.75, .44, 4.9, .28, 4.98, .14, 5.02, .1), 5.18, .18, 5.04);
			case ChessGame.QUEEN -> ball(add(base(1.45), 1.1, .72, 1.6, .6, 2.5, .5, 3.2, .47, 3.45, .5, 3.52, .7, 3.6, .78, 3.7, .76,
					3.76, .56, 3.82, .76, 3.92, .86, 4.02, .84, 4.08, .62, 4.2, .58, 4.5, .66, 4.8, .8, 5.05, .94, 5.2, 1, 5.26, .98,
					5.28, .8, 5.24, .55, 5.3, .46, 5.45, .4, 5.58, .28, 5.62, .16), 5.78, .2, 5.64);
			case ChessGame.KING -> add(base(1.5), 1.1, .78, 1.6, .66, 2.6, .55, 3.5, .52, 3.8, .56, 3.86, .76, 3.95, .84, 4.05, .82,
					4.1, .62, 4.16, .84, 4.27, .94, 4.38, .92, 4.43, .68, 4.55, .62, 4.85, .7, 5.15, .84, 5.38, .94, 5.46, .92, 5.5, .7,
					5.6, .6, 5.75, .48, 5.88, .3, 5.94, .16, 5.96, 0);
			default -> throw new IllegalArgumentException("not a chess piece: " + type);
		};
	}

	/**
	 * The outline smoothed by a centripetal Catmull-Rom curve and resampled at even spacing along it:
	 * {@code count + 1} points (y, radius), from the axis at the bottom to the axis at the top.
	 */
	static double[][] smooth(int type, int count) {
		List<double[]> raw = outline(type);
		// Drop repeated points, which would give zero-length tangents.
		List<double[]> pts = new ArrayList<>();
		for (double[] p : raw) {
			if (pts.isEmpty() || Math.hypot(p[0] - pts.getLast()[0], p[1] - pts.getLast()[1]) > 1e-9) pts.add(p);
		}
		int n = pts.size();
		final int per = 48;
		List<double[]> dense = new ArrayList<>();
		for (int i = 0; i < n - 1; i++) {
			double[] p1 = pts.get(i), p2 = pts.get(i + 1);
			double[] p0 = i > 0 ? pts.get(i - 1) : new double[] {2 * p1[0] - p2[0], 2 * p1[1] - p2[1]};
			double[] p3 = i + 2 < n ? pts.get(i + 2) : new double[] {2 * p2[0] - p1[0], 2 * p2[1] - p1[1]};
			double dt0 = Math.pow(dist2(p0, p1), .25), dt1 = Math.pow(dist2(p1, p2), .25), dt2 = Math.pow(dist2(p2, p3), .25);
			if (dt1 < 1e-4) dt1 = 1;
			if (dt0 < 1e-4) dt0 = dt1;
			if (dt2 < 1e-4) dt2 = dt1;
			double[][] cy = cubic(p0[0], p1[0], p2[0], p3[0], dt0, dt1, dt2);
			double[][] cr = cubic(p0[1], p1[1], p2[1], p3[1], dt0, dt1, dt2);
			for (int k = i == 0 ? 0 : 1; k <= per; k++) {
				double t = (double) k / per;
				dense.add(new double[] {eval(cy, t), eval(cr, t)});
			}
		}
		double[] len = new double[dense.size()];
		for (int i = 1; i < dense.size(); i++) {
			len[i] = len[i - 1] + Math.sqrt(dist2(dense.get(i - 1), dense.get(i)));
		}
		double total = len[len.length - 1];
		double[][] out = new double[count + 1][];
		int j = 0;
		for (int i = 0; i <= count; i++) {
			double target = total * i / count;
			while (j < len.length - 2 && len[j + 1] < target) j++;
			double seg = len[j + 1] - len[j], f = seg > 0 ? (target - len[j]) / seg : 0;
			f = Math.max(0, Math.min(1, f));
			double[] a = dense.get(j), b = dense.get(j + 1);
			out[i] = new double[] {a[0] + (b[0] - a[0]) * f, Math.max(0, a[1] + (b[1] - a[1]) * f)};
		}
		out[0][1] = 0;
		out[count][1] = 0;
		return out;
	}

	/** Length of the smoothed outline, to choose how many points a mesh needs. */
	static double length(int type) {
		double[][] p = smooth(type, 200);
		double l = 0;
		for (int i = 1; i < p.length; i++) l += Math.sqrt(dist2(p[i - 1], p[i]));
		return l;
	}

	private static double dist2(double[] a, double[] b) {
		double dy = a[0] - b[0], dr = a[1] - b[1];
		return dy * dy + dr * dr;
	}

	/** Coefficients of a non-uniform Catmull-Rom segment between x1 and x2. */
	private static double[][] cubic(double x0, double x1, double x2, double x3, double dt0, double dt1, double dt2) {
		double t1 = (x1 - x0) / dt0 - (x2 - x0) / (dt0 + dt1) + (x2 - x1) / dt1;
		double t2 = (x2 - x1) / dt1 - (x3 - x1) / (dt1 + dt2) + (x3 - x2) / dt2;
		t1 *= dt1;
		t2 *= dt1;
		return new double[][] {{x1, t1, -3 * x1 + 3 * x2 - 2 * t1 - t2, 2 * x1 - 2 * x2 + t1 + t2}};
	}

	private static double eval(double[][] c, double t) {
		double[] k = c[0];
		return k[0] + t * (k[1] + t * (k[2] + t * k[3]));
	}

	/** Largest radius of the outline at height y (the outer surface where the outline folds back). */
	static double radiusAt(double[][] poly, double y) {
		double r = 0;
		for (int i = 1; i < poly.length; i++) {
			double ya = poly[i - 1][0], yb = poly[i][0];
			if ((y - ya) * (y - yb) <= 0 && ya != yb) {
				double ra = poly[i - 1][1], rb = poly[i][1];
				r = Math.max(r, ra + (rb - ra) * (y - ya) / (yb - ya));
			}
		}
		return r;
	}

	// ---------------------------------------------------------------- knight

	/** Side outline of the knight's head, (z, y): muzzle toward -z, mane at +z. Ears are added separately. */
	private static final double[][] HEAD = {{.95, 1.2}, {1.05, 1.8}, {1.05, 2.4}, {.95, 3}, {.75, 3.6}, {.5, 4.1}, {.2, 4.42},
			{-.3, 4.36}, {-.7, 4}, {-1.05, 3.55}, {-1.35, 3.15}, {-1.52, 2.92}, {-1.55, 2.72}, {-1.42, 2.58}, {-1.1, 2.55},
			{-.7, 2.6}, {-.45, 2.45}, {-.5, 2.2}, {-.65, 1.9}, {-.8, 1.55}, {-.85, 1.2}};

	/** Where the head meets the knight's base. */
	static final double HEAD_BOTTOM = 1.2;

	/**
	 * The head outline as a closed polygon of (z, y) points: a uniform Catmull-Rom spline through
	 * {@link #HEAD}, {@code perPoint} samples per control point, closed by a straight line along the bottom.
	 */
	static double[][] headOutline(int perPoint) {
		int n = HEAD.length, res = perPoint * n;
		double[][] out = new double[res + 1][];
		for (int i = 0; i <= res; i++) {
			double p = (n - 1) * (double) i / res;
			int k = (int) Math.floor(p);
			double w = p - k;
			double[] p0 = HEAD[k == 0 ? k : k - 1], p1 = HEAD[Math.min(k, n - 1)];
			double[] p2 = HEAD[k > n - 2 ? n - 1 : k + 1], p3 = HEAD[k > n - 3 ? n - 1 : k + 2];
			out[i] = new double[] {catmull(w, p0[0], p1[0], p2[0], p3[0]), catmull(w, p0[1], p1[1], p2[1], p3[1])};
		}
		return out;
	}

	private static double catmull(double t, double p0, double p1, double p2, double p3) {
		double v0 = (p2 - p0) * .5, v1 = (p3 - p1) * .5, t2 = t * t, t3 = t * t2;
		return (2 * p1 - 2 * p2 + v0 + v1) * t3 + (-3 * p1 + 3 * p2 - 2 * v0 - v1) * t2 + v0 * t + p1;
	}

	/** Sorted z values where a horizontal line at height y crosses the polygon. */
	static double[] scan(double[][] poly, double y) {
		double[] xs = new double[poly.length];
		int count = 0;
		for (int i = 0; i < poly.length; i++) {
			double[] a = poly[i], b = poly[(i + 1) % poly.length];
			if ((a[1] <= y) != (b[1] <= y)) xs[count++] = a[0] + (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]);
		}
		double[] r = java.util.Arrays.copyOf(xs, count);
		java.util.Arrays.sort(r);
		return r;
	}

	/** Half the head's thickness at (z, y): full at the chest, narrower at the muzzle, the mane and the crown. */
	static double halfWidth(double z, double y) {
		double w = y < 2.4 ? .62 : y < 2.9 ? .62 - (y - 2.4) / .5 * .12 : .5;
		if (z < -.8) w *= 1 - Math.min(1, (-.8 - z) / .7) * .3;
		if (z > .5) w *= 1 - Math.min(1, (z - .5) / .55) * .55;
		if (y > 4.05) w *= 1 - Math.min(1, (y - 4.05) / .4) * .3;
		return w;
	}
}
