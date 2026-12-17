package com.zacmods.parlorgames.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.zacmods.parlorgames.BoardGeometry;
import com.zacmods.parlorgames.BoardKind;
import com.zacmods.parlorgames.connectfour.ConnectFourGame;
import com.zacmods.parlorgames.gomoku.GomokuGame;
import com.zacmods.parlorgames.mancala.MancalaGame;
import com.zacmods.parlorgames.reversi.ReversiGame;
import com.zacmods.parlorgames.session.ConnectFourSession;
import com.zacmods.parlorgames.session.GomokuSession;
import com.zacmods.parlorgames.session.MancalaSession;
import com.zacmods.parlorgames.session.ReversiSession;
import net.minecraft.network.chat.Component;
import com.zacmods.parlorgames.ParlorGames;
import com.zacmods.parlorgames.block.AbstractBoardBlock;
import com.zacmods.parlorgames.block.GameBoardBlockEntity;
import com.zacmods.parlorgames.checkers.CheckersGame;
import com.zacmods.parlorgames.chess.ChessGame;
import com.zacmods.parlorgames.go.GoGame;
import com.zacmods.parlorgames.session.BoardSession;
import com.zacmods.parlorgames.session.CheckersSession;
import com.zacmods.parlorgames.session.ChessSession;
import com.zacmods.parlorgames.session.GoSession;

/**
 * Draws the pieces and highlights for one block of a board. Every block of a board has its own
 * block entity, so each draws only the cells over it and is culled correctly on its own.
 */
public class BoardRenderer implements BlockEntityRenderer<GameBoardBlockEntity, BoardRenderState> {
	private static final SpriteId PIECE_SPRITE = new SpriteId(TextureAtlas.LOCATION_BLOCKS, ParlorGames.id("block/piece"));

	private static final float PX = 1f / 16f;

	private static final int GHOST_ALPHA = 0x90;

	private static final int HOVER = 0x40FFFFFF;
	private static final int SELECTED = 0x8034C759;
	private static final int LAST_MOVE = 0x60F7D94C;
	private static final int CHECK = 0x99FF3030;
	private static final int LEGAL_DOT = 0x9925803A;
	private static final int LEGAL_CAPTURE = 0xAAD04040;
	private static final int MUST_CAPTURE = 0xAAE0A020;
	private static final int PROMO_BACKDROP = 0xD0E8E8E8;
	private static final int PROMO_BACKDROP_DARK = 0xD0303030;
	private static final int GO_LAST_MOVE = 0xFFD03030;
	private static final int GO_TERRITORY_BLACK = 0xFF1A1A1A;
	private static final int GO_TERRITORY_WHITE = 0xFFF8F8F8;
	private static final int GO_SCORING_HOVER = 0xC0FF7070;

	/** Highlights ignore world light so they stay readable at night. */
	private static final int FULL_BRIGHT = 0x00F000F0;
	/** Approximate vanilla face shading: up, down, north/south, east/west. */
	private static final float SHADE_UP = 1.0f, SHADE_DOWN = 0.5f, SHADE_NS = 0.8f, SHADE_EW = 0.6f;

	public BoardRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public BoardRenderState createRenderState() {
		return new BoardRenderState();
	}

	// ================================================================ extraction

	@Override
	public void extractRenderState(GameBoardBlockEntity be, BoardRenderState s, float tickProgress, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
		BlockEntityRenderer.super.extractRenderState(be, s, tickProgress, cameraPos, crumblingOverlay);
		s.valid = false;

		Level level = be.getLevel();
		BlockState blockState = be.getBlockState();
		if (level == null || !(blockState.getBlock() instanceof AbstractBoardBlock)) return;

		BlockPos me = be.getBlockPos();
		BoardGeometry geo = AbstractBoardBlock.geometryFor(blockState, me);
		GameBoardBlockEntity board = be;
		if (!be.isOrigin()) {
			board = level.getBlockEntity(geo.origin) instanceof GameBoardBlockEntity o && o.isOrigin() ? o : null;
		}
		if (board == null) return;

		s.part = AbstractBoardBlock.partOf(blockState);
		BoardKind kind = board.kind();
		boolean square = kind == BoardKind.CHECKERBOARD || kind.isGo();
		s.blocks = geo.blocksX;
		s.blocksX = geo.blocksX;
		s.blocksZ = geo.blocksZ;
		s.partY = me.getY() - geo.origin.getY();
		s.cellSize = (float) geo.cellW;
		s.centerX = geo.centerX - me.getX();
		s.centerZ = geo.centerZ - me.getZ();
		s.rightX = geo.right.getStepX();
		s.rightZ = geo.right.getStepZ();
		s.forwardX = geo.forward.getStepX();
		s.forwardZ = geo.forward.getStepZ();
		// Square boards draw cells; Mancala and Four in a Row draw free-form boxes instead.
		s.clear(square ? geo.cols : 0);
		s.surfacePx = kind.surfacePx;
		s.pieceScale = 1f;
		s.gridLines = 0;
		if (square) for (int c = 0; c < geo.cols * geo.rows; c++) s.cellPart[c] = geo.partOfCell(c);
		// The player's piece style, simplified on far-away boards. Measured to the board's centre so every
		// part of one board picks the same style.
		double dx = geo.centerX - cameraPos.x, dy = geo.origin.getY() + 0.5 - cameraPos.y, dz = geo.centerZ - cameraPos.z;
		s.pieceStyle = PieceStyle.get().forDistance(Math.sqrt(dx * dx + dy * dy + dz * dz));

		applyWoods(s, board.woods(), geo.cols, kind.isGo(), 0.3f);
		if (!square) {
			s.woodSurface = false;
			s.gridLines = 0;
		}

		BoardSession session = board.session();
		int hover = hoveredCell(geo, session, tickProgress);
		if (session instanceof MancalaSession mancala) {
			extractMancala(s, geo, mancala, hover, be.getBlockPos().equals(geo.origin), com.zacmods.parlorgames.mancala.SeedStyle.colors(board.woods().seeds()));
		} else if (session instanceof ConnectFourSession c4) {
			extractConnectFour(s, geo, c4, hover, com.zacmods.parlorgames.connectfour.DiscColors.colors(board.woods().dyes()));
		} else if (session instanceof ReversiSession reversi) {
			extractReversi(s, reversi, hover);
		} else if (session instanceof GomokuSession gomoku) {
			extractGomoku(s, gomoku, hover);
		} else if (session instanceof ChessSession chess) {
			extractChess(s, chess, hover);
		} else if (session instanceof CheckersSession checkers) {
			extractCheckers(s, checkers, hover);
		} else if (session instanceof GoSession go) {
			extractGo(s, go, hover);
		}
		s.valid = true;
	}

