package com.zacmods.parlorgames.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;

import com.zacmods.parlorgames.BoardAction;
import com.zacmods.parlorgames.BoardGeometry;
import com.zacmods.parlorgames.BoardKind;
import com.zacmods.parlorgames.ModBlocks;
import com.zacmods.parlorgames.session.BoardSession;
import com.zacmods.parlorgames.session.ChessSession;
import com.zacmods.parlorgames.session.CheckersSession;
import com.zacmods.parlorgames.session.ConnectFourSession;
import com.zacmods.parlorgames.session.GoSession;
import com.zacmods.parlorgames.session.GomokuSession;
import com.zacmods.parlorgames.session.MancalaSession;
import com.zacmods.parlorgames.session.ReversiSession;
import com.zacmods.parlorgames.session.SessionHost;
import com.zacmods.parlorgames.wood.BoardWoods;

/**
 * Every block of a board has one of these so each part can render itself.
 * Only the origin block's instance holds the game; the others point at it.
 */
public class GameBoardBlockEntity extends BlockEntity implements SessionHost {
	private BoardSession session;
	private BoardWoods woods;

	public GameBoardBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.GAME_BOARD_ENTITY, pos, state);
	}

	public boolean isOrigin() {
		return getBlockState().getBlock() instanceof GameBoardBlock;
	}

	public BoardKind kind() {
		return AbstractBoardBlock.kindOf(getBlockState());
	}

	public BoardGeometry geometry() {
		return AbstractBoardBlock.geometryFor(getBlockState(), worldPosition);
	}

	/** The wood(s) the board was crafted from (origin only). */
	public BoardWoods woods() {
		if (woods != null) return woods;
		return kind() == BoardKind.CHECKERBOARD ? BoardWoods.DEFAULT_TWO : BoardWoods.DEFAULT_ONE;
	}

	public void setWoods(BoardWoods newWoods) {
		woods = newWoods;
		sync();
	}

	/** The game on this board (origin only). Created on first use. */
	public BoardSession session() {
		if (session == null) session = defaultSession();
		if (session instanceof ConnectFourSession c4) c4.setDyes(woods().dyes());
		return session;
	}

	private BoardSession defaultSession() {
		BoardKind kind = kind();
		return switch (kind) {
			case CHECKERBOARD -> new ChessSession();
			case MANCALA -> new MancalaSession();
			case CONNECT_FOUR -> new ConnectFourSession();
			default -> new GoSession(kind.cols);
		};
	}

	// ---------------------------------------------------------------- server-side interaction

	public void click(Player player, int cell) {
		session().click(player, cell, this);
	}

	public void handleAction(Player player, int action) {
		BoardKind kind = kind();
		switch (kind) {
			case CHECKERBOARD -> {
				if (action == BoardAction.NEW_CHESS) {
					session = new ChessSession();
					startedNewGame("parlorgames.msg.new_chess");
				} else if (action == BoardAction.NEW_CHECKERS) {
					session = new CheckersSession();
					startedNewGame("parlorgames.msg.new_checkers");
				} else if (action == BoardAction.NEW_REVERSI) {
					session = new ReversiSession();
					startedNewGame("parlorgames.msg.new_reversi");
				}
				return;
			}
			case MANCALA -> {
				if (action == BoardAction.NEW_GAME) {
					session = new MancalaSession();
					startedNewGame("parlorgames.msg.new_mancala");
				}
				return;
			}
			case CONNECT_FOUR -> {
				if (action == BoardAction.NEW_GAME) {
					session = new ConnectFourSession();
					startedNewGame("parlorgames.msg.new_c4");
				}
				return;
			}
			default -> {
			}
		}
		// Go boards: Go or Five in a Row.
		if (action == BoardAction.GO_NEW) {
			session = new GoSession(kind.cols);
			startedNewGame("parlorgames.msg.new_go");
			return;
		}
		if (action == BoardAction.NEW_GOMOKU) {
			session = new GomokuSession(kind.cols);
			startedNewGame("parlorgames.msg.new_gomoku");
			return;
		}
		if (!(session() instanceof GoSession go)) return;
		switch (action) {
			case BoardAction.GO_PASS -> go.pass(this);
			case BoardAction.GO_RESIGN_BLACK -> go.resign(true, this);
			case BoardAction.GO_RESIGN_WHITE -> go.resign(false, this);
			case BoardAction.GO_ACCEPT -> go.accept(this);
			case BoardAction.GO_RESUME -> go.resume(this);
			default -> {
			}
		}
	}

	private void startedNewGame(String messageKey) {
		sound(SoundEvents.WOOD.placeSound().orElseThrow().value(), 0.8f, 0.8f);
		broadcast(Component.translatable(messageKey));
		sync();
	}

	// ---------------------------------------------------------------- SessionHost

	@Override
	public void sound(SoundEvent sound, float volume, float pitch) {
		if (level != null) level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
	}

	@Override
	public void broadcast(Component message) {
		if (level instanceof ServerLevel serverLevel) {
			for (Player p : PlayerLookup.around(serverLevel, Vec3.atCenterOf(worldPosition), 12.0)) {
				p.sendOverlayMessage(message);
			}
		}
	}

	@Override
	public void sync() {
		setChanged();
		if (level != null) {
			BlockState state = getBlockState();
			level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
		}
	}

	// ---------------------------------------------------------------- integrity check (server tick)

	public static void serverTick(Level level, BlockPos pos, BlockState state, GameBoardBlockEntity be) {
		if (level.getGameTime() % 20 != 0) return;
		GameBoardBlock.checkIntegrity(level, pos, state);
	}

	// ---------------------------------------------------------------- saving and syncing

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!isOrigin()) return;
		BoardSession s = session();
		output.putString("game_type", s.typeId());
		if (woods != null) output.putString("woods", woods.save());
		output.putString("game", s.save());
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		String savedWoods = input.getStringOr("woods", "");
		woods = savedWoods.isEmpty() ? null : BoardWoods.load(savedWoods, null);
		String type = input.getStringOr("game_type", "");
		String data = input.getStringOr("game", "");
		BoardKind kind = kind();
		session = type.isEmpty() ? null : switch (type) {
			case "checkers" -> kind == BoardKind.CHECKERBOARD ? CheckersSession.load(data) : null;
			case "reversi" -> kind == BoardKind.CHECKERBOARD ? ReversiSession.load(data) : null;
			case "chess" -> kind == BoardKind.CHECKERBOARD ? ChessSession.load(data) : null;
			case "go" -> kind.isGo() ? GoSession.load(data, kind.cols) : null;
			case "gomoku" -> kind.isGo() ? GomokuSession.load(data, kind.cols) : null;
			case "mancala" -> kind == BoardKind.MANCALA ? MancalaSession.load(data) : null;
			case "connect_four" -> kind == BoardKind.CONNECT_FOUR ? ConnectFourSession.load(data) : null;
			default -> null;
		};
	}

	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
