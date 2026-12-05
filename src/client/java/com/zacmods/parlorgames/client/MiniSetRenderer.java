package com.zacmods.parlorgames.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import com.zacmods.parlorgames.block.MiniSetBlock;
import com.zacmods.parlorgames.block.MiniSetBlockEntity;
import com.zacmods.parlorgames.checkers.CheckersGame;
import com.zacmods.parlorgames.chess.ChessGame;
import com.zacmods.parlorgames.SoloGameType;
import com.zacmods.parlorgames.connectfour.ConnectFourGame;
import com.zacmods.parlorgames.connectfour.DiscColors;
import com.zacmods.parlorgames.go.GoGame;
import com.zacmods.parlorgames.gomoku.GomokuGame;
import com.zacmods.parlorgames.mancala.MancalaGame;
import com.zacmods.parlorgames.mancala.SeedStyle;
import com.zacmods.parlorgames.reversi.ReversiGame;
import com.zacmods.parlorgames.session.MancalaSession;

/**
 * Draws the position of the game stored in a mini set, using the same pieces as the big boards at
 * a smaller scale. A set that hasn't been played on shows the starting position.
 */
public class MiniSetRenderer implements BlockEntityRenderer<MiniSetBlockEntity, BoardRenderState> {
	/** The mini boards' playing surface is 1 pixel above the bottom of the block. */
	private static final float SURFACE_PX = 1f;
	/** Typical Go cell width on the big boards, in pixels; stones are scaled from this. */
	private static final float BIG_GO_CELL_PX = 3.4f;

	public MiniSetRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public BoardRenderState createRenderState() {
		return new BoardRenderState();
	}

	@Override
	public void extractRenderState(MiniSetBlockEntity be, BoardRenderState s, float tickProgress, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
		BlockEntityRenderer.super.extractRenderState(be, s, tickProgress, cameraPos, crumblingOverlay);
		s.valid = false;
		BlockState state = be.getBlockState();
		if (!(state.getBlock() instanceof MiniSetBlock)) return;
		Direction facing = state.getValue(MiniSetBlock.FACING);
		Direction right = facing.getClockWise();

		switch (be.gameType()) {
			case MANCALA -> {
				extractMancala(be, s, facing, right);
				return;
			}
			case CONNECT_FOUR -> {
				extractConnectFour(be, s, facing, right);
				return;
			}
			default -> {
			}
		}
		int cells = switch (be.gameType()) {
			case GO -> be.go().size();
			case GOMOKU -> be.gomoku().size();
			default -> 8;
		};
		s.part = 0;
		s.blocks = 1;
		s.cellSize = 1f / cells;
		s.centerX = 0.5;
		s.centerZ = 0.5;
		s.rightX = right.getStepX();
		s.rightZ = right.getStepZ();
		s.forwardX = facing.getStepX();
		s.forwardZ = facing.getStepZ();
		s.clear(cells);
		java.util.Arrays.fill(s.cellPart, 0, cells * cells, 0);
		s.surfacePx = SURFACE_PX;
		boolean grid = be.gameType() == SoloGameType.GO || be.gameType() == SoloGameType.GOMOKU;
		BoardRenderer.applyWoods(s, be.woods(), cells, grid, 0.14f);

		switch (be.gameType()) {
			case CHESS -> {
				s.pieceScale = 0.5f;
				ChessGame g = be.chess();
				for (int sq = 0; sq < 64; sq++) {
					int p = g.pieceAt(sq);
					if (p != 0) s.piece(sq, ChessGame.type(p), p > 0, 0f);
				}
			}
			case CHECKERS -> {
				s.pieceScale = 0.5f;
				CheckersGame g = be.checkers();
				for (int sq = 0; sq < 64; sq++) {
					int p = g.pieceAt(sq);
					if (p == 0) continue;
					s.piece(sq, Math.abs(p) == CheckersGame.KING ? PieceModels.CHECKER_KING : PieceModels.CHECKER_MAN, p > 0, 0f);
				}
			}
			case GO -> {
				GoGame g = be.go();
				s.pieceScale = (16f / cells) / BIG_GO_CELL_PX;
				for (int p = 0; p < cells * cells; p++) {
					int st = g.stoneAt(p);
					if (st != GoGame.EMPTY) s.piece(p, PieceModels.GO_STONE, st == GoGame.WHITE, 0f);
				}
			}
			case REVERSI -> {
				s.pieceScale = 0.5f;
				ReversiGame g = be.reversi();
				for (int c = 0; c < 64; c++) {
					int v = g.at(c);
					if (v != ReversiGame.EMPTY) s.piece(c, PieceModels.REVERSI_DISC, v == ReversiGame.WHITE, 0f);
				}
			}
			case GOMOKU -> {
				GomokuGame g = be.gomoku();
				s.pieceScale = (16f / cells) / BIG_GO_CELL_PX;
				for (int p = 0; p < cells * cells; p++) {
					int v = g.at(p);
					if (v != GomokuGame.EMPTY) s.piece(p, PieceModels.GO_STONE, v == GomokuGame.WHITE, 0f);
				}
			}
			default -> {
			}
		}
		s.valid = true;
	}

