package com.zacmods.parlorgames;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Maps between board cells and world space.
 *
 * <p>The board is placed facing the direction the player was looking; the placer stands on the near
 * side. The origin block is the placer's near-left (bottom) corner; the board extends right,
 * forward and up from it.
 *
 * <p>Cells are numbered row * cols + col. On flat boards row 0 is the near edge; on a vertical
 * board row 0 is the bottom. Board-local space: x runs to the placer's right and z toward the
 * placer, both centred on the board; y is height above the bottom of the origin block. Units are blocks.
 */
public final class BoardGeometry {
	public static final double PX = 1.0 / 16.0;
	/** Bottom and top of a vertical (2-block-tall) board's cell area, in blocks above the origin. */
	public static final double FRAME_BOTTOM = 2 * PX, FRAME_TOP = 30 * PX;

	public final BlockPos origin;
	public final Direction forward;
	public final Direction right;
	public final BoardKind kind;
	public final int blocksX, blocksZ, blocksY, cols, rows;
	/** Size of one cell in blocks: across (x) and along the other axis (z, or y on a vertical board). */
	public final double cellW, cellD;
	/** World coordinates of the centre of the board's footprint. */
	public final double centerX, centerZ;

	public BoardGeometry(BlockPos origin, Direction facing, BoardKind kind) {
		this.origin = origin;
		this.forward = facing;
		this.right = facing.getClockWise();
		this.kind = kind;
		this.blocksX = kind.blocksX;
		this.blocksZ = kind.blocksZ;
		this.blocksY = kind.blocksY;
		this.cols = kind.cols;
		this.rows = kind.rows;
		this.cellW = (double) blocksX / cols;
		this.cellD = kind.vertical ? (FRAME_TOP - FRAME_BOTTOM) / rows : (double) blocksZ / rows;
		int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
		for (int part = 0; part < kind.partCount(); part++) {
			BlockPos p = partPos(part);
			minX = Math.min(minX, p.getX());
			minZ = Math.min(minZ, p.getZ());
			maxX = Math.max(maxX, p.getX());
			maxZ = Math.max(maxZ, p.getZ());
		}
		this.centerX = (minX + maxX + 1) / 2.0;
		this.centerZ = (minZ + maxZ + 1) / 2.0;
	}

	// ---------------------------------------------------------------- parts

	/** Part numbering: part = x + blocksX * (z + blocksZ * y). Part 0 is the origin. */
	public static BlockPos partPos(BlockPos origin, Direction facing, BoardKind kind, int part) {
		int x = part % kind.blocksX;
		int rest = part / kind.blocksX;
		int z = rest % kind.blocksZ;
		int y = rest / kind.blocksZ;
		BlockPos p = origin;
		Direction right = facing.getClockWise();
		for (int i = 0; i < x; i++) p = p.relative(right);
		for (int i = 0; i < z; i++) p = p.relative(facing);
		for (int i = 0; i < y; i++) p = p.relative(Direction.UP);
		return p;
	}

	public static BlockPos originFromPart(BlockPos partPos, Direction facing, BoardKind kind, int part) {
		int x = part % kind.blocksX;
		int rest = part / kind.blocksX;
		int z = rest % kind.blocksZ;
		int y = rest / kind.blocksZ;
		BlockPos p = partPos;
		Direction left = facing.getCounterClockWise();
		Direction back = facing.getOpposite();
		for (int i = 0; i < x; i++) p = p.relative(left);
		for (int i = 0; i < z; i++) p = p.relative(back);
		for (int i = 0; i < y; i++) p = p.relative(Direction.DOWN);
		return p;
	}

	public BlockPos partPos(int part) {
		return partPos(origin, forward, kind, part);
	}

	public int col(int cell) {
		return cell % cols;
	}

	public int row(int cell) {
		return cell / cols;
	}

	/** Which part (block) a cell's centre lies in. */
	public int partOfCell(int cell) {
		int bx = clamp((int) Math.floor((col(cell) + 0.5) * cellW), blocksX);
		if (kind.vertical) {
			int by = clamp((int) Math.floor(cellLocalY(cell)), blocksY);
			return bx + blocksX * blocksZ * by;
		}
		int bz = clamp((int) Math.floor((row(cell) + 0.5) * cellD), blocksZ);
		return bx + blocksX * bz;
	}

	private static int clamp(int v, int n) {
		return Math.max(0, Math.min(n - 1, v));
	}

	// ---------------------------------------------------------------- coordinates

	public double cellLocalX(int cell) {
		return -blocksX / 2.0 + (col(cell) + 0.5) * cellW;
	}

	/** Flat boards: the cell's z. */
	public double cellLocalZ(int cell) {
		return blocksZ / 2.0 - (row(cell) + 0.5) * cellD;
	}

