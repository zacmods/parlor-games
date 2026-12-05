package com.zacmods.parlorgames.block;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

import com.zacmods.parlorgames.BoardGeometry;
import com.zacmods.parlorgames.BoardKind;
import com.zacmods.parlorgames.ModBlocks;
import com.zacmods.parlorgames.ModComponents;
import com.zacmods.parlorgames.wood.BoardWoods;

/**
 * The origin block of a board (the placer's near-left corner). This is the block the item places;
 * it places the other parts and stores the game.
 */
public class GameBoardBlock extends AbstractBoardBlock {
	private final BoardKind kind;

	public GameBoardBlock(BoardKind kind, Properties properties) {
		super(properties);
		this.kind = kind;
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
	}

	public BoardKind kind() {
		return kind;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	@Nullable
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		Direction facing = ctx.getHorizontalDirection();
		BlockPos pos = ctx.getClickedPos();
		Level level = ctx.getLevel();
		for (int part = 1; part < kind.partCount(); part++) {
			BlockPos p = BoardGeometry.partPos(pos, facing, kind, part);
			if (!level.getBlockState(p).canBeReplaced(ctx)) {
				return null;
			}
		}
		return defaultBlockState().setValue(FACING, facing);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack itemStack) {
		super.setPlacedBy(level, pos, state, by, itemStack);
		if (level.isClientSide()) return;
		BoardWoods woods = itemStack.get(ModComponents.WOODS);
		if (woods != null && level.getBlockEntity(pos) instanceof GameBoardBlockEntity board) {
			board.setWoods(woods);
		}
		Direction facing = state.getValue(FACING);
		for (int part = 1; part < kind.partCount(); part++) {
			BlockState partState = ModBlocks.BOARD_PART.defaultBlockState()
					.setValue(FACING, facing)
					.setValue(BoardPartBlock.KIND, kind.id)
					.setValue(BoardPartBlock.PART, part);
			level.setBlock(BoardGeometry.partPos(pos, facing, kind, part), partState, Block.UPDATE_ALL);
		}
	}

	@Override
	@Nullable
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.GAME_BOARD_ENTITY, GameBoardBlockEntity::serverTick);
	}

	/** If any part has gone missing (explosion, commands), tidy up and drop the board once. */
	static void checkIntegrity(Level level, BlockPos origin, BlockState originState) {
		if (!(originState.getBlock() instanceof GameBoardBlock board)) return;
		BoardKind kind = board.kind;
		Direction facing = originState.getValue(FACING);
		BoardGeometry geo = new BoardGeometry(origin, facing, kind);
		boolean intact = true;
		for (int part = 1; part < kind.partCount(); part++) {
			BlockState s = level.getBlockState(geo.partPos(part));
			if (!(s.getBlock() instanceof BoardPartBlock) || s.getValue(FACING) != facing
					|| s.getValue(BoardPartBlock.KIND) != kind.id || s.getValue(BoardPartBlock.PART) != part) {
				intact = false;
			}
		}
		if (intact) return;
		for (int part = 1; part < kind.partCount(); part++) {
			BlockPos p = geo.partPos(part);
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof BoardPartBlock && s.getValue(FACING) == facing && s.getValue(BoardPartBlock.KIND) == kind.id) {
				removeSilently(level, p);
			}
		}
		ItemStack drop = AbstractBoardBlock.boardItem(level, origin, kind);
		removeSilently(level, origin);
		Block.popResource(level, origin, drop);
	}
}
