package com.zacmods.parlorgames;

import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;

import com.zacmods.parlorgames.block.BoardPartBlock;
import com.zacmods.parlorgames.block.GameBoardBlock;
import com.zacmods.parlorgames.block.GameBoardBlockEntity;
import com.zacmods.parlorgames.block.MiniSetBlock;
import com.zacmods.parlorgames.block.MiniSetBlockEntity;
import com.zacmods.parlorgames.item.GameBlockItem;

public final class ModBlocks {
	public static final Block CHESS_BOARD = registerWithItem("chess_board",
			props -> new GameBoardBlock(BoardKind.CHECKERBOARD, props), boardProperties(), () -> ModItems.CHESS_BOARD_INSTRUCTIONS);
	public static final Block GO_BOARD_9 = registerWithItem("go_board_9",
			props -> new GameBoardBlock(BoardKind.GO_9, props), boardProperties(), () -> ModItems.GO_BOARD_INSTRUCTIONS);
	public static final Block GO_BOARD_13 = registerWithItem("go_board_13",
			props -> new GameBoardBlock(BoardKind.GO_13, props), boardProperties(), () -> ModItems.GO_BOARD_INSTRUCTIONS);
	public static final Block GO_BOARD_19 = registerWithItem("go_board_19",
			props -> new GameBoardBlock(BoardKind.GO_19, props), boardProperties(), () -> ModItems.GO_BOARD_INSTRUCTIONS);
	public static final Block MANCALA_BOARD = registerWithItem("mancala_board",
			props -> new GameBoardBlock(BoardKind.MANCALA, props), boardProperties(), () -> ModItems.MANCALA_INSTRUCTIONS);
	public static final Block CONNECT_FOUR = registerWithItem("connect_four",
			props -> new GameBoardBlock(BoardKind.CONNECT_FOUR, props), boardProperties(), () -> ModItems.CONNECT_FOUR_INSTRUCTIONS);

	public static final Block BOARD_PART = registerBlockOnly("board_part", BoardPartBlock::new, boardProperties());

	public static final Block MINI_CHESS_SET = registerWithItem("mini_chess_set",
			props -> new MiniSetBlock(SoloGameType.CHESS, props), miniProperties(), () -> ModItems.MINI_CHESS_INSTRUCTIONS);
	public static final Block MINI_CHECKERS_SET = registerWithItem("mini_checkers_set",
			props -> new MiniSetBlock(SoloGameType.CHECKERS, props), miniProperties(), () -> ModItems.MINI_CHECKERS_INSTRUCTIONS);
	public static final Block MINI_GO_SET = registerWithItem("mini_go_set",
			props -> new MiniSetBlock(SoloGameType.GO, props), miniProperties(), () -> ModItems.MINI_GO_INSTRUCTIONS);
	public static final Block MINI_REVERSI_SET = registerWithItem("mini_reversi_set",
			props -> new MiniSetBlock(SoloGameType.REVERSI, props), miniProperties(), () -> ModItems.MINI_REVERSI_INSTRUCTIONS);
	public static final Block MINI_GOMOKU_SET = registerWithItem("mini_gomoku_set",
			props -> new MiniSetBlock(SoloGameType.GOMOKU, props), miniProperties(), () -> ModItems.MINI_GOMOKU_INSTRUCTIONS);
	public static final Block MINI_MANCALA_SET = registerWithItem("mini_mancala_set",
			props -> new MiniSetBlock(SoloGameType.MANCALA, props), miniProperties(), () -> ModItems.MINI_MANCALA_INSTRUCTIONS);
	public static final Block MINI_CONNECT_FOUR_SET = registerWithItem("mini_connect_four_set",
			props -> new MiniSetBlock(SoloGameType.CONNECT_FOUR, props), miniProperties(), () -> ModItems.MINI_CONNECT_FOUR_INSTRUCTIONS);

