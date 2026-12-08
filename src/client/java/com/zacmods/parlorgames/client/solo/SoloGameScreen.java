package com.zacmods.parlorgames.client.solo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import com.zacmods.parlorgames.ParlorGames;
import com.zacmods.parlorgames.SoloGameType;
import com.zacmods.parlorgames.ai.CheckersAI;
import com.zacmods.parlorgames.ai.ChessAI;
import com.zacmods.parlorgames.ai.ConnectFourAI;
import com.zacmods.parlorgames.ai.GoAI;
import com.zacmods.parlorgames.ai.GomokuAI;
import com.zacmods.parlorgames.ai.MancalaAI;
import com.zacmods.parlorgames.ai.ReversiAI;
import com.zacmods.parlorgames.checkers.CheckersGame;
import com.zacmods.parlorgames.chess.ChessGame;
import com.zacmods.parlorgames.connectfour.ConnectFourGame;
import com.zacmods.parlorgames.connectfour.DiscColors;
import com.zacmods.parlorgames.go.GoGame;
import com.zacmods.parlorgames.gomoku.GomokuGame;
import com.zacmods.parlorgames.mancala.MancalaGame;
import com.zacmods.parlorgames.reversi.ReversiGame;
import com.zacmods.parlorgames.session.MancalaSession;
import com.zacmods.parlorgames.session.ChessSession;
import com.zacmods.parlorgames.wood.BoardWoods;
import com.zacmods.parlorgames.wood.Woods;

/**
 * A top-down board for playing against the computer. Drawn over the blurred world with Minecraft
 * textures: a dark oak frame, the mod's wooden boards, pixel-art pieces and a classic grey panel.
 */
public class SoloGameScreen extends Screen {
	/** Piece sprites in this set's piece materials (built once per material pair). */
	private Identifier pieces = PieceSheet.PLAIN;
	private static final Identifier FRAME_WOOD = Identifier.withDefaultNamespace("textures/block/dark_oak_planks.png");
	/** Computer levels: Novice, Beginner, Medium, Hard, Grandmaster, shown with the matching pickaxe. */
	private static final int LEVELS = 5;
	private static final Identifier[] LEVEL_ICONS = {
			Identifier.withDefaultNamespace("textures/item/wooden_pickaxe.png"),
			Identifier.withDefaultNamespace("textures/item/iron_pickaxe.png"),
			Identifier.withDefaultNamespace("textures/item/golden_pickaxe.png"),
			Identifier.withDefaultNamespace("textures/item/diamond_pickaxe.png"),
			Identifier.withDefaultNamespace("textures/item/netherite_pickaxe.png")};

