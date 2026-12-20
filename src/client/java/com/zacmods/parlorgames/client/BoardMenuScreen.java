package com.zacmods.parlorgames.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import com.zacmods.parlorgames.BoardAction;
import com.zacmods.parlorgames.BoardKind;
import com.zacmods.parlorgames.SoloGameType;
import com.zacmods.parlorgames.client.solo.SoloGameScreen;
import com.zacmods.parlorgames.session.CheckersSession;
import com.zacmods.parlorgames.block.GameBoardBlockEntity;
import com.zacmods.parlorgames.go.GoGame;
import com.zacmods.parlorgames.network.BoardActionPayload;
import com.zacmods.parlorgames.session.BoardSession;
import com.zacmods.parlorgames.session.GoSession;

/** Opened with sneak + right-click on a board: start a new game, pass, resign or finish scoring. */
public class BoardMenuScreen extends Screen {
	private static final int BUTTON_WIDTH = 180;
	private static final int BUTTON_HEIGHT = 20;
	private static final int SPACING = 24;

	/** Not a server action: opens the 2D game against the computer. */
	private static final int PLAY_VS_COMPUTER = -1;

	private final BlockPos origin;
	private SoloGameType soloType = SoloGameType.CHESS;
	private Component statusLine = Component.empty();
	/** Action waiting for a second click to confirm, or 0. */
	private int pendingConfirm = 0;

	private record Entry(Component label, int action, boolean needsConfirm) {
	}

	public BoardMenuScreen(BlockPos origin) {
		super(Component.translatable("parlorgames.menu.title"));
		this.origin = origin;
	}

	@Override
	protected void init() {
		List<Entry> entries = new ArrayList<>();
		BoardKind kind = BoardKind.CHECKERBOARD;
		boolean started = true;
		if (this.minecraft.level != null && this.minecraft.level.getBlockEntity(origin) instanceof GameBoardBlockEntity board) {
			kind = board.kind();
			BoardSession session = board.session();
			statusLine = session.status();
			soloType = switch (session.typeId()) {
				case "checkers" -> SoloGameType.CHECKERS;
				case "reversi" -> SoloGameType.REVERSI;
				case "go" -> SoloGameType.GO;
				case "gomoku" -> SoloGameType.GOMOKU;
				case "mancala" -> SoloGameType.MANCALA;
				case "connect_four" -> SoloGameType.CONNECT_FOUR;
				default -> SoloGameType.CHESS;
			};
			if (session instanceof GoSession go) {
				switch (go.game().phase()) {
					case PLAYING -> {
						entries.add(new Entry(Component.translatable("parlorgames.menu.pass"), BoardAction.GO_PASS, false));
						entries.add(new Entry(Component.translatable("parlorgames.menu.resign_black"), BoardAction.GO_RESIGN_BLACK, true));
						entries.add(new Entry(Component.translatable("parlorgames.menu.resign_white"), BoardAction.GO_RESIGN_WHITE, true));
					}
					case SCORING -> {
						entries.add(new Entry(Component.translatable("parlorgames.menu.accept"), BoardAction.GO_ACCEPT, false));
						entries.add(new Entry(Component.translatable("parlorgames.menu.resume"), BoardAction.GO_RESUME, false));
					}
					default -> {
					}
				}
				started = go.game().phase() != GoGame.Phase.FINISHED;
			}
		}
		switch (kind) {
			case CHECKERBOARD -> {
				entries.add(new Entry(Component.translatable("parlorgames.menu.new_chess"), BoardAction.NEW_CHESS, true));
				entries.add(new Entry(Component.translatable("parlorgames.menu.new_checkers"), BoardAction.NEW_CHECKERS, true));
				entries.add(new Entry(Component.translatable("parlorgames.menu.new_reversi"), BoardAction.NEW_REVERSI, true));
			}
			case MANCALA, CONNECT_FOUR -> entries.add(new Entry(Component.translatable("parlorgames.menu.new_game"), BoardAction.NEW_GAME, true));
			default -> {
				entries.add(new Entry(Component.translatable("parlorgames.menu.new_go"), BoardAction.GO_NEW, started));
				entries.add(new Entry(Component.translatable("parlorgames.menu.new_gomoku"), BoardAction.NEW_GOMOKU, started));
			}
		}
		entries.add(new Entry(Component.translatable("parlorgames.menu.solo"), PLAY_VS_COMPUTER, false));

		// Chess boards also get the piece style: a setting for this player only, so it never closes the menu.
		boolean styleButton = kind == BoardKind.CHECKERBOARD;
		int total = entries.size() + 1 + (styleButton ? 1 : 0);
		int x = (this.width - BUTTON_WIDTH) / 2;
		int y = this.height / 2 - (total * SPACING) / 2 + 12;
		for (Entry e : entries) {
			this.addRenderableWidget(Button.builder(e.label(), button -> {
				if (e.needsConfirm() && pendingConfirm != e.action()) {
					pendingConfirm = e.action();
					button.setMessage(Component.translatable("parlorgames.menu.confirm", e.label()));
					return;
				}
				if (e.action() == PLAY_VS_COMPUTER) {
					SoloGameScreen.open(soloType.ordinal(), null);
					return;
				}
				ClientPacketDistributor.sendToServer(new BoardActionPayload(origin, e.action()));
				this.onClose();
			}).bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());
			y += SPACING;
		}
		if (styleButton) {
			this.addRenderableWidget(Button.builder(styleLabel(), button -> {
				PieceStyle.set(PieceStyle.get().next());
				button.setMessage(styleLabel());
			}).bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());
			y += SPACING;
		}
		this.addRenderableWidget(Button.builder(Component.translatable("parlorgames.menu.close"), button -> this.onClose())
				.bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());
	}

	private static Component styleLabel() {
		return Component.translatable("parlorgames.menu.piece_style", PieceStyle.get().label());
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(null);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		String title = this.title.getString();
		String status = statusLine.getString();
		int top = this.height / 2 - 90;
		graphics.text(this.font, title, (this.width - this.font.width(title)) / 2, top, 0xFFFFFFFF, true);
		graphics.text(this.font, status, (this.width - this.font.width(status)) / 2, top + 14, 0xFFCCCCCC, true);
	}
}
