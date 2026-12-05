package com.zacmods.parlorgames;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import com.zacmods.parlorgames.item.InstructionsItem;

/** The instruction booklets that come with each game. */
public final class ModItems {
	public static final Item CHESS_BOARD_INSTRUCTIONS = booklet("chess_board_instructions", "chess_board");
	public static final Item GO_BOARD_INSTRUCTIONS = booklet("go_board_instructions", "go_board");
	public static final Item MINI_CHESS_INSTRUCTIONS = booklet("mini_chess_instructions", "mini_chess");
	public static final Item MINI_CHECKERS_INSTRUCTIONS = booklet("mini_checkers_instructions", "mini_checkers");
	public static final Item MINI_GO_INSTRUCTIONS = booklet("mini_go_instructions", "mini_go");
	public static final Item MANCALA_INSTRUCTIONS = booklet("mancala_instructions", "mancala");
	public static final Item CONNECT_FOUR_INSTRUCTIONS = booklet("connect_four_instructions", "connect_four");
	public static final Item MINI_REVERSI_INSTRUCTIONS = booklet("mini_reversi_instructions", "mini_reversi");
	public static final Item MINI_GOMOKU_INSTRUCTIONS = booklet("mini_gomoku_instructions", "mini_gomoku");
	public static final Item MINI_MANCALA_INSTRUCTIONS = booklet("mini_mancala_instructions", "mini_mancala");
	public static final Item MINI_CONNECT_FOUR_INSTRUCTIONS = booklet("mini_connect_four_instructions", "mini_connect_four");
	/** Every game and how to craft it. Has a normal recipe, so it shows in the recipe book. */
	public static final Item PARLOR_GAMES_GUIDE = booklet("parlor_games_guide", "guide");

	private ModItems() {
	}

	private static Item booklet(String name, String bookId) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ParlorGames.id(name));
		Item item = new InstructionsItem(bookId, new Item.Properties().stacksTo(16).setId(key));
		return Registry.register(BuiltInRegistries.ITEM, key, item);
	}

	public static void initialize() {
	}
}