	public static final BlockEntityType<GameBoardBlockEntity> GAME_BOARD_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			ParlorGames.id("game_board"),
			FabricBlockEntityTypeBuilder.<GameBoardBlockEntity>create(GameBoardBlockEntity::new,
					CHESS_BOARD, GO_BOARD_9, GO_BOARD_13, GO_BOARD_19, MANCALA_BOARD, CONNECT_FOUR, BOARD_PART).build());

	public static final BlockEntityType<MiniSetBlockEntity> MINI_SET_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			ParlorGames.id("mini_set"),
			FabricBlockEntityTypeBuilder.<MiniSetBlockEntity>create(MiniSetBlockEntity::new,
					MINI_CHESS_SET, MINI_CHECKERS_SET, MINI_GO_SET, MINI_REVERSI_SET, MINI_GOMOKU_SET, MINI_MANCALA_SET,
					MINI_CONNECT_FOUR_SET).build());

	private ModBlocks() {
	}

	private static BlockBehaviour.Properties boardProperties() {
		// Blast-proof: an explosion can't wreck a game (or lose the woods it was made from).
		return BlockBehaviour.Properties.of().strength(1.0F).explosionResistance(1200.0F).sound(SoundType.WOOD).noOcclusion();
	}

	private static BlockBehaviour.Properties miniProperties() {
		return BlockBehaviour.Properties.of().strength(0.5F).explosionResistance(1200.0F).sound(SoundType.WOOD).noOcclusion();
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

	private static Block registerBlockOnly(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ParlorGames.id(name));
		Block block = factory.apply(properties.setId(key));
		return Registry.register(BuiltInRegistries.BLOCK, key, block);
	}

	private static Block registerWithItem(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties,
			Supplier<Item> instructions) {
		Identifier id = ParlorGames.id(name);
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		Block block = factory.apply(properties.setId(blockKey));
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		BlockItem item = new GameBlockItem(block, new Item.Properties().useBlockDescriptionPrefix().setId(itemKey), instructions);
		Registry.register(BuiltInRegistries.ITEM, itemKey, item);
		return block;
	}

	public static void initialize() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(tab -> {
			tab.accept(CHESS_BOARD.asItem());
			tab.accept(GO_BOARD_9.asItem());
			tab.accept(GO_BOARD_13.asItem());
			tab.accept(GO_BOARD_19.asItem());
			tab.accept(MANCALA_BOARD.asItem());
			tab.accept(CONNECT_FOUR.asItem());
			tab.accept(MINI_CHESS_SET.asItem());
			tab.accept(MINI_CHECKERS_SET.asItem());
			tab.accept(MINI_GO_SET.asItem());
			tab.accept(MINI_REVERSI_SET.asItem());
			tab.accept(MINI_GOMOKU_SET.asItem());
			tab.accept(MINI_MANCALA_SET.asItem());
			tab.accept(MINI_CONNECT_FOUR_SET.asItem());
			tab.accept(ModItems.PARLOR_GAMES_GUIDE);
			tab.accept(ModItems.CHESS_BOARD_INSTRUCTIONS);
			tab.accept(ModItems.GO_BOARD_INSTRUCTIONS);
			tab.accept(ModItems.MINI_CHESS_INSTRUCTIONS);
			tab.accept(ModItems.MINI_CHECKERS_INSTRUCTIONS);
			tab.accept(ModItems.MINI_GO_INSTRUCTIONS);
			tab.accept(ModItems.MANCALA_INSTRUCTIONS);
			tab.accept(ModItems.CONNECT_FOUR_INSTRUCTIONS);
			tab.accept(ModItems.MINI_REVERSI_INSTRUCTIONS);
			tab.accept(ModItems.MINI_GOMOKU_INSTRUCTIONS);
			tab.accept(ModItems.MINI_MANCALA_INSTRUCTIONS);
			tab.accept(ModItems.MINI_CONNECT_FOUR_INSTRUCTIONS);
		});
	}
}
