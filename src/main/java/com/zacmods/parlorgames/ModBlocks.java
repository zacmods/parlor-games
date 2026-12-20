package com.zacmods.parlorgames;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.references.BlockItemId;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import com.zacmods.parlorgames.block.BoardPartBlock;
import com.zacmods.parlorgames.block.GameBoardBlock;
import com.zacmods.parlorgames.block.GameBoardBlockEntity;
import com.zacmods.parlorgames.block.MiniSetBlock;
import com.zacmods.parlorgames.block.MiniSetBlockEntity;
import com.zacmods.parlorgames.item.GameBlockItem;

public final class ModBlocks {
	public static Block CHESS_BOARD;
	public static Block GO_BOARD_9;
	public static Block GO_BOARD_13;
	public static Block GO_BOARD_19;
	public static Block MANCALA_BOARD;
	public static Block CONNECT_FOUR;

	public static Block BOARD_PART;

	public static Block MINI_CHESS_SET;
	public static Block MINI_CHECKERS_SET;
	public static Block MINI_GO_SET;
	public static Block MINI_REVERSI_SET;
	public static Block MINI_GOMOKU_SET;
	public static Block MINI_MANCALA_SET;
	public static Block MINI_CONNECT_FOUR_SET;

	public static BlockEntityType<GameBoardBlockEntity> GAME_BOARD_ENTITY;
	public static BlockEntityType<MiniSetBlockEntity> MINI_SET_ENTITY;

	/** Block items waiting for the item RegisterEvent, which NeoForge fires after the block one. */
	private static final List<PendingItem> PENDING_ITEMS = new ArrayList<>();

	private record PendingItem(Block block, BlockItemId ids, Supplier<Item> instructions) {
	}

	private ModBlocks() {
	}

	private static BlockBehaviour.Properties boardProperties() {
		// Blast-proof: an explosion can't wreck a game (or lose the woods it was made from).
		return BlockBehaviour.Properties.of().strength(1.0F).explosionResistance(1200.0F).sound(BlockSoundSets.WOOD).noOcclusion();
	}

	private static BlockBehaviour.Properties miniProperties() {
		return BlockBehaviour.Properties.of().strength(0.5F).explosionResistance(1200.0F).sound(BlockSoundSets.WOOD).noOcclusion();
	}

	/** The block (and item) that places a board of the given kind. */
	public static Block boardFor(BoardKind kind) {
		return switch (kind) {
			case CHECKERBOARD -> CHESS_BOARD;
			case GO_9 -> GO_BOARD_9;
			case GO_13 -> GO_BOARD_13;
			case GO_19 -> GO_BOARD_19;
			case MANCALA -> MANCALA_BOARD;
			case CONNECT_FOUR -> CONNECT_FOUR;
		};
	}

