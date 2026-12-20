package com.zacmods.parlorgames.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.zacmods.parlorgames.ModComponents;
import com.zacmods.parlorgames.ParlorGames;
import com.zacmods.parlorgames.wood.BoardWoods;
import com.zacmods.parlorgames.SoloGameType;

/**
 * A one-block game set. Right-clicking it opens a 2D board to play against the computer, and the
 * set shows that game's position. The near side faces whoever placed it.
 */
public class MiniSetBlock extends BaseEntityBlock {
	/** Required before 26.3. The blocks have no data-driven variants, so the codec just returns this block. */
	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return MapCodec.unit(this);
	}

	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 1.0, 16.0);
	/** Mini Mancala: a narrow board running left to right. */
	private static final VoxelShape MANCALA_NS = Block.box(0.0, 0.0, 4.0, 16.0, 2.0, 12.0);
	private static final VoxelShape MANCALA_EW = Block.box(4.0, 0.0, 0.0, 12.0, 2.0, 16.0);
	/** Mini Four in a Row: an upright frame on a foot. */
	private static final VoxelShape C4_NS = Shapes.or(Block.box(0.0, 0.0, 5.0, 16.0, 1.0, 11.0), Block.box(1.0, 1.0, 7.0, 15.0, 14.0, 9.0));
	private static final VoxelShape C4_EW = Shapes.or(Block.box(5.0, 0.0, 0.0, 11.0, 1.0, 16.0), Block.box(7.0, 1.0, 1.0, 9.0, 14.0, 15.0));

	private final SoloGameType game;

	public MiniSetBlock(SoloGameType game, Properties properties) {
		super(properties);
		this.game = game;
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
	}

	public SoloGameType game() {
		return game;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new MiniSetBlockEntity(pos, state);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @org.jspecify.annotations.Nullable LivingEntity by, ItemStack itemStack) {
		super.setPlacedBy(level, pos, state, by, itemStack);
		BoardWoods woods = itemStack.get(ModComponents.WOODS);
		if (!level.isClientSide() && woods != null && level.getBlockEntity(pos) instanceof MiniSetBlockEntity mini) {
			mini.setWoods(woods);
		}
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && !player.isCreative()) {
			// Mini sets have no loot table: drop the item here so it keeps its woods.
			ItemStack drop = new ItemStack(this);
			if (level.getBlockEntity(pos) instanceof MiniSetBlockEntity mini) drop.set(ModComponents.WOODS, mini.woods());
			Block.popResource(level, pos, drop);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		Direction facing = state.getValue(FACING);
		boolean ns = facing == Direction.NORTH || facing == Direction.SOUTH;
		return switch (game) {
			case MANCALA -> ns ? MANCALA_NS : MANCALA_EW;
			case CONNECT_FOUR -> ns ? C4_NS : C4_EW;
			default -> SHAPE;
		};
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) {
			ParlorGames.soloOpener.open(game.ordinal(), pos);
		}
		return InteractionResult.SUCCESS;
	}
}