	private static final ExecutorService AI_THREAD = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Parlor Games computer player");
		t.setDaemon(true);
		return t;
	});

	private static final int FRAME = 7;
	private static final int PANEL_W = 150;
	private static final int GAP = 10;
	private static final int ROW = 22;

	private static final int TEXT = 0xFF404040;
	private static final int TEXT_GOOD = 0xFF2E7D32;
	private static final int TEXT_BAD = 0xFFB71C1C;
	private static final int HOVER = 0x40FFFFFF;
	private static final int SELECTED = 0x8034C759;
	private static final int LAST_MOVE = 0x60F7D94C;
	private static final int CHECK = 0x99FF3030;
	private static final int LEGAL_DOT = 0x9925803A;
	private static final int LEGAL_CAPTURE = 0xAAD04040;
	private static final int MUST_CAPTURE = 0xAAE0A020;

	private static final int CONFIRM_NEW = 1, CONFIRM_COLOR = 2, CONFIRM_SIZE = 3;

	private final SoloGameType type;
	private int level;
	private boolean humanWhite;
	private boolean humanBlackGo;
	private int goSize;
	private ChessGame chess;
	private CheckersGame checkers;
	private GoGame go;
	private ReversiGame reversi;
	private GomokuGame gomoku;
	private MancalaGame mancala;
	private ConnectFourGame c4;
	/** Mancala: you are always the near (bottom) side; this says whether you move first. */
	private boolean humanFirst = true;
	/** Four in a Row: whether you play Red (Red moves first). */
	private boolean humanRed = true;
	/** Earliest time the computer may start its next move (gives a pause between its turns). */
	private long aiNotBefore;
	/** Four in a Row 2D drop animation: the cell and when it started. */
	private int dropCell = -1;
	private long dropStart;

	private int selected = -1;
	private int promoFrom = -1, promoTo = -1;
	private final Deque<String> history = new ArrayDeque<>();

	private Future<Object> aiFuture;
	private int aiFutureToken;
	private int aiToken;
	private List<Integer> aiPath;
	private int aiPathIndex;
	private long nextAiStep;

	private Component message = Component.empty();
	private int messageColor = TEXT;
	private int pendingConfirm = 0;
	private int mouseX, mouseY;

	private int cols, rows, cellPx, boardX, boardY, boardW, boardH, panelX, panelY, panelH;

	private final SoloStorage storage;

	private SoloGameScreen(SoloGameType type, SoloStorage storage) {
		super(Component.translatable("parlorgames.solo.title." + type.name().toLowerCase(java.util.Locale.ROOT)));
		this.type = type;
		this.storage = storage;
		this.level = Math.max(0, Math.min(LEVELS - 1, storage.getInt("level", 2)));
		switch (type) {
			case CHESS -> {
				humanWhite = storage.getInt("chess.human_white", 1) == 1;
				chess = ChessGame.deserialize(storage.get("chess.game", ""));
			}
			case CHECKERS -> {
				humanWhite = storage.getInt("checkers.human_white", 1) == 1;
				checkers = CheckersGame.deserialize(storage.get("checkers.game", ""));
			}
			case GO -> {
				int size = storage.getInt("go.size", 9);
				goSize = size == 13 || size == 19 ? size : 9;
				humanBlackGo = storage.getInt("go.human_black", 1) == 1;
				go = GoGame.deserialize(storage.get("go.game." + goSize, ""), goSize);
			}
			case REVERSI -> {
				humanWhite = storage.getInt("reversi.human_white", 0) == 1;
				reversi = ReversiGame.deserialize(storage.get("reversi.game", ""));
			}
			case GOMOKU -> {
				int size = storage.getInt("gomoku.size", 13);
				goSize = size == 9 || size == 19 ? size : 13;
				humanBlackGo = storage.getInt("gomoku.human_black", 1) == 1;
				gomoku = GomokuGame.deserialize(storage.get("gomoku.game." + goSize, ""), goSize);
			}
			case MANCALA -> {
				humanFirst = storage.getInt("mancala.human_first", 1) == 1;
				String saved = storage.get("mancala.game", "");
				mancala = saved.isEmpty() ? new MancalaGame(humanFirst) : MancalaGame.deserialize(saved);
			}
			case CONNECT_FOUR -> {
				humanRed = storage.getInt("c4.human_red", 1) == 1;
				c4 = ConnectFourGame.deserialize(storage.get("c4.game", ""));
			}
		}
	}

	/** Opens the game. {@code setPos} is the mini set that stores it, or null to use the config file. */
	public static void open(int gameType, net.minecraft.core.BlockPos setPos) {
		SoloStorage storage = setPos != null ? new SoloStorage.Block(setPos) : new SoloStorage.Config();
		net.minecraft.client.Minecraft.getInstance().gui.setScreen(new SoloGameScreen(SoloGameType.byIndex(gameType), storage));
	}

	// ================================================================ state helpers

	private boolean gameOver() {
		return switch (type) {
			case CHESS -> chess.status().isOver();
			case CHECKERS -> checkers.status().isOver();
			case GO -> go.phase() == GoGame.Phase.FINISHED;
			case REVERSI -> reversi.isOver();
			case GOMOKU -> gomoku.isOver();
			case MANCALA -> mancala.isOver();
			case CONNECT_FOUR -> c4.isOver();
		};
	}

	private boolean humanTurn() {
		return switch (type) {
			case CHESS -> chess.isWhiteToMove() == humanWhite;
			case CHECKERS -> checkers.isWhiteToMove() == humanWhite;
			case GO -> go.phase() != GoGame.Phase.PLAYING || go.isBlackToMove() == humanBlackGo;
			case REVERSI -> reversi.isBlackToMove() != humanWhite;
			case GOMOKU -> gomoku.isBlackToMove() == humanBlackGo;
			case MANCALA -> mancala.isNearToMove();
			case CONNECT_FOUR -> c4.isRedToMove() == humanRed;
		};
	}

	private boolean computerBusy() {
		return aiFuture != null || aiPath != null;
	}

	private boolean gameStarted() {
		return switch (type) {
			case CHESS -> chess.lastFrom() >= 0;
			case CHECKERS -> checkers.lastFrom() >= 0;
			case GO -> go.lastMove() != -1;
			case REVERSI -> reversi.lastMove() >= 0;
			case GOMOKU -> gomoku.lastMove() >= 0;
			case MANCALA -> mancala.lastPit() >= 0;
			case CONNECT_FOUR -> c4.moveCount() > 0;
		};
	}

	private String snapshot() {
		return switch (type) {
			case CHESS -> chess.serialize();
			case CHECKERS -> checkers.serialize();
			case GO -> go.serialize();
			case REVERSI -> reversi.serialize();
			case GOMOKU -> gomoku.serialize();
			case MANCALA -> mancala.serialize();
			case CONNECT_FOUR -> c4.serialize();
		};
	}

	private void restore(String s) {
		switch (type) {
			case CHESS -> chess = ChessGame.deserialize(s);
			case CHECKERS -> checkers = CheckersGame.deserialize(s);
			case GO -> go = GoGame.deserialize(s, goSize);
			case REVERSI -> reversi = ReversiGame.deserialize(s);
			case GOMOKU -> gomoku = GomokuGame.deserialize(s, goSize);
			case MANCALA -> mancala = MancalaGame.deserialize(s);
			case CONNECT_FOUR -> c4 = ConnectFourGame.deserialize(s);
		}
	}

	private void persist() {
		storage.put("level", String.valueOf(level));
		switch (type) {
			case CHESS -> {
				storage.put("chess.human_white", humanWhite ? "1" : "0");
				storage.put("chess.game", chess.serialize());
			}
			case CHECKERS -> {
				storage.put("checkers.human_white", humanWhite ? "1" : "0");
				storage.put("checkers.game", checkers.serialize());
			}
			case GO -> {
				storage.put("go.size", String.valueOf(goSize));
				storage.put("go.human_black", humanBlackGo ? "1" : "0");
				storage.put("go.game." + goSize, go.serialize());
			}
			case REVERSI -> {
				storage.put("reversi.human_white", humanWhite ? "1" : "0");
				storage.put("reversi.game", reversi.serialize());
			}
			case GOMOKU -> {
				storage.put("gomoku.size", String.valueOf(goSize));
				storage.put("gomoku.human_black", humanBlackGo ? "1" : "0");
				storage.put("gomoku.game." + goSize, gomoku.serialize());
			}
			case MANCALA -> {
				storage.put("mancala.human_first", humanFirst ? "1" : "0");
				storage.put("mancala.game", mancala.serialize());
			}
			case CONNECT_FOUR -> {
				storage.put("c4.human_red", humanRed ? "1" : "0");
				storage.put("c4.game", c4.serialize());
			}
		}
		storage.save();
	}

	private void sound(SoundEvent event, float pitch) {
		this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(event), pitch, 0.7F));
	}

	private void say(Component text, int color) {
		message = text;
		messageColor = color;
	}

	// ================================================================ layout and buttons

	@Override
	protected void init() {
		pieces = PieceSheet.get(storage.woods(false).stones());
		switch (type) {
			case GO, GOMOKU -> cols = rows = goSize;
			case MANCALA -> {
				cols = 8;
				rows = 2;
			}
			case CONNECT_FOUR -> {
				cols = ConnectFourGame.COLS;
				rows = ConnectFourGame.ROWS;
			}
			default -> cols = rows = 8;
		}
		int cap = type == SoloGameType.MANCALA ? 34 : 24;
		int maxH = this.height - 2 * FRAME - 24 - (type == SoloGameType.MANCALA ? 28 : 0);
		int maxW = this.width - PANEL_W - GAP - 2 * FRAME - 16;
		cellPx = Math.max(6, Math.min(cap, Math.min(maxH / rows, maxW / cols)));
		boardW = cols * cellPx;
		boardH = rows * cellPx;
		int total = boardW + 2 * FRAME + GAP + PANEL_W;
		boardX = (this.width - total) / 2 + FRAME;
		boardY = (this.height - boardH) / 2;
		panelX = boardX + boardW + FRAME + GAP;
		// The panel needs room for its text and buttons even next to a short board (Mancala).
		panelH = Math.max(boardH + 2 * FRAME, 214);
		panelY = (this.height - panelH) / 2;

		int full = PANEL_W - 12;
		int half = (full - 4) / 2;
		int x = panelX + 6;
		int y = panelY + panelH - 6 - 20;

		addRenderableWidget(Button.builder(Component.translatable("parlorgames.solo.done"), b -> onClose())
				.bounds(x + half + 4, y, half, 20).build());
		addRenderableWidget(Button.builder(confirmLabel(CONFIRM_NEW, Component.translatable("parlorgames.solo.new_game")), b -> {
			if (needsConfirm(CONFIRM_NEW)) return;
			newGame();
		}).bounds(x, y, half, 20).build());
		y -= ROW;

		if (type == SoloGameType.GO || type == SoloGameType.GOMOKU) {
			Component sizeLabel = Component.translatable("parlorgames.solo.board_size", goSize);
			addRenderableWidget(Button.builder(confirmLabel(CONFIRM_SIZE, sizeLabel), b -> {
				if (needsConfirm(CONFIRM_SIZE)) return;
				persist();
				goSize = goSize == 9 ? 13 : (goSize == 13 ? 19 : 9);
				if (type == SoloGameType.GO) go = GoGame.deserialize(storage.get("go.game." + goSize, ""), goSize);
				else gomoku = GomokuGame.deserialize(storage.get("gomoku.game." + goSize, ""), goSize);
				cancelComputer();
				history.clear();
				selected = -1;
				say(Component.empty(), TEXT);
				persist();
				rebuildWidgets();
				startComputerIfNeeded();
			}).bounds(x, y, full, 20).build());
			y -= ROW;
		}

		Component side = humanSideName();
		addRenderableWidget(Button.builder(confirmLabel(CONFIRM_COLOR, Component.translatable("parlorgames.solo.play_as", side)), b -> {
			if (needsConfirm(CONFIRM_COLOR)) return;
			switch (type) {
				case GO, GOMOKU -> humanBlackGo = !humanBlackGo;
				case MANCALA -> humanFirst = !humanFirst;
				case CONNECT_FOUR -> humanRed = !humanRed;
				default -> humanWhite = !humanWhite;
			}
			newGame();
		}).bounds(x, y, full, 20).build());
		y -= ROW;

		Component levelName = Component.translatable("parlorgames.solo.level." + level);
		addRenderableWidget(Button.builder(Component.translatable("parlorgames.solo.difficulty", levelName), b -> {
			level = (level + 1) % LEVELS;
			persist();
			rebuildWidgets();
		}).bounds(x, y, full, 20).build());
		y -= ROW;

		Button undo = Button.builder(Component.translatable("parlorgames.solo.undo"), b -> undo()).bounds(x, y, half, 20).build();
		undo.active = !history.isEmpty();
		addRenderableWidget(undo);
		if (type == SoloGameType.GO) {
			if (go.phase() == GoGame.Phase.SCORING) {
				addRenderableWidget(Button.builder(Component.translatable("parlorgames.solo.accept"), b -> {
					go.accept();
					finished();
				}).bounds(x + half + 4, y, half, 20).build());
				y -= ROW;
				addRenderableWidget(Button.builder(Component.translatable("parlorgames.solo.resume"), b -> {
					go.resume();
					say(Component.empty(), TEXT);
					afterMove();
				}).bounds(x + half + 4, y, half, 20).build());
			} else {
				Button pass = Button.builder(Component.translatable("parlorgames.solo.pass"), b -> humanPass())
						.bounds(x + half + 4, y, half, 20).build();
				pass.active = go.phase() == GoGame.Phase.PLAYING && humanTurn();
				addRenderableWidget(pass);
			}
		}
		// If the computer is to move (e.g. you play Black, or the screen was closed mid-game), let it.
		startComputerIfNeeded();
	}

	private boolean humanPlaysLight() {
		return switch (type) {
			case GO, GOMOKU -> !humanBlackGo;
			default -> humanWhite;
		};
	}

	/** What the player is: a colour, or (Mancala) first/second. */
	private Component humanSideName() {
		return switch (type) {
			case MANCALA -> Component.translatable(humanFirst ? "parlorgames.solo.first" : "parlorgames.solo.second");
			case CONNECT_FOUR -> discName(humanRed);
			default -> Component.translatable(humanPlaysLight() ? "parlorgames.side.white" : "parlorgames.side.black");
		};
	}

	/** The colour name of the first (or second) Four in a Row side, from the dyes the set was made with. */
	private Component discName(boolean first) {
		return Component.translatable("parlorgames.dye." + DiscColors.dyes(storage.woods(true).dyes())[first ? 0 : 1]);
	}

	private Component computerSideName() {
		return switch (type) {
			case MANCALA -> Component.translatable(humanFirst ? "parlorgames.solo.second" : "parlorgames.solo.first");
			case CONNECT_FOUR -> discName(!humanRed);
			default -> Component.translatable(humanPlaysLight() ? "parlorgames.side.black" : "parlorgames.side.white");
		};
	}

	private Component confirmLabel(int id, Component label) {
		return pendingConfirm == id ? Component.translatable("parlorgames.solo.confirm", label) : label;
	}

	/** Returns true (and asks for a second click) if this action would throw away a game in progress. */
	private boolean needsConfirm(int id) {
		if (pendingConfirm == id || !gameStarted() || gameOver()) {
			pendingConfirm = 0;
			return false;
		}
		pendingConfirm = id;
		rebuildWidgets();
		return true;
	}

	// ================================================================ game flow

	private void newGame() {
		cancelComputer();
		switch (type) {
			case CHESS -> chess = new ChessGame();
			case CHECKERS -> checkers = new CheckersGame();
			case GO -> go = new GoGame(goSize);
			case REVERSI -> reversi = new ReversiGame();
			case GOMOKU -> gomoku = new GomokuGame(goSize);
			case MANCALA -> mancala = new MancalaGame(humanFirst);
			case CONNECT_FOUR -> c4 = new ConnectFourGame();
		}
		dropCell = -1;
		selected = promoFrom = promoTo = -1;
		history.clear();
		pendingConfirm = 0;
		say(Component.empty(), TEXT);
		persist();
		rebuildWidgets();
		startComputerIfNeeded();
	}

	private void undo() {
		if (history.isEmpty()) return;
		cancelComputer();
		restore(history.pop());
		selected = promoFrom = promoTo = -1;
		say(Component.empty(), TEXT);
		persist();
		rebuildWidgets();
	}

	private void cancelComputer() {
		aiToken++;
		aiFuture = null;
		aiPath = null;
	}

	private void afterMove() {
		pendingConfirm = 0;
		persist();
		rebuildWidgets();
		if (gameOver()) {
			finished();
		} else {
			startComputerIfNeeded();
		}
	}

	private void finished() {
		persist();
		rebuildWidgets();
		int result = humanResult();
		if (result > 0) sound(SoundEvents.PLAYER_LEVELUP, 1.0F);
		else if (result < 0) sound(SoundEvents.WOOD.hitSound().orElseThrow().value(), 0.6F);
	}

	/** 1 if the human won, -1 if the computer won, 0 for a draw or unfinished game. */
	private int humanResult() {
		switch (type) {
			case CHESS -> {
				if (chess.status() != ChessGame.Status.CHECKMATE) return 0;
				boolean whiteWon = !chess.isWhiteToMove();
				return whiteWon == humanWhite ? 1 : -1;
			}
			case CHECKERS -> {
				if (checkers.status() == CheckersGame.Status.WHITE_WINS) return humanWhite ? 1 : -1;
				if (checkers.status() == CheckersGame.Status.BLACK_WINS) return humanWhite ? -1 : 1;
				return 0;
			}
			case REVERSI -> {
				if (!reversi.isOver() || reversi.winner() == ReversiGame.EMPTY) return 0;
				return (reversi.winner() == ReversiGame.WHITE) == humanWhite ? 1 : -1;
			}
			case GOMOKU -> {
				if (!gomoku.isOver() || gomoku.winner() == GomokuGame.EMPTY) return 0;
				return (gomoku.winner() == GomokuGame.BLACK) == humanBlackGo ? 1 : -1;
			}
			case MANCALA -> {
				return mancala.result();
			}
			case CONNECT_FOUR -> {
				if (!c4.isOver() || c4.winner() == ConnectFourGame.EMPTY) return 0;
				return (c4.winner() == ConnectFourGame.RED) == humanRed ? 1 : -1;
			}
			default -> {
				if (go.phase() != GoGame.Phase.FINISHED || go.winner() == GoGame.EMPTY) return 0;
				return (go.winner() == GoGame.BLACK) == humanBlackGo ? 1 : -1;
			}
		}
	}

	private void startComputerIfNeeded() {
		if (computerBusy() || gameOver() || humanTurn()) return;
		if (System.currentTimeMillis() < aiNotBefore) return;
		int token = ++aiToken;
		int lvl = level;
		Random random = new Random();
		aiFutureToken = token;
		switch (type) {
			case CHESS -> {
				ChessGame copy = ChessGame.deserialize(chess.serialize());
				aiFuture = AI_THREAD.submit(() -> ChessAI.choose(copy, lvl, random));
			}
			case CHECKERS -> {
				CheckersGame copy = checkers.copy();
				aiFuture = AI_THREAD.submit(() -> CheckersAI.choose(copy, lvl, random));
			}
			case GO -> {
				GoGame copy = go.copy();
				aiFuture = AI_THREAD.submit(() -> GoAI.choose(copy, lvl, random));
			}
			case REVERSI -> {
				ReversiGame copy = reversi.copy();
				aiFuture = AI_THREAD.submit(() -> ReversiAI.choose(copy, lvl, random));
			}
			case GOMOKU -> {
				GomokuGame copy = gomoku.copy();
				aiFuture = AI_THREAD.submit(() -> GomokuAI.choose(copy, lvl, random));
			}
			case MANCALA -> {
				MancalaGame copy = mancala.copy();
				aiFuture = AI_THREAD.submit(() -> MancalaAI.choose(copy, lvl, random));
			}
			case CONNECT_FOUR -> {
				ConnectFourGame copy = c4.copy();
				aiFuture = AI_THREAD.submit(() -> ConnectFourAI.choose(copy, lvl, random));
			}
		}
	}

	/** Called every frame: picks up the computer's move when it is ready, and animates multi-jumps. */
	@SuppressWarnings("unchecked")
	private void pollComputer() {
		if (aiFuture != null && aiFuture.isDone()) {
			Object result;
			try {
				result = aiFuture.get();
			} catch (Exception e) {
				ParlorGames.LOGGER.warn("Computer player failed", e);
				result = null;
			}
			boolean current = aiFutureToken == aiToken;
			aiFuture = null;
			if (current && result != null) applyComputerMove(result);
		}
		// The computer may need to move again (Mancala extra turns, Reversi passes) after a short pause.
		if (!computerBusy() && !gameOver() && !humanTurn()) startComputerIfNeeded();
		if (aiPath != null && System.currentTimeMillis() >= nextAiStep) {
			int from = aiPath.get(aiPathIndex), to = aiPath.get(aiPathIndex + 1);
			boolean jump = Math.abs((to >> 3) - (from >> 3)) == 2;
			checkers.step(from, to);
			sound(jump ? SoundEvents.WOOD.hitSound().orElseThrow().value() : SoundEvents.WOOD.placeSound().orElseThrow().value(), jump ? 1.1F : 1.5F);
			aiPathIndex++;
			nextAiStep = System.currentTimeMillis() + 350;
			if (aiPathIndex >= aiPath.size() - 1) {
				aiPath = null;
				afterMove();
			}
		}
	}

	@SuppressWarnings("unchecked")
	private void applyComputerMove(Object result) {
		switch (type) {
			case CHESS -> {
				ChessGame.Move m = (ChessGame.Move) result;
				boolean capture = chess.pieceAt(m.to()) != 0;
				chess.play(m);
				sound(capture ? SoundEvents.WOOD.hitSound().orElseThrow().value() : SoundEvents.WOOD.placeSound().orElseThrow().value(), capture ? 1.1F : 1.5F);
				afterMove();
			}
			case CHECKERS -> {
				aiPath = (List<Integer>) result;
				aiPathIndex = 0;
				nextAiStep = System.currentTimeMillis() + 150;
			}
			case GO -> {
				int p = (Integer) result;
				if (p == GoAI.PASS) {
					go.pass();
					say(Component.translatable("parlorgames.solo.computer_passed"), TEXT);
					if (go.phase() == GoGame.Phase.SCORING) {
						GoAI.markLikelyDead(go);
						say(Component.translatable("parlorgames.solo.scoring_help"), TEXT);
					}
				} else {
					int before = go.capturedByBlack() + go.capturedByWhite();
					go.play(p);
					boolean capture = go.capturedByBlack() + go.capturedByWhite() > before;
					sound(capture ? SoundEvents.WOOD.hitSound().orElseThrow().value() : SoundEvents.WOOD.placeSound().orElseThrow().value(), capture ? 1.0F : 1.7F);
				}
				afterMove();
			}
			case REVERSI -> {
				int cell = (Integer) result;
				if (cell >= 0) {
					reversi.play(cell);
					sound(SoundEvents.WOOD.placeSound().orElseThrow().value(), 1.5F);
					// If you now have no move, the computer goes again.
					if (reversi.lastWasPass() && !reversi.isOver()) say(Component.translatable("parlorgames.solo.you_pass"), TEXT);
				}
				aiNotBefore = System.currentTimeMillis() + 450;
				afterMove();
			}
			case GOMOKU -> {
				gomoku.play((Integer) result);
				sound(SoundEvents.WOOD.placeSound().orElseThrow().value(), 1.7F);
				afterMove();
			}
			case MANCALA -> {
				int pit = (Integer) result;
				if (pit >= 0) {
					mancala.play(pit);
					sound(SoundEvents.WOOD.hitSound().orElseThrow().value(), 1.8F);
					if (mancala.lastEvent() == 1 && !mancala.isOver()) say(Component.translatable("parlorgames.solo.computer_again"), TEXT);
					else if (mancala.lastEvent() == 2) say(Component.translatable("parlorgames.solo.computer_captured", mancala.lastCaptured()), TEXT);
				}
				aiNotBefore = System.currentTimeMillis() + 600;
				afterMove();
			}
			case CONNECT_FOUR -> {
				int cell = c4.play((Integer) result);
				startDrop(cell);
				afterMove();
			}
		}
	}

	private void startDrop(int cell) {
		dropCell = cell;
		dropStart = System.currentTimeMillis();
		sound(SoundEvents.WOOD.hitSound().orElseThrow().value(), 1.4F);
	}

	private void humanPass() {
		if (computerBusy() || go.phase() != GoGame.Phase.PLAYING || !humanTurn()) return;
		history.push(snapshot());
		go.pass();
		sound(SoundEvents.WOODEN_BUTTON_CLICK_OFF, 1.0F);
		if (go.phase() == GoGame.Phase.SCORING) {
			GoAI.markLikelyDead(go);
			say(Component.translatable("parlorgames.solo.scoring_help"), TEXT);
		}
		afterMove();
	}

	// ================================================================ clicks

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		int cell = cellAt(mouseX, mouseY);
		if (cell < 0) return false;
		if (computerBusy()) return true;
		switch (type) {
			case CHESS -> clickChess(cell);
			case CHECKERS -> clickCheckers(cell);
			case GO -> clickGo(cell);
			case REVERSI -> clickReversi(cell);
			case GOMOKU -> clickGomoku(cell);
			case MANCALA -> clickMancala(cell);
			case CONNECT_FOUR -> clickConnectFour(cell);
		}
		return true;
	}

	private void clickReversi(int cell) {
		if (reversi.isOver() || !humanTurn()) return;
		if (!reversi.isLegal(cell)) {
			say(Component.translatable("parlorgames.msg.reversi_illegal"), TEXT_BAD);
			return;
		}
		history.push(snapshot());
		reversi.play(cell);
		sound(SoundEvents.WOOD.placeSound().orElseThrow().value(), 1.5F);
		say(Component.empty(), TEXT);
		// If the computer has no move it passes and it's your turn again.
		if (reversi.lastWasPass() && !reversi.isOver()) say(Component.translatable("parlorgames.solo.computer_passed"), TEXT);
		afterMove();
	}

	private void clickGomoku(int p) {
		if (gomoku.isOver() || !humanTurn() || !gomoku.isLegal(p)) return;
		history.push(snapshot());
		gomoku.play(p);
		sound(SoundEvents.WOOD.placeSound().orElseThrow().value(), 1.7F);
		say(Component.empty(), TEXT);
		afterMove();
	}

	private void clickMancala(int cell) {
		if (mancala.isOver() || !humanTurn()) return;
		int pit = MancalaSession.pitOfCell(cell);
		if (!MancalaGame.isNearPit(pit)) {
			say(Component.translatable("parlorgames.solo.mancala_your_row"), TEXT_BAD);
			return;
		}
		if (!mancala.isLegal(pit)) {
			say(Component.translatable("parlorgames.msg.mancala_empty"), TEXT_BAD);
			return;
		}
		history.push(snapshot());
		mancala.play(pit);
		sound(SoundEvents.WOOD.hitSound().orElseThrow().value(), 1.8F);
		say(Component.empty(), TEXT);
		if (mancala.lastEvent() == 1 && !mancala.isOver()) say(Component.translatable("parlorgames.solo.you_again"), TEXT_GOOD);
		else if (mancala.lastEvent() == 2) say(Component.translatable("parlorgames.solo.you_captured", mancala.lastCaptured()), TEXT_GOOD);
		aiNotBefore = System.currentTimeMillis() + 300;
		afterMove();
	}

	private void clickConnectFour(int cell) {
		int col = cell % ConnectFourGame.COLS;
		if (c4.isOver() || !humanTurn()) return;
		if (!c4.isLegal(col)) {
			say(Component.translatable("parlorgames.msg.c4_full"), TEXT_BAD);
			return;
		}
		history.push(snapshot());
		startDrop(c4.play(col));
		say(Component.empty(), TEXT);
		aiNotBefore = System.currentTimeMillis() + 350;
		afterMove();
	}

	private void clickChess(int sq) {
		if (chess.status().isOver() || !humanTurn()) return;
		if (promoTo >= 0) {
			int[] squares = ChessSession.promotionSquares(promoTo);
			for (int i = 0; i < 4; i++) {
				if (squares[i] == sq) {
					ChessGame.Move m = chess.findLegal(promoFrom, promoTo, ChessSession.PROMOTION_CHOICES[i]);
					promoFrom = promoTo = -1;
					if (m != null) humanChessMove(m);
					return;
				}
			}
			promoFrom = promoTo = -1;
			return;
		}
		int piece = chess.pieceAt(sq);
		boolean own = piece != 0 && ChessGame.isWhite(piece) == humanWhite;
		if (own) {
			selected = sq == selected ? -1 : sq;
			if (selected >= 0) sound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.6F);
			return;
		}
		if (selected < 0) return;
		ChessGame.Move m = chess.findLegal(selected, sq, 0);
		if (m == null) {
			say(Component.translatable("parlorgames.msg.illegal"), TEXT_BAD);
			return;
		}
		if (chess.isPromotionMove(selected, sq)) {
			promoFrom = selected;
			promoTo = sq;
			return;
		}
		humanChessMove(m);
	}

	private void humanChessMove(ChessGame.Move m) {
		history.push(snapshot());
		boolean capture = chess.pieceAt(m.to()) != 0;
		chess.play(m);
		selected = -1;
		say(Component.empty(), TEXT);
		sound(capture ? SoundEvents.WOOD.hitSound().orElseThrow().value() : SoundEvents.WOOD.placeSound().orElseThrow().value(), capture ? 1.1F : 1.5F);
		afterMove();
	}

	private void clickCheckers(int sq) {
		if (checkers.status().isOver() || !humanTurn()) return;
		int jumping = checkers.jumpingPiece();
		int piece = checkers.pieceAt(sq);
		boolean own = piece != 0 && (piece > 0) == humanWhite;
		if (jumping < 0 && own) {
			if (sq == selected) {
				selected = -1;
			} else if (checkers.targetsFrom(sq).isEmpty()) {
				say(Component.translatable(checkers.captureAvailable() ? "parlorgames.msg.must_capture" : "parlorgames.msg.cannot_move"), TEXT_BAD);
			} else {
				selected = sq;
				sound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.6F);
			}
			return;
		}
		int from = jumping >= 0 ? jumping : selected;
		if (from < 0 || !checkers.targetsFrom(from).contains(sq)) {
			if (from >= 0) say(Component.translatable(jumping >= 0 ? "parlorgames.msg.keep_jumping" : "parlorgames.msg.illegal"), TEXT_BAD);
			return;
		}
		if (jumping < 0) history.push(snapshot());
		boolean jump = Math.abs((sq >> 3) - (from >> 3)) == 2;
		checkers.step(from, sq);
		sound(jump ? SoundEvents.WOOD.hitSound().orElseThrow().value() : SoundEvents.WOOD.placeSound().orElseThrow().value(), jump ? 1.1F : 1.5F);
		say(Component.empty(), TEXT);
		if (checkers.jumpingPiece() >= 0) {
			selected = checkers.jumpingPiece();
			say(Component.translatable("parlorgames.msg.keep_jumping"), TEXT);
			persist();
			return;
		}
		selected = -1;
		afterMove();
	}

	private void clickGo(int p) {
		if (go.phase() == GoGame.Phase.SCORING) {
			if (go.toggleDead(p)) {
				sound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.2F);
				persist();
			}
			return;
		}
		if (go.phase() != GoGame.Phase.PLAYING || !humanTurn()) return;
		GoGame.PlayResult r = go.check(p);
		switch (r) {
			case OK -> {
				history.push(snapshot());
				int before = go.capturedByBlack() + go.capturedByWhite();
				go.play(p);
				boolean capture = go.capturedByBlack() + go.capturedByWhite() > before;
				sound(capture ? SoundEvents.WOOD.hitSound().orElseThrow().value() : SoundEvents.WOOD.placeSound().orElseThrow().value(), capture ? 1.0F : 1.7F);
				say(Component.empty(), TEXT);
				afterMove();
			}
			case KO -> say(Component.translatable("parlorgames.msg.go_ko"), TEXT_BAD);
			case SUICIDE -> say(Component.translatable("parlorgames.msg.go_suicide"), TEXT_BAD);
			default -> {
			}
		}
	}

	@Override
	public void onClose() {
		persist();
		this.minecraft.gui.setScreen(null);
	}

	// ================================================================ board coordinates

	private boolean flipped() {
		return (type == SoloGameType.CHESS || type == SoloGameType.CHECKERS) && !humanWhite;
	}

	/** Screen column and row (from the top) of a cell. Row 0 of every game is at the bottom. */
	private int screenCol(int cell) {
		int col = cell % cols;
		return flipped() ? cols - 1 - col : col;
	}

	private int screenRow(int cell) {
		int row = cell / cols;
		return flipped() ? row : rows - 1 - row;
	}

	private int cellAt(int mx, int my) {
		if (mx < boardX || my < boardY || mx >= boardX + boardW || my >= boardY + boardH) return -1;
		int sc = (mx - boardX) / cellPx, sr = (my - boardY) / cellPx;
		int col = flipped() ? cols - 1 - sc : sc;
		int row = flipped() ? sr : rows - 1 - sr;
		return row * cols + col;
	}

	/** Mancala: the board cell showing a pit (a store's lower cell). */
	private static int cellOfPit(int pit) {
		if (pit == MancalaGame.NEAR_STORE) return 7;
		if (pit == MancalaGame.FAR_STORE) return 0;
		if (MancalaGame.isNearPit(pit)) return pit + 1;
		return 8 + (13 - pit);
	}

	// ================================================================ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		int mx = (int) g.mouseX();
		int my = (int) g.mouseY();
		super.extractBackground(g);
		this.mouseX = mx;
		this.mouseY = my;
		pollComputer();

		drawFrame(g);
		drawPanel(g);
		drawWoodBoard(g);

		switch (type) {
			case CHESS -> drawChess(g);
			case CHECKERS -> drawCheckers(g);
			case GO -> drawGo(g);
			case REVERSI -> drawReversi(g);
			case GOMOKU -> drawGomoku(g);
			case MANCALA -> drawMancala(g);
			case CONNECT_FOUR -> drawConnectFour(g);
		}
		int hover = cellAt(mx, my);
		boolean squares = type == SoloGameType.CHESS || type == SoloGameType.CHECKERS || type == SoloGameType.REVERSI;
		if (hover >= 0 && squares && !computerBusy()) fillCell(g, hover, HOVER);
	}

	private static Identifier guiTexture(String wood) {
		Identifier block = Woods.planksTexture(wood);
		return Identifier.fromNamespaceAndPath(block.getNamespace(), "textures/" + block.getPath() + ".png");
	}

	/** The board in the woods it was crafted from, with the same contrast rules as in the world. */
	private void drawWoodBoard(GuiGraphicsExtractor g) {
		boolean oneWood = type != SoloGameType.CHESS && type != SoloGameType.CHECKERS && type != SoloGameType.REVERSI;
		BoardWoods woods = storage.woods(oneWood);
		if (woods.single() || oneWood) {
			Identifier tex = guiTexture(woods.first());
			int tile = Math.min(cellPx, 24) * 4;
			g.enableScissor(boardX, boardY, boardX + boardW, boardY + boardH);
			for (int y = boardY; y < boardY + boardH; y += tile) {
				for (int x = boardX; x < boardX + boardW; x += tile) {
					g.blit(GuiPipeline.TEXTURED, tex, x, y, 0, 0, tile, tile, 16, 16, 16, 16);
				}
			}
			g.disableScissor();
			if (type == SoloGameType.GO || type == SoloGameType.GOMOKU) drawGoGrid(g, Woods.luminance(woods.first()) > 0.42f ? 0xFF2A1C10 : 0xFFE8DCC0);
			return;
		}
		Woods.Contrast c = Woods.contrast(woods.first(), woods.second());
		Identifier lightTex = guiTexture(c.lightWood()), darkTex = guiTexture(c.darkWood());
		int darkShade = Math.round((1f - c.darkMultiplier()) * 255);
		int lightShade = Math.round(c.lightWhiteAlpha() * 255);
		for (int cell = 0; cell < 64; cell++) {
			boolean dark = ((cell % 8) + (cell / 8)) % 2 == 0;
			int x = cellX(cell), y = cellY(cell);
			int u = (screenCol(cell) % 4) * 4, v = (screenRow(cell) % 4) * 4;
			g.blit(GuiPipeline.TEXTURED, dark ? darkTex : lightTex, x, y, u, v, cellPx, cellPx, 4, 4, 16, 16);
			if (dark && darkShade > 2) g.fill(x, y, x + cellPx, y + cellPx, darkShade << 24);
			if (!dark && lightShade > 2) g.fill(x, y, x + cellPx, y + cellPx, (lightShade << 24) | 0xFFFFFF);
		}
	}

	private void drawGoGrid(GuiGraphicsExtractor g, int color) {
		int half = cellPx / 2;
		int first = boardX + half, last = boardX + (goSize - 1) * cellPx + half;
		int top = boardY + half, bottom = boardY + (goSize - 1) * cellPx + half;
		for (int i = 0; i < goSize; i++) {
			int x = boardX + i * cellPx + half, y = boardY + i * cellPx + half;
			g.fill(x, top, x + 1, bottom + 1, color);
			g.fill(first, y, last + 1, y + 1, color);
		}
		int r = Math.max(1, cellPx / 8);
		for (int p : GoGame.starPoints(goSize)) {
			int x = cellX(p) + half, y = cellY(p) + half;
			g.fill(x - r, y - r, x + r + 1, y + r + 1, color);
		}
	}

	private void drawFrame(GuiGraphicsExtractor g) {
		int x0 = boardX - FRAME, y0 = boardY - FRAME, x1 = boardX + boardW + FRAME, y1 = boardY + boardH + FRAME;
		g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF000000);
		g.enableScissor(x0, y0, x1, y1);
		for (int y = y0; y < y1; y += 16) {
			for (int x = x0; x < x1; x += 16) {
				g.blit(GuiPipeline.TEXTURED, FRAME_WOOD, x, y, 0, 0, 16, 16, 16, 16);
			}
		}
		g.disableScissor();
		g.fill(boardX - 1, boardY - 1, boardX + boardW + 1, boardY + boardH + 1, 0xFF1E140C);
	}

	/** Classic Minecraft container panel: light grey with a bevelled edge. */
	private void drawPanel(GuiGraphicsExtractor g) {
		int x0 = panelX, y0 = panelY, x1 = panelX + PANEL_W, y1 = panelY + panelH;
		g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF000000);
		g.fill(x0, y0, x1, y1, 0xFFC6C6C6);
		g.fill(x0, y0, x1 - 1, y0 + 2, 0xFFFFFFFF);
		g.fill(x0, y0, x0 + 2, y1 - 1, 0xFFFFFFFF);
		g.fill(x0 + 1, y1 - 2, x1, y1, 0xFF555555);
		g.fill(x1 - 2, y0 + 1, x1, y1, 0xFF555555);
	}

	private int cellX(int cell) {
		return boardX + screenCol(cell) * cellPx;
	}

	private int cellY(int cell) {
		return boardY + screenRow(cell) * cellPx;
	}

	private void fillCell(GuiGraphicsExtractor g, int cell, int color) {
		if (cell < 0) return;
		g.fill(cellX(cell), cellY(cell), cellX(cell) + cellPx, cellY(cell) + cellPx, color);
	}

	private void dot(GuiGraphicsExtractor g, int cell, int color, float fraction) {
		int s = Math.max(2, Math.round(cellPx * fraction));
		int x = cellX(cell) + (cellPx - s) / 2, y = cellY(cell) + (cellPx - s) / 2;
		g.fill(x, y, x + s, y + s, color);
	}

	private void corners(GuiGraphicsExtractor g, int cell, int color) {
		int x = cellX(cell), y = cellY(cell), k = Math.max(2, cellPx / 4), t = Math.max(1, cellPx / 10);
		g.fill(x, y, x + k, y + t, color);
		g.fill(x, y, x + t, y + k, color);
		g.fill(x + cellPx - k, y, x + cellPx, y + t, color);
		g.fill(x + cellPx - t, y, x + cellPx, y + k, color);
		g.fill(x, y + cellPx - t, x + k, y + cellPx, color);
		g.fill(x, y + cellPx - k, x + t, y + cellPx, color);
		g.fill(x + cellPx - k, y + cellPx - t, x + cellPx, y + cellPx, color);
		g.fill(x + cellPx - t, y + cellPx - k, x + cellPx, y + cellPx, color);
	}

	/** Draws sprite (col, row) from the 128x64 piece sheet on a cell. */
	private void sprite(GuiGraphicsExtractor g, int cell, int col, int row) {
		g.blit(GuiPipeline.TEXTURED, pieces, cellX(cell), cellY(cell), col * 16, row * 16, cellPx, cellPx, 16, 16, 128, 64);
	}

	private void drawChess(GuiGraphicsExtractor g) {
		fillCell(g, chess.lastFrom(), LAST_MOVE);
		fillCell(g, chess.lastTo(), LAST_MOVE);
		if (chess.isInCheck(chess.isWhiteToMove())) fillCell(g, chess.kingSquare(chess.isWhiteToMove()), CHECK);
		fillCell(g, selected, SELECTED);
		int[] promo = promoTo >= 0 ? ChessSession.promotionSquares(promoTo) : new int[0];
		for (int sq = 0; sq < 64; sq++) {
			boolean picker = false;
			for (int p : promo) if (p == sq) picker = true;
			int piece = chess.pieceAt(sq);
			if (piece != 0 && !picker) sprite(g, sq, ChessGame.type(piece) - 1, piece > 0 ? 0 : 1);
		}
		if (selected >= 0 && promoTo < 0) {
			boolean pawn = ChessGame.type(chess.pieceAt(selected)) == ChessGame.PAWN;
			for (ChessGame.Move m : chess.legalMovesFrom(selected)) {
				boolean capture = chess.pieceAt(m.to()) != 0 || (pawn && ChessGame.file(m.to()) != ChessGame.file(selected));
				if (capture) corners(g, m.to(), LEGAL_CAPTURE);
				else dot(g, m.to(), LEGAL_DOT, 0.3f);
			}
		}
		for (int i = 0; i < promo.length; i++) {
			fillCell(g, promo[i], humanWhite ? 0xE0303030 : 0xE0E8E8E8);
			sprite(g, promo[i], ChessSession.PROMOTION_CHOICES[i] - 1, humanWhite ? 0 : 1);
		}
	}

	private void drawCheckers(GuiGraphicsExtractor g) {
		fillCell(g, checkers.lastFrom(), LAST_MOVE);
		fillCell(g, checkers.lastTo(), LAST_MOVE);
		int sel = checkers.jumpingPiece() >= 0 ? checkers.jumpingPiece() : selected;
		fillCell(g, sel, SELECTED);
		for (int sq = 0; sq < 64; sq++) {
			int p = checkers.pieceAt(sq);
			if (p != 0) sprite(g, sq, Math.abs(p) == CheckersGame.KING ? 7 : 6, p > 0 ? 0 : 1);
		}
		if (humanTurn() && !computerBusy() && !checkers.status().isOver()) {
			if (sel >= 0) {
				for (int to : checkers.targetsFrom(sel)) dot(g, to, LEGAL_DOT, 0.3f);
			} else if (checkers.captureAvailable()) {
				for (int sq = 0; sq < 64; sq++) if (!checkers.targetsFrom(sq).isEmpty()) corners(g, sq, MUST_CAPTURE);
			}
		}
	}

	private void drawGo(GuiGraphicsExtractor g) {
		int n = goSize * goSize;
		boolean scoring = go.phase() == GoGame.Phase.SCORING || (go.phase() == GoGame.Phase.FINISHED && !go.byResignation());
		int[] owner = scoring ? go.ownership() : null;
		for (int p = 0; p < n; p++) {
			int st = go.stoneAt(p);
			if (st != GoGame.EMPTY) {
				boolean dead = scoring && go.isDead(p);
				sprite(g, p, (st == GoGame.BLACK ? 0 : 1) + (dead ? 2 : 0), 2);
			}
			if (owner != null && owner[p] != GoGame.EMPTY && (st == GoGame.EMPTY || go.isDead(p))) {
				dot(g, p, owner[p] == GoGame.BLACK ? 0xFF141414 : 0xFFF8F8F8, 0.3f);
			}
		}
		if (go.lastMove() >= 0 && go.stoneAt(go.lastMove()) != GoGame.EMPTY && go.phase() == GoGame.Phase.PLAYING) {
			dot(g, go.lastMove(), 0xFFD03030, 0.25f);
		}
		int hover = cellAt(mouseX, mouseY);
		if (hover >= 0 && !computerBusy() && go.phase() == GoGame.Phase.PLAYING && humanTurn() && go.check(hover) == GoGame.PlayResult.OK) {
			sprite(g, hover, humanBlackGo ? 2 : 3, 2);
		}
	}

	private void drawReversi(GuiGraphicsExtractor g) {
		fillCell(g, reversi.lastMove(), LAST_MOVE);
		for (int c = 0; c < 64; c++) {
			int d = reversi.at(c);
			if (d != ReversiGame.EMPTY) sprite(g, c, d == ReversiGame.BLACK ? 0 : 1, 2);
		}
		if (reversi.lastMove() >= 0) dot(g, reversi.lastMove(), 0xFFD03030, 0.2f);
		if (humanTurn() && !computerBusy() && !reversi.isOver()) {
			int hover = cellAt(mouseX, mouseY);
			for (int c : reversi.legalMoves()) {
				if (c == hover) sprite(g, c, humanWhite ? 3 : 2, 2);
				else dot(g, c, LEGAL_DOT, 0.22f);
			}
		}
	}

	private void drawGomoku(GuiGraphicsExtractor g) {
		int n = goSize * goSize;
		for (int p = 0; p < n; p++) {
			int st = gomoku.at(p);
			if (st != GomokuGame.EMPTY) sprite(g, p, st == GomokuGame.BLACK ? 0 : 1, 2);
		}
		int[] line = gomoku.winLine();
		if (line != null) {
			for (int p : line) dot(g, p, 0xFFD03030, 0.3f);
		} else if (gomoku.lastMove() >= 0) {
			dot(g, gomoku.lastMove(), 0xFFD03030, 0.25f);
		}
		int hover = cellAt(mouseX, mouseY);
		if (hover >= 0 && !computerBusy() && humanTurn() && gomoku.isLegal(hover)) sprite(g, hover, humanBlackGo ? 2 : 3, 2);
	}


	private void drawMancala(GuiGraphicsExtractor g) {
		int[] seedColors = com.zacmods.parlorgames.mancala.SeedStyle.colors(storage.woods(true).seeds());
		int hoverCell = cellAt(mouseX, mouseY);
		int hoverPit = hoverCell >= 0 ? MancalaSession.pitOfCell(hoverCell) : -1;
		boolean canPick = humanTurn() && !computerBusy() && !mancala.isOver();
		for (int pit = 0; pit < 14; pit++) {
			int cell = cellOfPit(pit);
			int x = cellX(cell), y = cellY(cell);
			boolean store = pit == MancalaGame.NEAR_STORE || pit == MancalaGame.FAR_STORE;
			int h = store ? 2 * cellPx : cellPx;
			if (store) y = boardY;
			int inset = Math.max(2, cellPx / 8);
			int x0 = x + inset, y0 = y + inset, x1 = x + cellPx - inset, y1 = y + h - inset;
			// A sunken cup: dark rim, darker inside, bevelled corners.
			int cut = Math.max(2, cellPx / 5);
			int rim = 0xFF2A1A0E, inside = 0xFF4A3220;
			if (pit == mancala.lastPit()) inside = 0xFF6A5222;
			if (canPick && pit == hoverPit && mancala.isLegal(pit)) inside = 0xFF5E6A2A;
			g.fill(x0 + cut, y0, x1 - cut, y1, rim);
			g.fill(x0, y0 + cut, x1, y1 - cut, rim);
			g.fill(x0 + cut / 2, y0 + cut / 2, x1 - cut / 2, y1 - cut / 2, rim);
			g.fill(x0 + cut, y0 + 1, x1 - cut, y1 - 1, inside);
			g.fill(x0 + 1, y0 + cut, x1 - 1, y1 - cut, inside);
			g.fill(x0 + cut / 2 + 1, y0 + cut / 2 + 1, x1 - cut / 2 - 1, y1 - cut / 2 - 1, inside);
			// Seeds, scattered the same way every frame.
			int count = mancala.seeds(pit);
			int shown = Math.min(count, store ? 40 : 18);
			int sz = Math.max(2, cellPx / 9);
			int spanX = x1 - x0 - 2 * cut - sz, spanY = y1 - y0 - 2 * cut - sz;
			for (int i = 0; i < shown; i++) {
				int hsh = (pit * 92821 + i * 68917) ^ (i * i * 31);
				hsh ^= hsh >>> 7;
				int sx = x0 + cut + Math.floorMod(hsh, Math.max(1, spanX));
				int sy = y0 + cut + Math.floorMod(hsh >>> 11, Math.max(1, spanY));
				int col = seedColors[Math.floorMod(pit * 7 + i * 5, seedColors.length)];
				g.fill(sx, sy, sx + sz, sy + sz, col);
				g.fill(sx, sy + sz - 1, sx + sz, sy + sz, 0x50000000);
			}
		}
	}

	private void drawConnectFour(GuiGraphicsExtractor g) {
		long now = System.currentTimeMillis();
		float t = dropCell >= 0 ? Math.min(1f, (now - dropStart) / 350f) : 1f;
		if (t >= 1f) dropCell = -1;
		int hoverCell = cellAt(mouseX, mouseY);
		boolean canDrop = humanTurn() && !computerBusy() && !c4.isOver() && dropCell < 0;
		int hoverCol = hoverCell >= 0 && canDrop ? hoverCell % ConnectFourGame.COLS : -1;
		if (hoverCol >= 0) {
			g.fill(boardX + hoverCol * cellPx, boardY, boardX + (hoverCol + 1) * cellPx, boardY + boardH, 0x30FFFFFF);
		}
		int[] colors = DiscColors.colors(storage.woods(true).dyes());
		for (int c = 0; c < ConnectFourGame.COLS * ConnectFourGame.ROWS; c++) {
			sprite(g, c, 0, 3);
			int d = c4.at(c);
			if (d != ConnectFourGame.EMPTY && c != dropCell) drawDisc(g, cellX(c), cellY(c), colors[d == ConnectFourGame.RED ? 0 : 1], 0xFF);
		}
		if (dropCell >= 0) {
			int d = c4.at(dropCell);
			int targetY = cellY(dropCell);
			int y = Math.round(boardY - cellPx + (targetY - boardY + cellPx) * t * t);
			g.enableScissor(boardX, boardY, boardX + boardW, boardY + boardH);
			drawDisc(g, cellX(dropCell), y, colors[d == ConnectFourGame.RED ? 0 : 1], 0xFF);
			g.disableScissor();
		}
		if (hoverCol >= 0 && c4.isLegal(hoverCol)) {
			int cell = c4.dropRow(hoverCol) * ConnectFourGame.COLS + hoverCol;
			drawDisc(g, cellX(cell), cellY(cell), colors[humanRed ? 0 : 1], 0x80);
		}
		int[] line = c4.winLine();
		if (line != null && line.length > 0 && dropCell < 0) {
			for (int c : line) dot(g, c, DiscColors.markColor(colors[c4.at(c) == ConnectFourGame.RED ? 0 : 1], 0xFF), 0.22f);
		} else if (c4.lastMove() >= 0 && dropCell < 0) {
			int lm = c4.lastMove();
			dot(g, lm, DiscColors.markColor(colors[c4.at(lm) == ConnectFourGame.RED ? 0 : 1], 0xC0), 0.14f);
		}
	}

	/** A Four in a Row disc in any colour: a darker rim, the body, and a small highlight. */
	private void drawDisc(GuiGraphicsExtractor g, int x, int y, int color, int alpha) {
		int body = (alpha << 24) | (color & 0xFFFFFF);
		int rim = (alpha << 24) | (scale(color, 0.68f) & 0xFFFFFF);
		int shine = (alpha << 24) | (lighten(color, 0.45f) & 0xFFFFFF);
		int m = Math.max(1, cellPx / 12);
		octagon(g, x + m, y + m, cellPx - 2 * m, rim);
		int r = Math.max(1, cellPx / 10);
		octagon(g, x + m + r, y + m + r, cellPx - 2 * m - 2 * r, body);
		int h = Math.max(1, cellPx / 7);
		g.fill(x + cellPx / 3, y + cellPx / 3 - h / 2, x + cellPx / 3 + h, y + cellPx / 3 + h / 2 + 1, shine);
	}

	/** A filled octagon in a size x size box, drawn as three non-overlapping rectangles. */
	private static void octagon(GuiGraphicsExtractor g, int x, int y, int size, int color) {
		if (size <= 0) return;
		int c = Math.max(1, Math.round(size * 0.29f));
		g.fill(x + c, y, x + size - c, y + c, color);
		g.fill(x, y + c, x + size, y + size - c, color);
		g.fill(x + c, y + size - c, x + size - c, y + size, color);
	}

	private static int scale(int argb, float f) {
		int r = Math.round(((argb >> 16) & 0xFF) * f), g = Math.round(((argb >> 8) & 0xFF) * f), b = Math.round((argb & 0xFF) * f);
		return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
	}

	private static int lighten(int argb, float f) {
		int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
		r += Math.round((255 - r) * f);
		g += Math.round((255 - g) * f);
		b += Math.round((255 - b) * f);
		return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
	}

	/** Mancala seed counts, drawn as text over each pit and store. */
	private void drawMancalaCounts(GuiGraphicsExtractor g) {
		for (int pit = 0; pit < 14; pit++) {
			int cell = cellOfPit(pit);
			boolean store = pit == MancalaGame.NEAR_STORE || pit == MancalaGame.FAR_STORE;
			String n = String.valueOf(mancala.seeds(pit));
			int x = cellX(cell) + (cellPx - this.font.width(n)) / 2;
			int y;
			if (store) y = boardY + cellPx - 4;
			else if (MancalaGame.isNearPit(pit)) y = boardY + boardH + FRAME + 3;
			else y = boardY - FRAME - 11;
			int color = store ? 0xFFFFF0C0 : 0xFFFFFFFF;
			g.text(this.font, n, x, y, color, true);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		if (type == SoloGameType.MANCALA) drawMancalaCounts(g);
		int x = panelX + 8;
		int y = panelY + 8;
		g.text(this.font, this.title.getString(), x, y, TEXT, false);
		y += 16;

		boolean humanToMove = humanTurn() && !gameOver();
		String you = Component.translatable("parlorgames.solo.you").getString() + " (" + humanSideName().getString() + ")";
		String cpu = Component.translatable("parlorgames.solo.computer").getString() + " (" + computerSideName().getString() + ")";
		String levelLine = Component.translatable("parlorgames.solo.material." + level).getString() + " \u2013 "
				+ Component.translatable("parlorgames.solo.level." + level).getString();
		g.text(this.font, (humanToMove ? "▶ " : "   ") + you, x, y, TEXT, false);
		y += 12;
		g.blit(GuiPipeline.TEXTURED, LEVEL_ICONS[level], x + 9, y - 3, 0, 0, 12, 12, 16, 16, 16, 16);
		g.text(this.font, (!humanToMove && !gameOver() ? "▶ " : "   ") + "   " + cpu, x, y, TEXT, false);
		y += 16;

		String status;
		int color = TEXT;
		int result = humanResult();
		if (gameOver()) {
			status = Component.translatable(result > 0 ? "parlorgames.solo.you_win" : (result < 0 ? "parlorgames.solo.you_lose" : "parlorgames.solo.draw")).getString();
			color = result > 0 ? TEXT_GOOD : (result < 0 ? TEXT_BAD : TEXT);
		} else if (computerBusy()) {
			int dots = (int) (System.currentTimeMillis() / 400 % 4);
			status = Component.translatable("parlorgames.solo.thinking").getString() + ".".repeat(dots);
		} else if (type == SoloGameType.GO && go.phase() == GoGame.Phase.SCORING) {
			double[] s = go.score();
			status = "B " + fmt(s[0]) + " • W " + fmt(s[1]);
		} else {
			status = Component.translatable("parlorgames.solo.your_turn").getString();
			if (type == SoloGameType.CHESS && chess.isInCheck(chess.isWhiteToMove())) status += " • Check!";
		}
		g.text(this.font, status, x, y, color, false);
		y += 12;

		if (type == SoloGameType.GO) {
			int mine = humanBlackGo ? go.capturedByBlack() : go.capturedByWhite();
			int theirs = humanBlackGo ? go.capturedByWhite() : go.capturedByBlack();
			for (String line : wrap(Component.translatable("parlorgames.solo.captures", mine, theirs).getString())) {
				g.text(this.font, line, x, y, TEXT, false);
				y += 10;
			}
			if (go.phase() == GoGame.Phase.FINISHED && !go.byResignation()) {
				double[] s = go.score();
				g.text(this.font, "B " + fmt(s[0]) + " • W " + fmt(s[1]), x, y, TEXT, false);
				y += 10;
			}
		} else if (type == SoloGameType.REVERSI) {
			String line = Component.translatable("parlorgames.solo.reversi_count",
					reversi.count(humanWhite ? ReversiGame.WHITE : ReversiGame.BLACK),
					reversi.count(humanWhite ? ReversiGame.BLACK : ReversiGame.WHITE)).getString();
			for (String l : wrap(line)) {
				g.text(this.font, l, x, y, TEXT, false);
				y += 10;
			}
		} else if (type == SoloGameType.MANCALA) {
			String line = Component.translatable("parlorgames.solo.mancala_stores",
					mancala.seeds(MancalaGame.NEAR_STORE), mancala.seeds(MancalaGame.FAR_STORE)).getString();
			for (String l : wrap(line)) {
				g.text(this.font, l, x, y, TEXT, false);
				y += 10;
			}
		} else if (gameOver()) {
			Component detail = type == SoloGameType.CHESS ? describeChessEnd() : Component.empty();
			for (String line : wrap(detail.getString())) {
				g.text(this.font, line, x, y, TEXT, false);
				y += 10;
			}
		}
		y += 4;
		for (String line : wrap(message.getString())) {
			g.text(this.font, line, x, y, messageColor, false);
			y += 10;
		}
	}

	private Component describeChessEnd() {
		return switch (chess.status()) {
			case STALEMATE -> Component.translatable("parlorgames.msg.stalemate");
			case DRAW_FIFTY_MOVES -> Component.translatable("parlorgames.msg.draw_fifty");
			case DRAW_REPETITION -> Component.translatable("parlorgames.msg.draw_repetition");
			case DRAW_MATERIAL -> Component.translatable("parlorgames.msg.draw_material");
			default -> Component.empty();
		};
	}

	private static String fmt(double v) {
		return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(v);
	}

	/** Word-wraps text to the panel width. */
	private List<String> wrap(String text) {
		List<String> lines = new ArrayList<>();
		if (text == null || text.isEmpty()) return lines;
		int max = PANEL_W - 16;
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String candidate = line.length() == 0 ? word : line + " " + word;
			if (this.font.width(candidate) > max && line.length() > 0) {
				lines.add(line.toString());
				line = new StringBuilder(word);
			} else {
				line = new StringBuilder(candidate);
			}
		}
		if (line.length() > 0) lines.add(line.toString());
		return lines;
	}
}