	/** Vertical boards: the cell's height above the origin block's bottom. */
	public double cellLocalY(int cell) {
		return FRAME_BOTTOM + (row(cell) + 0.5) * cellD;
	}

	public double worldX(double lx, double lz) {
		return centerX + lx * right.getStepX() - lz * forward.getStepX();
	}

	public double worldZ(double lx, double lz) {
		return centerZ + lx * right.getStepZ() - lz * forward.getStepZ();
	}

	public double surfaceY() {
		return origin.getY() + kind.surfacePx * PX;
	}

	/** Flat boards: cell under a world-space point on the board, or -1. */
	public int cellAt(double wx, double wz) {
		double dx = wx - centerX, dz = wz - centerZ;
		double lx = dx * right.getStepX() + dz * right.getStepZ();
		double lz = -(dx * forward.getStepX() + dz * forward.getStepZ());
		int col = (int) Math.floor((lx + blocksX / 2.0) / cellW);
		int row = (int) Math.floor((blocksZ / 2.0 - lz) / cellD);
		if (col < 0 || col >= cols || row < 0 || row >= rows) return -1;
		return row * cols + col;
	}

	// ---------------------------------------------------------------- picking

	/** Supplies the height in pixels of whatever stands on a cell (0 for nothing). */
	public interface HeightLookup {
		double heightPx(int cell);
	}

	/**
	 * Flat boards: finds the cell the player is pointing at. Pieces count as solid boxes, so
	 * pointing at the top of a tall piece selects that piece rather than the cell behind it.
	 *
	 * @return the cell, or -1 if the ray misses the board
	 */
	public int pick(Vec3 eye, Vec3 dir, double reach, double pieceHalfWidthPx, HeightLookup heights) {
		if (kind.vertical) return pickColumn(eye, dir, reach);
		double bestT = Double.MAX_VALUE;
		int best = -1;
		double top = surfaceY();

		if (dir.y < -1.0e-6) {
			double t = (top - eye.y) / dir.y;
			if (t > 0 && t <= reach) {
				int c = cellAt(eye.x + dir.x * t, eye.z + dir.z * t);
				if (c >= 0) {
					bestT = t;
					best = c;
				}
			}
		}

		double hw = pieceHalfWidthPx * PX;
		for (int c = 0; c < cols * rows; c++) {
			double h = heights.heightPx(c);
			if (h <= 0) continue;
			double lx = cellLocalX(c), lz = cellLocalZ(c);
			double cx = worldX(lx, lz), cz = worldZ(lx, lz);
			double t = rayBox(eye, dir, cx - hw, top, cz - hw, cx + hw, top + h * PX, cz + hw);
			if (t >= 0 && t <= reach && t < bestT) {
				bestT = t;
				best = c;
			}
		}
		return best;
	}

	/**
	 * Vertical boards: the column the player is pointing at (where the ray crosses the frame's
	 * plane), or -1. Pointing above the frame still picks the column below.
	 */
	public int pickColumn(Vec3 eye, Vec3 dir, double reach) {
		double nx = forward.getStepX(), nz = forward.getStepZ();
		double denom = dir.x * nx + dir.z * nz;
		if (Math.abs(denom) < 1.0e-6) return -1;
		double t = ((centerX - eye.x) * nx + (centerZ - eye.z) * nz) / denom;
		if (t <= 0 || t > reach) return -1;
		double hx = eye.x + dir.x * t, hy = eye.y + dir.y * t, hz = eye.z + dir.z * t;
		double dx = hx - centerX, dz = hz - centerZ;
		double lx = dx * right.getStepX() + dz * right.getStepZ();
		double ly = hy - origin.getY();
		if (ly < 0 || ly > blocksY + 0.5) return -1;
		int col = (int) Math.floor((lx + blocksX / 2.0) / cellW);
		return col >= 0 && col < cols ? col : -1;
	}

	/** Slab-method ray/box test. Returns the entry distance, or -1 on a miss. */
	private static double rayBox(Vec3 o, Vec3 d, double x0, double y0, double z0, double x1, double y1, double z1) {
		double tMin = 0, tMax = Double.MAX_VALUE;
		double[] origin = {o.x, o.y, o.z};
		double[] dir = {d.x, d.y, d.z};
		double[] lo = {x0, y0, z0};
		double[] hi = {x1, y1, z1};
		for (int i = 0; i < 3; i++) {
			if (Math.abs(dir[i]) < 1.0e-9) {
				if (origin[i] < lo[i] || origin[i] > hi[i]) return -1;
			} else {
				double t1 = (lo[i] - origin[i]) / dir[i];
				double t2 = (hi[i] - origin[i]) / dir[i];
				if (t1 > t2) {
					double tmp = t1;
					t1 = t2;
					t2 = tmp;
				}
				tMin = Math.max(tMin, t1);
				tMax = Math.min(tMax, t2);
				if (tMin > tMax) return -1;
			}
		}
		return tMin;
	}
}
