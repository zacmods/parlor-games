package com.zacmods.parlorgames.client;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

/** Snapshot of one board part, taken each frame for rendering. Game-neutral: pieces, highlights, a ghost. */
public class BoardRenderState extends BlockEntityRenderState {
	public static final int MAX_CELLS = 19 * 19;
	public static final int MAX_HIGHLIGHTS = 2 * MAX_CELLS;

	/** Highlight styles. */
	public static final int FILL = 0, DOT = 1, CORNERS = 2, SMALL = 3;

	public boolean valid;
	/** Which part (block) of the board this renderer draws. */
	public int part;
	public int blocks, cells;
	public float cellSize;
	/** Board centre relative to this block's corner, and the board's right/forward axes. */
	public double centerX, centerZ;
	public int rightX, rightZ, forwardX, forwardZ;
	/** Which part each cell belongs to. */
	public final int[] cellPart = new int[MAX_CELLS];

	public final int[] model = new int[MAX_CELLS];
	public final boolean[] light = new boolean[MAX_CELLS];
	public final float[] lift = new float[MAX_CELLS];

	public int highlightCount;
	public final int[] hlCell = new int[MAX_HIGHLIGHTS];
	public final int[] hlStyle = new int[MAX_HIGHLIGHTS];
	public final int[] hlColor = new int[MAX_HIGHLIGHTS];
	/** Height above the board surface in pixels (used to put marks on top of stones). */
	public final float[] hlHeight = new float[MAX_HIGHLIGHTS];

	/** Height of the playing surface in pixels, and how much to shrink pieces (mini sets use smaller ones). */
	public float surfacePx = 2f;
	public float pieceScale = 1f;
	/** How chess pieces are drawn here. Reset to Classic by {@link #clear}; full-size boards set the player's choice. */
	public PieceStyle pieceStyle = PieceStyle.CLASSIC;
	/** If above 0, draw a Go grid of this many lines over the wood surface. */
	public int gridLines = 0;
	public int gridColor = 0xFF2A1C10;
	public float gridWidthPx = 0.14f;

	/** Wood surface drawn from planks textures: one wood (Go) or a two-wood checkerboard. */
	public boolean woodSurface;
	public boolean singleWood;
	public net.minecraft.resources.Identifier lightWood, darkWood;
	/** Block textures the light and dark pieces are made of (see PieceMaterials). */
	public net.minecraft.resources.Identifier lightStone, darkStone;
	/** Ledge textures and tints for chess pieces (null texture = plain); see PieceMaterials.ledgeTexture. */
	public net.minecraft.resources.Identifier lightLedge, darkLedge;
	public int lightLedgeTint = 0xFFFFFFFF, darkLedgeTint = 0xFFFFFFFF;
	/** Texels of the material texture a piece spans (see PieceMaterials.textureSpan). */
	public float lightSpan = 16f, darkSpan = 16f;
	/** Contrast adjustment: dark squares are multiplied by this, light squares get this much white on top. */
	public float darkMultiplier = 1f, lightWhiteAlpha = 0f;

	/** Board size in blocks (right, forward) and this part's height above the origin block. */
	public int blocksX, blocksZ;
	public float partY;

	/**
	 * Free-form boxes in board-local space (x, y above the origin block's bottom, z), used by the
	 * Mancala board and the Four in a Row frame. Kinds: solid smooth, solid wood, see-through.
	 */
	public static final int BOX_SOLID = 0, BOX_WOOD = 1, BOX_GHOST = 2;
	public static final int MAX_BOXES = 2500;
	public int boxCount;
	public final float[] box = new float[MAX_BOXES * 6];
	public final int[] boxColor = new int[MAX_BOXES];
	public final int[] boxPart = new int[MAX_BOXES];
	public final byte[] boxKind = new byte[MAX_BOXES];

	public void addBox(int part, int kind, int color, float x0, float y0, float z0, float x1, float y1, float z1) {
		if (boxCount >= MAX_BOXES) return;
		int i = boxCount * 6;
		box[i] = x0;
		box[i + 1] = y0;
		box[i + 2] = z0;
		box[i + 3] = x1;
		box[i + 4] = y1;
		box[i + 5] = z1;
		boxColor[boxCount] = color;
		boxPart[boxCount] = part;
		boxKind[boxCount] = (byte) kind;
		boxCount++;
	}

	/** A rough octagon (three overlapping boxes), flat in x/z, centred at (cx, cz). */
	public void addDiscXZ(int part, int kind, int color, float cx, float cz, float halfX, float halfZ, float y0, float y1) {
		addBox(part, kind, color, cx - halfX, y0, cz - halfZ * 0.6f, cx + halfX, y1, cz + halfZ * 0.6f);
		addBox(part, kind, color, cx - halfX * 0.6f, y0, cz - halfZ, cx + halfX * 0.6f, y1, cz + halfZ);
		addBox(part, kind, color, cx - halfX * 0.86f, y0, cz - halfZ * 0.86f, cx + halfX * 0.86f, y1, cz + halfZ * 0.86f);
	}

	/** A rough octagon standing in the x/y plane, centred at (cx, cy), from z0 to z1. */
	public void addDiscXY(int part, int kind, int color, float cx, float cy, float half, float z0, float z1) {
		addBox(part, kind, color, cx - half, cy - half * 0.6f, z0, cx + half, cy + half * 0.6f, z1);
		addBox(part, kind, color, cx - half * 0.6f, cy - half, z0, cx + half * 0.6f, cy + half, z1);
		addBox(part, kind, color, cx - half * 0.86f, cy - half * 0.86f, z0, cx + half * 0.86f, cy + half * 0.86f, z1);
	}

	/** A see-through preview piece (Go stone under the cursor), or -1. */
	public int ghostCell = -1;
	public int ghostModel;
	public boolean ghostLight;

	public void clear(int cells) {
		this.cells = cells;
		int n = cells * cells;
		java.util.Arrays.fill(model, 0, n, 0);
		java.util.Arrays.fill(lift, 0, n, 0f);
		highlightCount = 0;
		ghostCell = -1;
		boxCount = 0;
		pieceStyle = PieceStyle.CLASSIC;
	}

	public void piece(int cell, int modelId, boolean isLight, float liftPx) {
		model[cell] = modelId;
		light[cell] = isLight;
		lift[cell] = liftPx;
	}

	public void highlight(int cell, int style, int color, float heightPx) {
		if (cell < 0 || highlightCount >= MAX_HIGHLIGHTS) return;
		hlCell[highlightCount] = cell;
		hlStyle[highlightCount] = style;
		hlColor[highlightCount] = color;
		hlHeight[highlightCount] = heightPx;
		highlightCount++;
	}

	public void highlight(int cell, int style, int color) {
		highlight(cell, style, color, 0f);
	}
}