	private static Block registerBlockOnly(RegisterEvent.RegisterHelper<Block> helper, String name,
			Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ParlorGames.id(name));
		Block block = factory.apply(properties.setId(key));
		helper.register(key, block);
		return block;
	}

	private static Block registerWithItem(RegisterEvent.RegisterHelper<Block> helper, String name,
			Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, Supplier<Item> instructions) {
		Identifier id = ParlorGames.id(name);
		BlockItemId ids = BlockItemId.create(id, id);
		Block block = factory.apply(properties.setId(ids.block()));
		helper.register(ids.block(), block);
		PENDING_ITEMS.add(new PendingItem(block, ids, instructions));
		return block;
	}

	/** Called from the block RegisterEvent; the block fields are set here. */
	static void registerBlocks(RegisterEvent.RegisterHelper<Block> helper) {
		CHESS_BOARD = registerWithItem(helper, "chess_board", props -> new GameBoardBlock(BoardKind.CHECKERBOARD, props), boardProperties(), () -> ModItems.CHESS_BOARD_INSTRUCTIONS);
		GO_BOARD_9 = registerWithItem(helper, "go_board_9", props -> new GameBoardBlock(BoardKind.GO_9, props), boardProperties(), () -> ModItems.GO_BOARD_INSTRUCTIONS);
		GO_BOARD_13 = registerWithItem(helper, "go_board_13", props -> new GameBoardBlock(BoardKind.GO_13, props), boardProperties(), () -> ModItems.GO_BOARD_INSTRUCTIONS);
		GO_BOARD_19 = registerWithItem(helper, "go_board_19", props -> new GameBoardBlock(BoardKind.GO_19, props), boardProperties(), () -> ModItems.GO_BOARD_INSTRUCTIONS);
		MANCALA_BOARD = registerWithItem(helper, "mancala_board", props -> new GameBoardBlock(BoardKind.MANCALA, props), boardProperties(), () -> ModItems.MANCALA_INSTRUCTIONS);
		CONNECT_FOUR = registerWithItem(helper, "connect_four", props -> new GameBoardBlock(BoardKind.CONNECT_FOUR, props), boardProperties(), () -> ModItems.CONNECT_FOUR_INSTRUCTIONS);
		BOARD_PART = registerBlockOnly(helper, "board_part", BoardPartBlock::new, boardProperties());
		MINI_CHESS_SET = registerWithItem(helper, "mini_chess_set", props -> new MiniSetBlock(SoloGameType.CHESS, props), miniProperties(), () -> ModItems.MINI_CHESS_INSTRUCTIONS);
		MINI_CHECKERS_SET = registerWithItem(helper, "mini_checkers_set", props -> new MiniSetBlock(SoloGameType.CHECKERS, props), miniProperties(), () -> ModItems.MINI_CHECKERS_INSTRUCTIONS);
		MINI_GO_SET = registerWithItem(helper, "mini_go_set", props -> new MiniSetBlock(SoloGameType.GO, props), miniProperties(), () -> ModItems.MINI_GO_INSTRUCTIONS);
		MINI_REVERSI_SET = registerWithItem(helper, "mini_reversi_set", props -> new MiniSetBlock(SoloGameType.REVERSI, props), miniProperties(), () -> ModItems.MINI_REVERSI_INSTRUCTIONS);
		MINI_GOMOKU_SET = registerWithItem(helper, "mini_gomoku_set", props -> new MiniSetBlock(SoloGameType.GOMOKU, props), miniProperties(), () -> ModItems.MINI_GOMOKU_INSTRUCTIONS);
		MINI_MANCALA_SET = registerWithItem(helper, "mini_mancala_set", props -> new MiniSetBlock(SoloGameType.MANCALA, props), miniProperties(), () -> ModItems.MINI_MANCALA_INSTRUCTIONS);
		MINI_CONNECT_FOUR_SET = registerWithItem(helper, "mini_connect_four_set", props -> new MiniSetBlock(SoloGameType.CONNECT_FOUR, props), miniProperties(), () -> ModItems.MINI_CONNECT_FOUR_INSTRUCTIONS);
	}

	/** Called from the item RegisterEvent: the item for each game block. */
	static void registerItems(RegisterEvent.RegisterHelper<Item> helper) {
		for (PendingItem pending : PENDING_ITEMS) {
			BlockItem item = new GameBlockItem(pending.block(), new Item.Properties().useBlockDescriptionPrefix().setId(pending.ids().item()),
					pending.instructions());
			helper.register(pending.ids().item(), item);
		}
		PENDING_ITEMS.clear();
	}

	/** Called from the block entity type RegisterEvent. */
	static void registerBlockEntities(RegisterEvent.RegisterHelper<BlockEntityType<?>> helper) {
		GAME_BOARD_ENTITY = new BlockEntityType<>(GameBoardBlockEntity::new,
				Set.of(CHESS_BOARD, GO_BOARD_9, GO_BOARD_13, GO_BOARD_19, MANCALA_BOARD, CONNECT_FOUR, BOARD_PART));
		helper.register(ParlorGames.id("game_board"), GAME_BOARD_ENTITY);
		MINI_SET_ENTITY = new BlockEntityType<>(MiniSetBlockEntity::new,
				Set.of(MINI_CHESS_SET, MINI_CHECKERS_SET, MINI_GO_SET, MINI_REVERSI_SET, MINI_GOMOKU_SET, MINI_MANCALA_SET,
						MINI_CONNECT_FOUR_SET));
		helper.register(ParlorGames.id("mini_set"), MINI_SET_ENTITY);
	}

	/** Every game and booklet goes in the Functional Blocks creative tab. */
	public static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() != CreativeModeTabs.FUNCTIONAL_BLOCKS) return;
		event.accept(CHESS_BOARD.asItem());
		event.accept(GO_BOARD_9.asItem());
		event.accept(GO_BOARD_13.asItem());
		event.accept(GO_BOARD_19.asItem());
		event.accept(MANCALA_BOARD.asItem());
		event.accept(CONNECT_FOUR.asItem());
		event.accept(MINI_CHESS_SET.asItem());
		event.accept(MINI_CHECKERS_SET.asItem());
		event.accept(MINI_GO_SET.asItem());
		event.accept(MINI_REVERSI_SET.asItem());
		event.accept(MINI_GOMOKU_SET.asItem());
		event.accept(MINI_MANCALA_SET.asItem());
		event.accept(MINI_CONNECT_FOUR_SET.asItem());
		event.accept(ModItems.PARLOR_GAMES_GUIDE);
		event.accept(ModItems.CHESS_BOARD_INSTRUCTIONS);
		event.accept(ModItems.GO_BOARD_INSTRUCTIONS);
		event.accept(ModItems.MINI_CHESS_INSTRUCTIONS);
		event.accept(ModItems.MINI_CHECKERS_INSTRUCTIONS);
		event.accept(ModItems.MINI_GO_INSTRUCTIONS);
		event.accept(ModItems.MANCALA_INSTRUCTIONS);
		event.accept(ModItems.CONNECT_FOUR_INSTRUCTIONS);
		event.accept(ModItems.MINI_REVERSI_INSTRUCTIONS);
		event.accept(ModItems.MINI_GOMOKU_INSTRUCTIONS);
		event.accept(ModItems.MINI_MANCALA_INSTRUCTIONS);
		event.accept(ModItems.MINI_CONNECT_FOUR_INSTRUCTIONS);
	}
}