	/** Shared set-up for the box-built minis (Mancala, Four in a Row): one block, no cells. */
	private static void startBoxes(MiniSetBlockEntity be, BoardRenderState s, Direction facing, Direction right) {
		s.part = 0;
		s.blocks = 1;
		s.blocksX = 1;
		s.blocksZ = 1;
		s.partY = 0f;
		s.cellSize = 1f;
		s.centerX = 0.5;
		s.centerZ = 0.5;
		s.rightX = right.getStepX();
		s.rightZ = right.getStepZ();
		s.forwardX = facing.getStepX();
		s.forwardZ = facing.getStepZ();
		s.clear(0);
		s.surfacePx = SURFACE_PX;
		s.pieceScale = 1f;
		BoardRenderer.applyWoods(s, be.woods(), 0, false, 0f);
		s.woodSurface = false;
		s.gridLines = 0;
	}

	/** A narrow board, 8 pixels deep: six pits a side and a store at each end. Near row faces the placer. */
	private static void extractMancala(MiniSetBlockEntity be, BoardRenderState s, Direction facing, Direction right) {
		startBoxes(be, s, facing, right);
		MancalaGame game = be.mancala();
		int[] colors = SeedStyle.colors(be.woods().seeds());
		float px = 1f / 16f;
		s.addBox(0, BoardRenderState.BOX_WOOD, 0xFFFFFFFF, -0.5f, 0f, -4 * px, 0.5f, 2 * px, 4 * px);
		float y0 = 2 * px + 0.002f, y1 = 2 * px + 0.004f;
		for (int cell = 0; cell < 16; cell++) {
			int col = cell % 8, row = cell / 8;
			boolean store = col == 0 || col == 7;
			if (store && row == 1) continue;
			int pit = MancalaSession.pitOfCell(cell);
			float cx = -0.5f + (col + 0.5f) * 2 * px;
			float cz = store ? 0f : (row == 0 ? 1.85f : -1.85f) * px;
			float halfX = 0.75f * px, halfZ = (store ? 3.3f : 1.45f) * px;
			s.addDiscXZ(0, BoardRenderState.BOX_SOLID, BoardRenderer.PIT_COLOR, cx, cz, halfX, halfZ, y0, y1);
			BoardRenderer.addSeeds(s, 0, pit, game.seeds(pit), cx, cz, halfX, halfZ, y1, 0.38f * px, colors);
		}
		s.valid = true;
	}

	/** A small upright frame on a foot: 7 columns by 6 rows of 2-pixel holes. */
	private static void extractConnectFour(MiniSetBlockEntity be, BoardRenderState s, Direction facing, Direction right) {
		startBoxes(be, s, facing, right);
		ConnectFourGame game = be.connectFour();
		int[] discColors = DiscColors.colors(be.woods().dyes());
		float px = 1f / 16f;
		s.addBox(0, BoardRenderState.BOX_WOOD, 0xFFFFFFFF, -0.5f, 0f, -3 * px, 0.5f, px, 3 * px);
		s.addBox(0, BoardRenderState.BOX_WOOD, 0xFFFFFFFF, -7 * px, px, -0.5f * px, 7 * px, 14 * px, 0.5f * px);
		float half = 0.8f * px;
		for (int cell = 0; cell < ConnectFourGame.COLS * ConnectFourGame.ROWS; cell++) {
			int col = cell % ConnectFourGame.COLS, row = cell / ConnectFourGame.COLS;
			float cx = (-6 + 2 * col) * px, cy = (2.5f + 2 * row) * px;
			int v = game.at(cell);
			if (v == ConnectFourGame.EMPTY) {
				s.addDiscXY(0, BoardRenderState.BOX_SOLID, BoardRenderer.C4_HOLE, cx, cy, half * 0.95f, -0.53f * px, 0.53f * px);
			} else {
				int color = discColors[v == ConnectFourGame.RED ? 0 : 1];
				s.addDiscXY(0, BoardRenderState.BOX_SOLID, color, cx, cy, half, -0.66f * px, 0.66f * px);
			}
		}
		for (int cell : game.winLine()) {
			int col = cell % ConnectFourGame.COLS, row = cell / ConnectFourGame.COLS;
			float cx = (-6 + 2 * col) * px, cy = (2.5f + 2 * row) * px;
			int mark = DiscColors.markColor(discColors[game.at(cell) == ConnectFourGame.RED ? 0 : 1], 0xB0);
			s.addDiscXY(0, BoardRenderState.BOX_GHOST, mark, cx, cy, half * 0.45f, -0.7f * px, 0.7f * px);
		}
		s.valid = true;
	}

	@Override
	public void submit(BoardRenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
		BoardRenderer.submitState(s, poseStack, collector);
	}
}
