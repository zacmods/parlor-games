package com.zacmods.parlorgames.block;

import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.zacmods.parlorgames.ModBlocks;
import com.zacmods.parlorgames.SoloData;
import com.zacmods.parlorgames.SoloGameType;
import com.zacmods.parlorgames.checkers.CheckersGame;
import com.zacmods.parlorgames.chess.ChessGame;
import com.zacmods.parlorgames.connectfour.ConnectFourGame;
import com.zacmods.parlorgames.go.GoGame;
import com.zacmods.parlorgames.gomoku.GomokuGame;
import com.zacmods.parlorgames.mancala.MancalaGame;
import com.zacmods.parlorgames.reversi.ReversiGame;
import com.zacmods.parlorgames.wood.BoardWoods;

/** Holds the game against the computer played on a mini set, so the block can show the position. */
public class MiniSetBlockEntity extends BlockEntity {
	/** Longest save string accepted from a client. */
	public static final int MAX_DATA = 30000;

	private String data = "";
	private BoardWoods woods;
	private ChessGame chess;
	private CheckersGame checkers;
	private GoGame go;
	private ReversiGame reversi;
	private GomokuGame gomoku;
	private MancalaGame mancala;
	private ConnectFourGame c4;

	public MiniSetBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.MINI_SET_ENTITY, pos, state);
		refresh();
	}

	public SoloGameType gameType() {
		return getBlockState().getBlock() instanceof MiniSetBlock mini ? mini.game() : SoloGameType.CHESS;
	}

	public BoardWoods woods() {
		if (woods != null) return woods;
		return switch (gameType()) {
			case CHESS, CHECKERS, REVERSI -> BoardWoods.DEFAULT_TWO;
			default -> BoardWoods.DEFAULT_ONE;
		};
	}

	public void setWoods(BoardWoods newWoods) {
		woods = newWoods;
		setChanged();
		if (level != null) {
			BlockState state = getBlockState();
			level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
		}
	}

	public String data() {
		return data;
	}

	public ChessGame chess() {
		return chess;
	}

	public CheckersGame checkers() {
		return checkers;
	}

	public GoGame go() {
		return go;
	}

	public ReversiGame reversi() {
		return reversi;
	}

	public GomokuGame gomoku() {
		return gomoku;
	}

	public MancalaGame mancala() {
		return mancala;
	}

	public ConnectFourGame connectFour() {
		return c4;
	}

	private void refresh() {
		Map<String, String> map = SoloData.parse(data);
		chess = ChessGame.deserialize(map.getOrDefault("chess.game", ""));
		checkers = CheckersGame.deserialize(map.getOrDefault("checkers.game", ""));
		int size = SoloData.goSize(map);
		go = GoGame.deserialize(map.getOrDefault("go.game." + size, ""), size);
		reversi = ReversiGame.deserialize(map.getOrDefault("reversi.game", ""));
		int gSize = SoloData.size(map, "gomoku.size", 13);
		gomoku = GomokuGame.deserialize(map.getOrDefault("gomoku.game." + gSize, ""), gSize);
		mancala = MancalaGame.deserialize(map.getOrDefault("mancala.game", ""));
		c4 = ConnectFourGame.deserialize(map.getOrDefault("c4.game", ""));
	}

	/** Server: stores a new save from the player and sends it to everyone nearby. */
	public void setData(String newData) {
		data = newData == null ? "" : newData;
		refresh();
		setChanged();
		if (level != null) {
			BlockState state = getBlockState();
			level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
		}
	}

	/** Client: shows a new position straight away, before the server echoes it back. */
	public void setDataLocally(String newData) {
		data = newData == null ? "" : newData;
		refresh();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putString("solo", data);
		if (woods != null) output.putString("woods", woods.save());
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		data = input.getStringOr("solo", "");
		String savedWoods = input.getStringOr("woods", "");
		woods = savedWoods.isEmpty() ? null : BoardWoods.load(savedWoods, null);
		refresh();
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
