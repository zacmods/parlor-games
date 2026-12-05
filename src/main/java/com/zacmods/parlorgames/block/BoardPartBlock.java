package com.zacmods.parlorgames.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Any non-origin block of any board. Has no item and drops nothing itself. */
public class BoardPartBlock extends AbstractBoardBlock {
	/** {@link com.zacmods.parlorgames.BoardKind#id} of the board this belongs to. */
	public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 5);
	/** Position in the board: right + blocks * forward (1..15). */
	public static final IntegerProperty PART = IntegerProperty.create("part", 1, 15);

	public BoardPartBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(KIND, 0).setValue(PART, 1));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, KIND, PART);
	}
}