	/** Fills in the wood surface (and, for Go, the grid) from the woods the board was crafted from. */
	static void applyWoods(BoardRenderState s, com.zacmods.parlorgames.wood.BoardWoods woods, int cells, boolean go, float gridWidthPx) {
		String[] stones = com.zacmods.parlorgames.wood.PieceMaterials.pair(woods.stones());
		s.lightStone = net.minecraft.resources.Identifier.withDefaultNamespace(com.zacmods.parlorgames.wood.PieceMaterials.texture(stones[0]));
		s.darkStone = net.minecraft.resources.Identifier.withDefaultNamespace(com.zacmods.parlorgames.wood.PieceMaterials.texture(stones[1]));
		String lightLedge = com.zacmods.parlorgames.wood.PieceMaterials.ledgeTexture(stones[0]);
		String darkLedge = com.zacmods.parlorgames.wood.PieceMaterials.ledgeTexture(stones[1]);
		s.lightLedge = lightLedge == null ? null : net.minecraft.resources.Identifier.withDefaultNamespace(lightLedge);
		s.darkLedge = darkLedge == null ? null : net.minecraft.resources.Identifier.withDefaultNamespace(darkLedge);
		s.lightLedgeTint = com.zacmods.parlorgames.wood.PieceMaterials.ledgeTint(stones[0]);
		s.darkLedgeTint = com.zacmods.parlorgames.wood.PieceMaterials.ledgeTint(stones[1]);
		s.lightSpan = com.zacmods.parlorgames.wood.PieceMaterials.textureSpan(stones[0]);
		s.darkSpan = com.zacmods.parlorgames.wood.PieceMaterials.textureSpan(stones[1]);
		s.woodSurface = true;
		s.gridLines = 0;
		if (woods.single()) {
			s.singleWood = true;
			s.lightWood = com.zacmods.parlorgames.wood.Woods.planksTexture(woods.first());
			s.darkWood = s.lightWood;
			s.darkMultiplier = 1f;
			s.lightWhiteAlpha = 0f;
		} else {
			com.zacmods.parlorgames.wood.Woods.Contrast c = com.zacmods.parlorgames.wood.Woods.contrast(woods.first(), woods.second());
			s.singleWood = false;
			s.lightWood = com.zacmods.parlorgames.wood.Woods.planksTexture(c.lightWood());
			s.darkWood = com.zacmods.parlorgames.wood.Woods.planksTexture(c.darkWood());
			s.darkMultiplier = c.darkMultiplier();
			s.lightWhiteAlpha = c.lightWhiteAlpha();
		}
		if (go) {
			s.gridLines = cells;
			s.gridWidthPx = gridWidthPx;
			// Dark lines on light wood, light lines on dark wood.
			s.gridColor = com.zacmods.parlorgames.wood.Woods.luminance(woods.first()) > 0.42f ? 0xFF2A1C10 : 0xFFE8DCC0;
		}
	}

