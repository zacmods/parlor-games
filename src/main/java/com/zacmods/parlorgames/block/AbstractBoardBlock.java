package com.zacmods.parlorgames.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.zacmods.parlorgames.BoardGeometry;
import com.zacmods.parlorgames.BoardKind;
import com.zacmods.parlorgames.ModBlocks;
import com.zacmods.parlorgames.ModComponents;
import com.zacmods.parlorgames.ParlorGames;

/** Shared behaviour of all the blocks that make up a game board. */
public abstract class AbstractBoardBlock extends BaseEntityBlock {
	/** Required before 26.3. The blocks have no data-driven variants, so the codec just returns this block. */
	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return MapCodec.unit(this);
	}

	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	private static final VoxelShape FLAT = Block.box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0);
	private static final VoxelShape MANCALA = Block.box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0);
	/** Standing frames: thin along the facing direction. */
	private static final VoxelShape FRAME_NS = Block.box(0.0, 0.0, 6.0, 16.0, 16.0, 10.0);
	private static final VoxelShape FRAME_EW = Block.box(6.0, 0.0, 0.0, 10.0, 16.0, 16.0);
	/** Notify neighbours and clients but never drop items: used when removing the rest of a board (same as beds). */
	private static final int SILENT_REMOVE_FLAGS = 1 | 2 | 32;
	/** How far the player's own ray is traced when working out which cell was clicked. */
	public static final double PICK_REACH = 8.0;

	protected AbstractBoardBlock(Properties properties) {
		super(properties);
	}

	public static BoardKind kindOf(BlockState state) {
		if (state.getBlock() instanceof GameBoardBlock origin) return origin.kind();
		if (state.getBlock() instanceof BoardPartBlock) return BoardKind.byId(state.getValue(BoardPartBlock.KIND));
		return BoardKind.CHECKERBOARD;
	}

	public static int partOf(BlockState state) {
		return state.getBlock() instanceof BoardPartBlock ? state.getValue(BoardPartBlock.PART) : 0;
	}

	/** The geometry of the board this block belongs to. */
	public static BoardGeometry geometryFor(BlockState state, BlockPos pos) {
		Direction facing = state.getValue(FACING);
		BoardKind kind = kindOf(state);
		BlockPos origin = BoardGeometry.originFromPart(pos, facing, kind, partOf(state));
		return new BoardGeometry(origin, facing, kind);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new GameBoardBlockEntity(pos, state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		BoardKind kind = kindOf(state);
		if (kind.vertical) {
			Direction facing = state.getValue(FACING);
			return facing == Direction.NORTH || facing == Direction.SOUTH ? FRAME_NS : FRAME_EW;
		}
		return kind == BoardKind.MANCALA ? MANCALA : FLAT;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		BoardGeometry geo = geometryFor(state, pos);

		if (player.isShiftKeyDown()) {
			// Sneak + right-click with an empty hand opens the game menu on the client.
			if (level.isClientSide()) ParlorGames.menuOpener.open(geo.origin);
			return InteractionResult.SUCCESS;
		}

		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}

		if (!(level.getBlockEntity(geo.origin) instanceof GameBoardBlockEntity board) || !board.isOrigin()) {
			// A leftover piece of a board whose main block is gone.
			level.removeBlock(pos, false);
			return InteractionResult.SUCCESS;
		}

		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0F);
		int cell = geo.pick(eye, look, PICK_REACH, board.session().pieceHalfWidthPx(), board.session()::heightAt);
		if (cell < 0 && !geo.kind.vertical) {
			Vec3 at = hit.getLocation();
			cell = geo.cellAt(at.x, at.z);
		}
		if (cell >= 0) {
			board.click(player, cell);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide()) {
			BoardGeometry geo = geometryFor(state, pos);
			// Boards have no loot table: the item (with its woods) is dropped here, once.
			ItemStack drop = boardItem(level, geo.origin, kindOf(state));
			for (int part = 0; part < geo.kind.partCount(); part++) {
				BlockPos p = geo.partPos(part);
				if (!p.equals(pos) && belongsTo(level.getBlockState(p), geo)) {
					removeSilently(level, p);
				}
			}
			if (!player.isCreative()) {
				Block.popResource(level, pos, drop);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** The board's item, remembering the woods it was made from. */
	static ItemStack boardItem(Level level, BlockPos origin, BoardKind kind) {
		ItemStack stack = new ItemStack(ModBlocks.boardFor(kind));
		if (level.getBlockEntity(origin) instanceof GameBoardBlockEntity board && board.isOrigin()) {
			stack.set(ModComponents.WOODS, board.woods());
		}
		return stack;
	}

	/** Whether a block state is part of the given board. */
	static boolean belongsTo(BlockState state, BoardGeometry geo) {
		return state.getBlock() instanceof AbstractBoardBlock && state.getValue(FACING) == geo.forward
				&& kindOf(state) == geo.kind;
	}

	static void removeSilently(Level level, BlockPos pos) {
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), SILENT_REMOVE_FLAGS);
	}
}