	/** The cell under the crosshair, if the crosshair is on this board. */
	private static int hoveredCell(BoardGeometry geo, BoardSession session, float tickProgress) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			return -1;
		}
		BlockPos target = hit.getBlockPos();
		boolean onThisBoard = false;
		for (int part = 0; part < geo.kind.partCount(); part++) {
			if (geo.partPos(part).equals(target)) onThisBoard = true;
		}
		if (!onThisBoard) return -1;
		Vec3 eye = mc.player.getEyePosition(tickProgress);
		Vec3 look = mc.player.getViewVector(tickProgress);
		return geo.pick(eye, look, AbstractBoardBlock.PICK_REACH, session.pieceHalfWidthPx(), session::heightAt);
	}

	private static final int GO_LAST_MOVE_MARK = 0xFFD03030;
	private static final int WIN_MARK = 0xC060E060;

	private static void extractReversi(BoardRenderState s, ReversiSession session, int hover) {
		ReversiGame game = session.game();
		for (int c = 0; c < 64; c++) {
			int v = game.at(c);
			if (v != ReversiGame.EMPTY) s.piece(c, PieceModels.REVERSI_DISC, v == ReversiGame.WHITE, 0f);
		}
		float top = (float) ReversiSession.DISC_HEIGHT_PX + 0.02f;
		if (game.lastMove() >= 0) s.highlight(game.lastMove(), BoardRenderState.SMALL, GO_LAST_MOVE_MARK, top);
		if (!game.isOver()) {
			for (int c : game.legalMoves()) s.highlight(c, BoardRenderState.DOT, LEGAL_DOT, 0.04f);
			if (hover >= 0 && game.isLegal(hover)) {
				s.ghostCell = hover;
				s.ghostModel = PieceModels.REVERSI_DISC;
				s.ghostLight = !game.isBlackToMove();
			}
		}
	}

	private static void extractGomoku(BoardRenderState s, GomokuSession session, int hover) {
		GomokuGame game = session.game();
		int n = game.size() * game.size();
		for (int p = 0; p < n; p++) {
			int v = game.at(p);
			if (v != GomokuGame.EMPTY) s.piece(p, PieceModels.GO_STONE, v == GomokuGame.WHITE, 0f);
		}
		float top = (float) GoSession.STONE_HEIGHT_PX + 0.02f;
		for (int p : game.winLine()) s.highlight(p, BoardRenderState.SMALL, WIN_MARK, top + 0.01f);
		if (game.lastMove() >= 0 && !game.isOver()) s.highlight(game.lastMove(), BoardRenderState.SMALL, GO_LAST_MOVE_MARK, top);
		if (hover >= 0 && game.isLegal(hover)) {
			s.ghostCell = hover;
			s.ghostModel = PieceModels.GO_STONE;
			s.ghostLight = !game.isBlackToMove();
		}
	}

	static final int PIT_COLOR = 0xFF2E1F14;
	/** Last hover text shown per Mancala board, so the message is only sent when it changes. */
	private static final java.util.Map<BlockPos, String> MANCALA_HOVER = new java.util.HashMap<>();

	private static void extractMancala(BoardRenderState s, BoardGeometry geo, MancalaSession session, int hover, boolean origin, int[] seedColors) {
		MancalaGame game = session.game();
		float px = (float) BoardGeometry.PX;
		float surface = geo.kind.surfacePx * px;
		// Board top in the chosen wood, one box per block.
		for (int part = 0; part < 2; part++) {
			float x0 = -1f + part;
			s.addBox(part, BoardRenderState.BOX_WOOD, 0xFFFFFFFF, x0, 0f, -0.5f, x0 + 1f, surface + 0.002f, 0.5f);
		}
		float y0 = surface + 0.004f, y1 = surface + 0.006f;
		for (int cell = 0; cell < 16; cell++) {
			int col = cell % 8, row = cell / 8;
			int pit = MancalaSession.pitOfCell(cell);
			boolean store = col == 0 || col == 7;
			if (store && row == 1) continue;
			float cx = (float) geo.cellLocalX(cell);
			float cz = store ? 0f : (float) geo.cellLocalZ(cell);
			float halfX = 1.75f * px, halfZ = (store ? 6.5f : 3.0f) * px;
			int part = cx < 0 ? 0 : 1;
			s.addDiscXZ(part, BoardRenderState.BOX_SOLID, PIT_COLOR, cx, cz, halfX, halfZ, y0, y1);
			addSeeds(s, part, pit, game.seeds(pit), cx, cz, halfX, halfZ, y1, 0.8f * px, seedColors);
			boolean hovered = hover >= 0 && MancalaSession.pitOfCell(hover) == pit;
			if (hovered && game.isLegal(pit)) {
				s.addDiscXZ(part, BoardRenderState.BOX_GHOST, 0x50FFFFFF, cx, cz, halfX * 1.1f, halfZ * 1.05f, y1, y1 + 0.004f);
			}
			if (pit == game.lastPit() && !game.isOver()) {
				s.addDiscXZ(part, BoardRenderState.BOX_GHOST, 0x40F7D94C, cx, cz, halfX * 1.15f, halfZ * 1.1f, y0 - 0.001f, y0);
			}
		}
		if (origin) showMancalaHover(geo, game, hover);
	}

	/** Seeds piled in a pit, three across, in layers when the pit is full. {@code seed} is a seed's size. */
	static void addSeeds(BoardRenderState s, int part, int pit, int count, float cx, float cz, float halfX, float halfZ, float y,
			float seed, int[] colors) {
		float px = seed / 0.8f;
		int perRow = 3;
		int rows = Math.max(1, (int) ((halfZ * 2 - seed) / (seed * 1.15f)));
		int perLayer = perRow * rows;
		for (int i = 0; i < count; i++) {
			int layer = i / perLayer, k = i % perLayer;
			int r = k / perRow, c = k % perRow;
			// A little offset per seed so they don't look like a grid.
			float jx = (((pit * 31 + i * 17) % 7) - 3) * 0.05f * px;
			float jz = (((pit * 13 + i * 29) % 7) - 3) * 0.05f * px;
			float x = cx + (c - 1) * seed * 1.1f + jx + (layer % 2) * seed * 0.5f;
			float z = cz - halfZ + seed + r * seed * 1.15f + jz;
			float yy = y + layer * seed * 0.8f;
			int color = colors[(pit * 5 + i * 3) % colors.length];
			s.addBox(part, BoardRenderState.BOX_SOLID, color, x - seed / 2, yy, z - seed / 2, x + seed / 2, yy + seed, z + seed / 2);
		}
	}

	/** Shows how many seeds are in the pit under the crosshair, above the hotbar. */
	private static void showMancalaHover(BoardGeometry geo, MancalaGame game, int hover) {
		String text = "";
		Component message = null;
		if (hover >= 0) {
			int pit = MancalaSession.pitOfCell(hover);
			if (pit == MancalaGame.NEAR_STORE || pit == MancalaGame.FAR_STORE) {
				message = Component.translatable("parlorgames.msg.mancala_hover_store",
						Component.translatable(pit == MancalaGame.NEAR_STORE ? "parlorgames.side.near" : "parlorgames.side.far"), game.seeds(pit));
			} else {
				message = Component.translatable("parlorgames.msg.mancala_hover_pit", game.seeds(pit));
			}
			text = pit + ":" + game.seeds(pit);
		}
		String previous = MANCALA_HOVER.get(geo.origin);
		if (text.equals(previous == null ? "" : previous)) return;
		MANCALA_HOVER.put(geo.origin, text);
		if (message != null) Minecraft.getInstance().gui.hud.setOverlayMessage(message, false);
	}

	static final int C4_HOLE = 0xFF1A120A;
	/** Falling animation per Four in a Row frame: the last move seen and when it appeared. */
	private static final java.util.Map<BlockPos, long[]> C4_DROPS = new java.util.HashMap<>();

	private static void extractConnectFour(BoardRenderState s, BoardGeometry geo, ConnectFourSession session, int hover, int[] discColors) {
		ConnectFourGame game = session.game();
		float px = (float) BoardGeometry.PX;
		// The frame in the chosen wood: one 2-pixel-thick panel per block, plus feet on the bottom blocks.
		for (int part = 0; part < 4; part++) {
			int bx = part % 2, by = part / 2;
			float x0 = -1f + bx;
			s.addBox(part, BoardRenderState.BOX_WOOD, 0xFFFFFFFF, x0, by, -1.01f * px, x0 + 1f, by + 1f, 1.01f * px);
			if (by == 0) s.addBox(part, BoardRenderState.BOX_WOOD, 0xFFFFFFFF, x0 + 2 * px, 0f, -4 * px, x0 + 14 * px, 1.2f * px, 4 * px);
		}
		float half = 1.85f * px;
		// Animate the most recent disc falling into place.
		long now = System.currentTimeMillis();
		long[] drop = C4_DROPS.get(geo.origin);
		if (drop == null || drop[0] != game.lastMove()) {
			drop = new long[] {game.lastMove(), drop == null ? 0 : now};
			C4_DROPS.put(geo.origin, drop);
		}
		for (int cell = 0; cell < 42; cell++) {
			float cx = (float) geo.cellLocalX(cell);
			float cy = (float) geo.cellLocalY(cell);
			int v = game.at(cell);
			if (v == ConnectFourGame.EMPTY) {
				s.addDiscXY(partAt(cx, cy), BoardRenderState.BOX_SOLID, C4_HOLE, cx, cy, half * 0.95f, -1.06f * px, 1.06f * px);
				continue;
			}
			float y = cy;
			if (cell == game.lastMove() && drop[1] > 0) {
				float t = Math.min(1f, (now - drop[1]) / 350f);
				float startY = (float) BoardGeometry.FRAME_TOP + 2 * px;
				y = startY + (cy - startY) * t * t;
				// The hole stays visible behind the falling disc until it lands.
				if (t < 1f) s.addDiscXY(partAt(cx, cy), BoardRenderState.BOX_SOLID, C4_HOLE, cx, cy, half * 0.95f, -1.06f * px, 1.06f * px);
			}
			int color = discColors[v == ConnectFourGame.RED ? 0 : 1];
			s.addDiscXY(partAt(cx, y), BoardRenderState.BOX_SOLID, color, cx, y, half, -1.3f * px, 1.3f * px);
		}
		for (int cell : game.winLine()) {
			float cx = (float) geo.cellLocalX(cell), cy = (float) geo.cellLocalY(cell);
			int mark = com.zacmods.parlorgames.connectfour.DiscColors.markColor(discColors[game.at(cell) == ConnectFourGame.RED ? 0 : 1], 0xB0);
			s.addDiscXY(partAt(cx, cy), BoardRenderState.BOX_GHOST, mark, cx, cy, half * 0.45f, -1.36f * px, 1.36f * px);
		}
		if (hover >= 0 && game.isLegal(hover)) {
			float cx = (float) geo.cellLocalX(hover);
			float cy = (float) BoardGeometry.FRAME_TOP + 3 * px;
			int color = (discColors[game.isRedToMove() ? 0 : 1] & 0x00FFFFFF) | 0x90000000;
			s.addDiscXY(partAt(cx, Math.min(cy, 1.95f)), BoardRenderState.BOX_GHOST, color, cx, cy, half, -1.3f * px, 1.3f * px);
		}
	}

	/** Which of the frame's four blocks a point (board-local x, height y) is in. */
	private static int partAt(float x, float y) {
		int bx = x < 0 ? 0 : 1;
		int by = y < 1f ? 0 : 1;
		return bx + 2 * by;
	}

	private static void extractChess(BoardRenderState s, ChessSession session, int hover) {
		ChessGame game = session.game();
		int selected = session.selected();
		int promoTo = session.promoTo();
		int[] promoSquares = promoTo >= 0 ? ChessSession.promotionSquares(promoTo) : new int[0];

		for (int sq = 0; sq < 64; sq++) {
			int piece = game.pieceAt(sq);
			if (piece != 0) s.piece(sq, ChessGame.type(piece), ChessGame.isWhite(piece), sq == selected ? 1.2f : 0f);
		}
		s.highlight(game.lastFrom(), BoardRenderState.FILL, LAST_MOVE, 0f);
		s.highlight(game.lastTo(), BoardRenderState.FILL, LAST_MOVE, 0f);
		if (game.isInCheck(game.isWhiteToMove())) {
			s.highlight(game.kingSquare(game.isWhiteToMove()), BoardRenderState.FILL, CHECK, 0.02f);
		}
		s.highlight(selected, BoardRenderState.FILL, SELECTED, 0.02f);

		if (selected >= 0 && promoTo < 0) {
			boolean pawn = ChessGame.type(game.pieceAt(selected)) == ChessGame.PAWN;
			for (ChessGame.Move m : game.legalMovesFrom(selected)) {
				int to = m.to();
				boolean capture = game.pieceAt(to) != 0 || (pawn && ChessGame.file(to) != ChessGame.file(selected));
				s.highlight(to, capture ? BoardRenderState.CORNERS : BoardRenderState.DOT, capture ? LEGAL_CAPTURE : LEGAL_DOT, 0.04f);
			}
		}

		if (promoTo >= 0) {
			boolean white = ChessGame.rank(promoTo) == 7;
			for (int i = 0; i < 4; i++) {
				s.piece(promoSquares[i], ChessSession.PROMOTION_CHOICES[i], white, 0.4f);
				s.highlight(promoSquares[i], BoardRenderState.FILL, white ? PROMO_BACKDROP_DARK : PROMO_BACKDROP, 0.06f);
			}
		}
		s.highlight(hover, BoardRenderState.FILL, HOVER, 0.08f);
	}

	private static void extractCheckers(BoardRenderState s, CheckersSession session, int hover) {
		CheckersGame game = session.game();
		int selected = session.selected();
		for (int sq = 0; sq < 64; sq++) {
			int p = game.pieceAt(sq);
			if (p == 0) continue;
			int model = Math.abs(p) == CheckersGame.KING ? PieceModels.CHECKER_KING : PieceModels.CHECKER_MAN;
			s.piece(sq, model, p > 0, sq == selected ? 0.8f : 0f);
		}
		s.highlight(game.lastFrom(), BoardRenderState.FILL, LAST_MOVE, 0f);
		s.highlight(game.lastTo(), BoardRenderState.FILL, LAST_MOVE, 0f);
		s.highlight(selected, BoardRenderState.FILL, SELECTED, 0.02f);
		if (selected >= 0) {
			for (int to : game.targetsFrom(selected)) s.highlight(to, BoardRenderState.DOT, LEGAL_DOT, 0.04f);
		} else if (!game.status().isOver() && game.captureAvailable()) {
			// Show which pieces are obliged to capture.
			for (int sq = 0; sq < 64; sq++) {
				if (!game.targetsFrom(sq).isEmpty()) s.highlight(sq, BoardRenderState.CORNERS, MUST_CAPTURE, 0.04f);
			}
		}
		s.highlight(hover, BoardRenderState.FILL, HOVER, 0.08f);
	}

	private static void extractGo(BoardRenderState s, GoSession session, int hover) {
		GoGame game = session.game();
		int n = game.size() * game.size();
		float stoneTop = (float) GoSession.STONE_HEIGHT_PX + 0.02f;
		for (int p = 0; p < n; p++) {
			int stone = game.stoneAt(p);
			if (stone != GoGame.EMPTY) s.piece(p, PieceModels.GO_STONE, stone == GoGame.WHITE, 0f);
		}
		if (game.lastMove() >= 0 && game.stoneAt(game.lastMove()) != GoGame.EMPTY && game.phase() == GoGame.Phase.PLAYING) {
			s.highlight(game.lastMove(), BoardRenderState.SMALL, GO_LAST_MOVE, stoneTop);
		}

		boolean showScore = game.phase() == GoGame.Phase.SCORING
				|| (game.phase() == GoGame.Phase.FINISHED && !game.byResignation());
		if (showScore) {
			int[] owner = game.ownership();
			for (int p = 0; p < n; p++) {
				boolean deadStone = game.stoneAt(p) != GoGame.EMPTY && game.isDead(p);
				boolean empty = game.stoneAt(p) == GoGame.EMPTY;
				if ((empty || deadStone) && owner[p] != GoGame.EMPTY) {
					s.highlight(p, BoardRenderState.SMALL, owner[p] == GoGame.BLACK ? GO_TERRITORY_BLACK : GO_TERRITORY_WHITE,
							deadStone ? stoneTop : 0.02f);
				}
			}
		}

		if (hover >= 0) {
			if (game.phase() == GoGame.Phase.PLAYING && game.check(hover) == GoGame.PlayResult.OK) {
				s.ghostCell = hover;
				s.ghostModel = PieceModels.GO_STONE;
				s.ghostLight = !game.isBlackToMove();
			} else if (game.phase() == GoGame.Phase.SCORING && game.stoneAt(hover) != GoGame.EMPTY) {
				s.highlight(hover, BoardRenderState.SMALL, GO_SCORING_HOVER, stoneTop + 0.02f);
			}
		}
	}

	// ================================================================ drawing

	@Override
	public void submit(BoardRenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
		submitState(s, poseStack, collector);
	}

	/** Draws a filled-in render state. Shared with the mini set renderer. */
	static void submitState(BoardRenderState s, PoseStack poseStack, SubmitNodeCollector collector) {
		if (!s.valid) return;
		var atlas = Minecraft.getInstance().getAtlasManager();
		TextureAtlasSprite sprite = atlas.get(PIECE_SPRITE);
		int light = s.lightCoords;
		if (s.woodSurface) {
			TextureAtlasSprite lightSprite = atlas.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, s.lightWood));
			TextureAtlasSprite darkSprite = atlas.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, s.darkWood));
			collector.submitCustomGeometry(poseStack, RenderTypes.solidMovingBlock(), (pose, vc) -> drawSurface(s, pose, vc, lightSprite, darkSprite, light));
		}
		TextureAtlasSprite woodSprite = s.lightWood != null ? atlas.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, s.lightWood)) : sprite;
		TextureAtlasSprite lightStone = s.lightStone != null ? atlas.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, s.lightStone)) : sprite;
		TextureAtlasSprite darkStone = s.darkStone != null ? atlas.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, s.darkStone)) : sprite;
		TextureAtlasSprite lightLedge = s.lightLedge != null ? atlas.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, s.lightLedge)) : null;
		TextureAtlasSprite darkLedge = s.darkLedge != null ? atlas.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, s.darkLedge)) : null;
		Ledges ledges = new Ledges(lightLedge, darkLedge, s.lightLedgeTint, s.darkLedgeTint);
		collector.submitCustomGeometry(poseStack, RenderTypes.solidMovingBlock(), (pose, vc) -> {
			drawPieces(s, pose, vc, lightStone, darkStone, ledges, light);
			drawBoxes(s, pose, vc, sprite, woodSprite, light, false);
		});
		collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, vc) -> {
			drawTranslucent(s, pose, vc, sprite, lightStone, darkStone, ledges, light);
			drawBoxes(s, pose, vc, sprite, woodSprite, light, true);
		});
	}

	/** Free-form boxes belonging to this part (solid or see-through pass). */
	private static void drawBoxes(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite plain,
			TextureAtlasSprite wood, int light, boolean ghostPass) {
		for (int i = 0; i < s.boxCount; i++) {
			if (s.boxPart[i] != s.part) continue;
			int kind = s.boxKind[i];
			if ((kind == BoardRenderState.BOX_GHOST) != ghostPass) continue;
			int j = i * 6;
			boolean isWood = kind == BoardRenderState.BOX_WOOD;
			drawLocalBox(s, pose, vc, isWood ? wood : plain, light, s.boxColor[i], isWood,
					s.box[j], s.box[j + 1] - s.partY, s.box[j + 2], s.box[j + 3], s.box[j + 4] - s.partY, s.box[j + 5]);
		}
	}

	private static boolean mine(BoardRenderState s, int cell) {
		return cell >= 0 && s.cellPart[cell] == s.part;
	}

	/** Pieces show their material's own texture, untinted. */
	private static final int PIECE_TINT = 0xFFFFFFFF;

	/** Ledge sprites (null = none) and tints for each side's chess pieces. */
	private record Ledges(TextureAtlasSprite light, TextureAtlasSprite dark, int lightTint, int darkTint) {
		TextureAtlasSprite sprite(boolean isLight, int model) {
			return model >= 1 && model <= ChessGame.KING ? (isLight ? light : dark) : null;
		}

		int tint(boolean isLight) {
			return isLight ? lightTint : darkTint;
		}
	}

	private static void drawPieces(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite lightStone,
			TextureAtlasSprite darkStone, Ledges ledges, int light) {
		int n = s.cells * s.cells;
		for (int c = 0; c < n; c++) {
			if (s.model[c] == 0 || !mine(s, c)) continue;
			boolean isLight = s.light[c];
			drawPiece(s, pose, vc, isLight ? lightStone : darkStone, ledges.sprite(isLight, s.model[c]), ledges.tint(isLight),
					light, s.model[c], isLight, c, s.lift[c], PIECE_TINT);
		}
	}

	private static void drawTranslucent(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite,
			TextureAtlasSprite lightStone, TextureAtlasSprite darkStone, Ledges ledges, int light) {
		if (s.woodSurface && !s.singleWood && s.lightWhiteAlpha > 0.01f) {
			// Lighten the light squares when the two woods are too alike.
			int white = (Math.round(s.lightWhiteAlpha * 255) << 24) | 0xFFFFFF;
			float half = s.cellSize / 2f;
			float y = (s.surfacePx + 0.008f) * PX;
			for (int c = 0; c < s.cells * s.cells; c++) {
				if (!mine(s, c) || isDarkSquare(s, c)) continue;
				float lx = cellLocalX(s, c), lz = cellLocalZ(s, c);
				flatRect(s, pose, vc, sprite, lx - half, lz - half, lx + half, lz + half, y, white, light);
			}
		}
		if (s.gridLines > 0) drawGrid(s, pose, vc, sprite);
		for (int i = 0; i < s.highlightCount; i++) {
			int cell = s.hlCell[i];
			if (!mine(s, cell)) continue;
			drawHighlight(s, pose, vc, sprite, cell, s.hlStyle[i], s.hlColor[i], s.hlHeight[i]);
		}
		if (mine(s, s.ghostCell)) {
			int color = (PIECE_TINT & 0x00FFFFFF) | (GHOST_ALPHA << 24);
			drawPiece(s, pose, vc, s.ghostLight ? lightStone : darkStone, ledges.sprite(s.ghostLight, s.ghostModel),
					ledges.tint(s.ghostLight), light, s.ghostModel, s.ghostLight, s.ghostCell, 0f, color);
		}
	}

	private static float cellLocalX(BoardRenderState s, int cell) {
		return -s.blocks / 2f + (cell % s.cells + 0.5f) * s.cellSize;
	}

	private static float cellLocalZ(BoardRenderState s, int cell) {
		return s.blocks / 2f - (cell / s.cells + 0.5f) * s.cellSize;
	}

	private static boolean isChessPiece(int model) {
		return model >= ChessGame.PAWN && model <= ChessGame.KING;
	}

	private static void drawPiece(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite,
			TextureAtlasSprite ledge, int ledgeTint, int light, int model, boolean isLight, int cell, float liftPx, int color) {
		if (isChessPiece(model) && s.pieceStyle == PieceStyle.TURNED) {
			drawTurnedPiece(s, pose, vc, sprite, ledge, ledgeTint, light, model, isLight, cell, liftPx, color);
			return;
		}
		float lx = cellLocalX(s, cell);
		float lz = cellLocalZ(s, cell);
		float top = s.surfacePx * PX;
		float k = s.pieceScale * PX;
		List<float[]> boxes = isChessPiece(model) && s.pieceStyle == PieceStyle.DETAILED ? DetailedPieces.boxes(model) : PieceModels.boxes(model);
		// Detailed boxes list which of their faces can be seen, in the piece's own axes; find which world
		// face each of those becomes on this board and side.
		int[] faceBit = worldFaces(s, isLight);
		int n = boxes.size();
		float[] wb = new float[n * 6];
		float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
		float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
		for (int i = 0; i < n; i++) {
			float[] b = boxes.get(i);
			float z0 = b[2], z1 = b[5];
			if (!isLight) {
				// Mirror so the dark side's knights face the other way.
				z0 = -b[5];
				z1 = -b[2];
			}
			float lx0 = lx + b[0] * k, lz0 = lz + z0 * k, lx1 = lx + b[3] * k, lz1 = lz + z1 * k;
			float ax = worldX(s, lx0, lz0), az = worldZ(s, lx0, lz0), bx = worldX(s, lx1, lz1), bz = worldZ(s, lx1, lz1);
			int j = i * 6;
			wb[j] = Math.min(ax, bx);
			wb[j + 1] = top + (b[1] + liftPx) * k;
			wb[j + 2] = Math.min(az, bz);
			wb[j + 3] = Math.max(ax, bx);
			wb[j + 4] = top + (b[4] + liftPx) * k;
			wb[j + 5] = Math.max(az, bz);
			minX = Math.min(minX, wb[j]);
			minY = Math.min(minY, wb[j + 1]);
			minZ = Math.min(minZ, wb[j + 2]);
			maxX = Math.max(maxX, wb[j + 3]);
			maxY = Math.max(maxY, wb[j + 4]);
			maxZ = Math.max(maxZ, wb[j + 5]);
		}
		// One texture mapping for the whole piece, so touching and overlapping boxes line up. The texture is
		// spread over the piece (at most 4 texels per board pixel), so even small pieces show the material.
		// Gilded Blackstone spans less of its texture, so each piece gets just a few gold flecks. Any spare
		// texture is used for a per-square offset, for variety.
		float extent = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ));
		float span = isLight ? s.lightSpan : s.darkSpan;
		float texels = Math.min(64f, span / Math.max(extent, 1e-4f));
		int hash = cell * 0x9E3779B1;
		float spareX = 16f - (maxX - minX) * texels, spareY = 16f - (maxY - minY) * texels, spareZ = 16f - (maxZ - minZ) * texels;
		float ox = minX - offset(hash, spareX) / texels;
		float oy = maxY + offset(hash >>> 8, spareY) / texels;
		float oz = minZ - offset(hash >>> 16, spareZ) / texels;
		for (int i = 0; i < n; i++) {
			int j = i * 6;
			float[] b = boxes.get(i);
			int faces = ALL_FACES;
			if (b.length > 6) {
				int local = (int) b[6];
				faces = 0;
				for (int f = 0; f < 6; f++) if ((local & (1 << f)) != 0) faces |= faceBit[f];
			}
			drawMaterialBox(pose, vc, sprite, ledge, ledgeTint, light, color, wb[j], wb[j + 1], wb[j + 2], wb[j + 3], wb[j + 4], wb[j + 5],
					ox, oy, oz, texels, faces);
		}
	}

	/** Face bits for drawMaterialBox: up, down, north (-z), south (+z), west (-x), east (+x). */
	private static final int F_UP = 1, F_DOWN = 2, F_NORTH = 4, F_SOUTH = 8, F_WEST = 16, F_EAST = 32, ALL_FACES = 63;

	/**
	 * For each face of a piece in its own axes (up, down, -z, +z, -x, +x, as in DetailedPieces), the world
	 * face it becomes: the board may be turned, and dark pieces are mirrored in z.
	 */
	private static int[] worldFaces(BoardRenderState s, boolean isLight) {
		int[] out = {F_UP, F_DOWN, 0, 0, 0, 0};
		int[][] dirs = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
		for (int i = 0; i < 4; i++) {
			int x = dirs[i][0], z = isLight ? dirs[i][1] : -dirs[i][1];
			int wx = x * s.rightX - z * s.forwardX, wz = x * s.rightZ - z * s.forwardZ;
			out[i + 2] = wx < 0 ? F_WEST : wx > 0 ? F_EAST : wz < 0 ? F_NORTH : F_SOUTH;
		}
		return out;
	}

	/**
	 * A Turned piece: its mesh moved onto the square. Texture and ledges follow the box pieces' rules; the
	 * shade comes from each vertex's normal, blending the same up/down/side factors the box faces use.
	 */
	private static void drawTurnedPiece(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite,
			TextureAtlasSprite ledge, int ledgeTint, int light, int model, boolean isLight, int cell, float liftPx, int color) {
		TurnedPieces.Mesh m = TurnedPieces.mesh(model, isLight);
		float lx = cellLocalX(s, cell), lz = cellLocalZ(s, cell);
		float top = s.surfacePx * PX, k = s.pieceScale * PX;
		int rx = s.rightX, rz = s.rightZ, fx = s.forwardX, fz = s.forwardZ;
		// If the board's axes are mirrored, reverse each quad so it still faces outward.
		boolean flip = rx * -fz - (-fx) * rz < 0;
		// Same density as the box pieces: the texture spread over the piece, at most 64 texels a block.
		float span = isLight ? s.lightSpan : s.darkSpan;
		float tpp = Math.min(64f * k, span / Math.max(m.extent, 1e-4f));
		int hash = cell * 0x9E3779B1;
		float spare = 16f - m.extent * tpp;
		float ou = offset(hash, spare), ov = offset(hash >>> 8, spare);
		int ledgeColor = multiply(color, ledgeTint);
		final int S = TurnedPieces.Mesh.STRIDE;
		float[] v = m.v;
		for (int q = 0; q < m.quads; q++) {
			boolean useLedge = ledge != null && m.up[q];
			TextureAtlasSprite sp = useLedge ? ledge : sprite;
			int base = useLedge ? ledgeColor : color;
			float u0 = sp.getU0(), v0 = sp.getV0(), du = (sp.getU1() - u0) / 16f, dv = (sp.getV1() - v0) / 16f;
			for (int n = 0; n < 4; n++) {
				int i = q * TurnedPieces.Mesh.QUAD + (flip ? (4 - n) % 4 : n) * S;
				float px = lx + v[i] * k, pz = lz + v[i + 2] * k;
				float nx = v[i + 3], ny = v[i + 4], nz = v[i + 5];
				float wnx = nx * rx - nz * fx, wnz = nx * rz - nz * fz;
				float f = wnx * wnx * SHADE_EW + wnz * wnz * SHADE_NS + ny * ny * (ny > 0 ? SHADE_UP : SHADE_DOWN);
				vertex(pose, vc, light, shade(base, f), wnx, ny, wnz,
						worldX(s, px, pz), top + (v[i + 1] + liftPx) * k, worldZ(s, px, pz),
						u0 + du * tex(v[i + 6] * tpp + ou), v0 + dv * tex(v[i + 7] * tpp + ov));
			}
		}
	}

	private static float offset(int hash, float spare) {
		if (spare <= 0.5f) return 0f;
		return (hash & 0xFF) / 255f * spare;
	}

	/**
	 * A piece box textured by position: u/v come from the box's place on the whole piece (texels per block
	 * {@code t}, measured from {@code ox}, the top {@code oy} and {@code oz}), so faces that meet match up.
	 */
	private static void drawMaterialBox(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite, TextureAtlasSprite ledge,
			int ledgeTint, int light, int color, float x0, float y0, float z0, float x1, float y1, float z1, float ox, float oy, float oz,
			float t, int faces) {
		float u0 = sprite.getU0(), v0 = sprite.getV0();
		float du = (sprite.getU1() - u0) / 16f, dv = (sprite.getV1() - v0) / 16f;
		float ux0 = u0 + du * tex((x0 - ox) * t), ux1 = u0 + du * tex((x1 - ox) * t);
		float uz0 = u0 + du * tex((z0 - oz) * t), uz1 = u0 + du * tex((z1 - oz) * t);
		float vz0 = v0 + dv * tex((z0 - oz) * t), vz1 = v0 + dv * tex((z1 - oz) * t);
		float vy1 = v0 + dv * tex((oy - y1) * t), vy0 = v0 + dv * tex((oy - y0) * t);
		int up = shade(color, SHADE_UP), down = shade(color, SHADE_DOWN), ns = shade(color, SHADE_NS), ew = shade(color, SHADE_EW);
		if ((faces & F_UP) == 0) {
			// Hidden under another box.
		} else if (ledge != null) {
			// The upward-facing ledges (crown, collars, top of the base) in the ledge texture: gold or a purple sheen.
			float lu0 = ledge.getU0(), lv0 = ledge.getV0();
			float ldu = (ledge.getU1() - lu0) / 16f, ldv = (ledge.getV1() - lv0) / 16f;
			float lx0 = lu0 + ldu * tex((x0 - ox) * t), lx1 = lu0 + ldu * tex((x1 - ox) * t);
			float lz0 = lv0 + ldv * tex((z0 - oz) * t), lz1 = lv0 + ldv * tex((z1 - oz) * t);
			int ledgeUp = shade(multiply(color, ledgeTint), SHADE_UP);
			quad(pose, vc, light, ledgeUp, 0, 1, 0,
					x0, y1, z1, lx0, lz1,
					x1, y1, z1, lx1, lz1,
					x1, y1, z0, lx1, lz0,
					x0, y1, z0, lx0, lz0);
		} else {
			quad(pose, vc, light, up, 0, 1, 0,
					x0, y1, z1, ux0, vz1,
					x1, y1, z1, ux1, vz1,
					x1, y1, z0, ux1, vz0,
					x0, y1, z0, ux0, vz0);
		}
		if ((faces & F_DOWN) != 0) quad(pose, vc, light, down, 0, -1, 0,
				x0, y0, z0, ux0, vz0,
				x1, y0, z0, ux1, vz0,
				x1, y0, z1, ux1, vz1,
				x0, y0, z1, ux0, vz1);
		if ((faces & F_NORTH) != 0) quad(pose, vc, light, ns, 0, 0, -1,
				x1, y0, z0, ux1, vy0,
				x0, y0, z0, ux0, vy0,
				x0, y1, z0, ux0, vy1,
				x1, y1, z0, ux1, vy1);
		if ((faces & F_SOUTH) != 0) quad(pose, vc, light, ns, 0, 0, 1,
				x0, y0, z1, ux0, vy0,
				x1, y0, z1, ux1, vy0,
				x1, y1, z1, ux1, vy1,
				x0, y1, z1, ux0, vy1);
		if ((faces & F_WEST) != 0) quad(pose, vc, light, ew, -1, 0, 0,
				x0, y0, z0, uz0, vy0,
				x0, y0, z1, uz1, vy0,
				x0, y1, z1, uz1, vy1,
				x0, y1, z0, uz0, vy1);
		if ((faces & F_EAST) != 0) quad(pose, vc, light, ew, 1, 0, 0,
				x1, y0, z1, uz1, vy0,
				x1, y0, z0, uz0, vy0,
				x1, y1, z0, uz0, vy1,
				x1, y1, z1, uz1, vy1);
	}

	/** Multiplies two ARGB colours channel by channel. */
	private static int multiply(int a, int b) {
		int al = ((a >>> 24) * (b >>> 24)) / 255;
		int r = (((a >> 16) & 0xFF) * ((b >> 16) & 0xFF)) / 255;
		int g = (((a >> 8) & 0xFF) * ((b >> 8) & 0xFF)) / 255;
		int bl = ((a & 0xFF) * (b & 0xFF)) / 255;
		return (al << 24) | (r << 16) | (g << 8) | bl;
	}

	/** Keeps a texel coordinate on the sprite. */
	private static float tex(float texel) {
		return Math.max(0f, Math.min(16f, texel));
	}

	private static float worldX(BoardRenderState s, float lx, float lz) {
		return (float) (s.centerX + lx * s.rightX - lz * s.forwardX);
	}

	private static float worldZ(BoardRenderState s, float lx, float lz) {
		return (float) (s.centerZ + lx * s.rightZ - lz * s.forwardZ);
	}

	/** Draws a box given in board-local space. Board rotations are multiples of 90 degrees, so it stays axis-aligned. */
	private static void drawLocalBox(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite,
			int light, int color, boolean grain, float lx0, float y0, float lz0, float lx1, float y1, float lz1) {
		float ax = worldX(s, lx0, lz0), az = worldZ(s, lx0, lz0);
		float bx = worldX(s, lx1, lz1), bz = worldZ(s, lx1, lz1);
		drawBox(pose, vc, sprite, light, color, grain,
				Math.min(ax, bx), y0, Math.min(az, bz),
				Math.max(ax, bx), y1, Math.max(az, bz));
	}

	private static int shade(int argb, float f) {
		int a = argb >>> 24;
		int r = Math.round(((argb >> 16) & 0xFF) * f);
		int g = Math.round(((argb >> 8) & 0xFF) * f);
		int b = Math.round((argb & 0xFF) * f);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/** Axis-aligned textured box; each face is wound counter-clockwise when seen from outside. */
	private static void drawBox(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite, int light, int color, boolean grain,
			float x0, float y0, float z0, float x1, float y1, float z1) {
		float u0 = sprite.getU0(), v0 = sprite.getV0();
		float du = sprite.getU1() - u0, dv = sprite.getV1() - v0;
		float sx, sy, sz;
		if (grain) {
			// 4 texels per board pixel: a 16x16 texture spans 4 pixels of a piece.
			sx = Math.min(1f, (x1 - x0) * 4f);
			sy = Math.min(1f, (y1 - y0) * 4f);
			sz = Math.min(1f, (z1 - z0) * 4f);
		} else {
			// Smooth pieces: sample a single texel so overlapping boxes match exactly.
			u0 += du * 0.5f;
			v0 += dv * 0.5f;
			sx = sy = sz = 0f;
		}

		int up = shade(color, SHADE_UP), down = shade(color, SHADE_DOWN), ns = shade(color, SHADE_NS), ew = shade(color, SHADE_EW);

		quad(pose, vc, light, up, 0, 1, 0,
				x0, y1, z1, u0, v0 + dv * sz,
				x1, y1, z1, u0 + du * sx, v0 + dv * sz,
				x1, y1, z0, u0 + du * sx, v0,
				x0, y1, z0, u0, v0);
		quad(pose, vc, light, down, 0, -1, 0,
				x0, y0, z0, u0, v0,
				x1, y0, z0, u0 + du * sx, v0,
				x1, y0, z1, u0 + du * sx, v0 + dv * sz,
				x0, y0, z1, u0, v0 + dv * sz);
		quad(pose, vc, light, ns, 0, 0, -1,
				x1, y0, z0, u0, v0 + dv * sy,
				x0, y0, z0, u0 + du * sx, v0 + dv * sy,
				x0, y1, z0, u0 + du * sx, v0,
				x1, y1, z0, u0, v0);
		quad(pose, vc, light, ns, 0, 0, 1,
				x0, y0, z1, u0, v0 + dv * sy,
				x1, y0, z1, u0 + du * sx, v0 + dv * sy,
				x1, y1, z1, u0 + du * sx, v0,
				x0, y1, z1, u0, v0);
		quad(pose, vc, light, ew, -1, 0, 0,
				x0, y0, z0, u0, v0 + dv * sy,
				x0, y0, z1, u0 + du * sz, v0 + dv * sy,
				x0, y1, z1, u0 + du * sz, v0,
				x0, y1, z0, u0, v0);
		quad(pose, vc, light, ew, 1, 0, 0,
				x1, y0, z1, u0, v0 + dv * sy,
				x1, y0, z0, u0 + du * sz, v0 + dv * sy,
				x1, y1, z0, u0 + du * sz, v0,
				x1, y1, z1, u0, v0);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer vc, int light, int color, float nx, float ny, float nz,
			float xa, float ya, float za, float ua, float va,
			float xb, float yb, float zb, float ub, float vb,
			float xc, float yc, float zc, float uc, float vcc,
			float xd, float yd, float zd, float ud, float vd) {
		vertex(pose, vc, light, color, nx, ny, nz, xa, ya, za, ua, va);
		vertex(pose, vc, light, color, nx, ny, nz, xb, yb, zb, ub, vb);
		vertex(pose, vc, light, color, nx, ny, nz, xc, yc, zc, uc, vcc);
		vertex(pose, vc, light, color, nx, ny, nz, xd, yd, zd, ud, vd);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, int light, int color, float nx, float ny, float nz,
			float x, float y, float z, float u, float v) {
		// Overlay (UV1) is set too in case the render type's format includes it; unused elements are ignored.
		vc.addVertex(pose, x, y, z)
				.setColor(color)
				.setUv(u, v)
				.setUv1(0, 10)
				.setLight(light)
				.setNormal(nx, ny, nz);
	}

	// ---------------------------------------------------------------- highlights

	private static void drawHighlight(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite,
			int cell, int style, int color, float heightPx) {
		float lx = cellLocalX(s, cell);
		float lz = cellLocalZ(s, cell);
		float half = s.cellSize / 2f;
		float y = (s.surfacePx + 0.03f + heightPx * s.pieceScale) * PX;
		switch (style) {
			case BoardRenderState.DOT -> {
				float h = s.cellSize * 0.17f;
				flatRect(s, pose, vc, sprite, lx - h, lz - h, lx + h, lz + h, y, color);
			}
			case BoardRenderState.SMALL -> {
				float h = s.cellSize * 0.2f;
				flatRect(s, pose, vc, sprite, lx - h, lz - h, lx + h, lz + h, y, color);
			}
			case BoardRenderState.CORNERS -> {
				float k = s.cellSize * 0.25f;
				for (int sx = -1; sx <= 1; sx += 2) {
					for (int sz = -1; sz <= 1; sz += 2) {
						float cx = lx + sx * half, cz = lz + sz * half;
						flatRect(s, pose, vc, sprite, Math.min(cx, cx - sx * k), Math.min(cz, cz - sz * k),
								Math.max(cx, cx - sx * k), Math.max(cz, cz - sz * k), y, color);
					}
				}
			}
			default -> flatRect(s, pose, vc, sprite, lx - half, lz - half, lx + half, lz + half, y, color);
		}
	}

	/** Dark squares of a checkerboard (a1 is dark). */
	private static boolean isDarkSquare(BoardRenderState s, int cell) {
		return ((cell % s.cells) + (cell / s.cells)) % 2 == 0;
	}

	/**
	 * The playing surface in the board's woods. One-wood boards get one plank texture per block;
	 * two-wood boards get a checkerboard, each square cut from the matching part of its texture so
	 * the grain lines up.
	 */
	private static void drawSurface(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc,
			TextureAtlasSprite lightSprite, TextureAtlasSprite darkSprite, int light) {
		float y = (s.surfacePx + 0.004f) * PX;
		if (s.singleWood) {
			// This block's square of the board, in board-local space.
			int bx = s.part % s.blocks, bz = s.part / s.blocks;
			float lx0 = -s.blocks / 2f + bx, lx1 = lx0 + 1f;
			float lz1 = s.blocks / 2f - bz, lz0 = lz1 - 1f;
			surfaceQuad(s, pose, vc, lightSprite, light, 0xFFFFFFFF, lx0, lz0, lx1, lz1, y, 0f, 0f, 1f, 1f);
			return;
		}
		int dark = shade(0xFFFFFFFF, s.darkMultiplier);
		float half = s.cellSize / 2f;
		for (int c = 0; c < s.cells * s.cells; c++) {
			if (!mine(s, c)) continue;
			boolean isDark = isDarkSquare(s, c);
			float lx = cellLocalX(s, c), lz = cellLocalZ(s, c);
			// Position across the board in blocks, used to pick the matching part of the texture.
			float px = lx - half + s.blocks / 2f;
			float pz = s.blocks / 2f - (lz + half);
			float u0 = px - (float) Math.floor(px + 1e-4f), v0 = pz - (float) Math.floor(pz + 1e-4f);
			float u1 = Math.min(1f, u0 + s.cellSize), v1 = Math.min(1f, v0 + s.cellSize);
			surfaceQuad(s, pose, vc, isDark ? darkSprite : lightSprite, light, isDark ? dark : 0xFFFFFFFF,
					lx - half, lz - half, lx + half, lz + half, y, u0, v0, u1, v1);
		}
	}

	/** A flat textured quad facing up, given in board-local space, with texture fractions u0..u1, v0..v1. */
	private static void surfaceQuad(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite,
			int light, int color, float lx0, float lz0, float lx1, float lz1, float y, float u0, float v0, float u1, float v1) {
		float ax = worldX(s, lx0, lz0), az = worldZ(s, lx0, lz0);
		float bx = worldX(s, lx1, lz1), bz = worldZ(s, lx1, lz1);
		float x0 = Math.min(ax, bx), x1 = Math.max(ax, bx);
		float z0 = Math.min(az, bz), z1 = Math.max(az, bz);
		float su0 = sprite.getU0(), sv0 = sprite.getV0();
		float du = sprite.getU1() - su0, dv = sprite.getV1() - sv0;
		float ua = su0 + du * u0, ub = su0 + du * u1, va = sv0 + dv * v0, vb = sv0 + dv * v1;
		// Counter-clockwise seen from above. Texture orientation doesn't matter for wood grain.
		vertex(pose, vc, light, color, 0, 1, 0, x0, y, z1, ua, vb);
		vertex(pose, vc, light, color, 0, 1, 0, x1, y, z1, ub, vb);
		vertex(pose, vc, light, color, 0, 1, 0, x1, y, z0, ub, va);
		vertex(pose, vc, light, color, 0, 1, 0, x0, y, z0, ua, va);
	}

	/** Go grid lines and star points, drawn over the wood surface. */
	private static void drawGrid(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite) {
		int n = s.gridLines;
		float y = (s.surfacePx + 0.01f) * PX;
		float w = s.gridWidthPx / 2f * PX;
		int color = s.gridColor;
		float first = cellLocalX(s, 0), last = cellLocalX(s, n - 1);
		float near = cellLocalZ(s, 0), far = cellLocalZ(s, (n - 1) * n);
		for (int i = 0; i < n; i++) {
			float x = cellLocalX(s, i);
			float z = cellLocalZ(s, i * n);
			flatRect(s, pose, vc, sprite, x - w, far - w, x + w, near + w, y, color);
			flatRect(s, pose, vc, sprite, first - w, z - w, last + w, z + w, y, color);
		}
		float d = s.cellSize * 0.09f;
		for (int p : com.zacmods.parlorgames.go.GoGame.starPoints(n)) {
			float x = cellLocalX(s, p), z = cellLocalZ(s, p);
			flatRect(s, pose, vc, sprite, x - d, z - d, x + d, z + d, y + 0.005f * PX, color);
		}
	}

	private static void flatRect(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite,
			float lx0, float lz0, float lx1, float lz1, float y, int color) {
		flatRect(s, pose, vc, sprite, lx0, lz0, lx1, lz1, y, color, FULL_BRIGHT);
	}

	private static void flatRect(BoardRenderState s, PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite,
			float lx0, float lz0, float lx1, float lz1, float y, int color, int light) {
		float ax = worldX(s, lx0, lz0), az = worldZ(s, lx0, lz0);
		float bx = worldX(s, lx1, lz1), bz = worldZ(s, lx1, lz1);
		float x0 = Math.min(ax, bx), x1 = Math.max(ax, bx);
		float z0 = Math.min(az, bz), z1 = Math.max(az, bz);
		// Sample one texel in the middle of the sprite so the highlight is a flat colour.
		float u = (sprite.getU0() + sprite.getU1()) * 0.5f;
		float v = (sprite.getV0() + sprite.getV1()) * 0.5f;
		// Counter-clockwise seen from above.
		vertex(pose, vc, light, color, 0, 1, 0, x0, y, z1, u, v);
		vertex(pose, vc, light, color, 0, 1, 0, x1, y, z1, u, v);
		vertex(pose, vc, light, color, 0, 1, 0, x1, y, z0, u, v);
		vertex(pose, vc, light, color, 0, 1, 0, x0, y, z0, u, v);
	}
}
