package com.zacmods.parlorgames;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import net.neoforged.neoforge.registries.RegisterEvent;

import com.zacmods.parlorgames.item.InstructionsItem;

/** The instruction booklets that come with each game. */
public final class ModItems {
	public static Item CHESS_BOARD_INSTRUCTIONS;
	public static Item GO_BOARD_INSTRUCTIONS;
	public static Item MINI_CHESS_INSTRUCTIONS;
	public static Item MINI_CHECKERS_INSTRUCTIONS;
	public static Item MINI_GO_INSTRUCTIONS;
	public static Item MANCALA_INSTRUCTIONS;
	public static Item CONNECT_FOUR_INSTRUCTIONS;
	public static Item MINI_REVERSI_INSTRUCTIONS;
	public static Item MINI_GOMOKU_INSTRUCTIONS;
	public static Item MINI_MANCALA_INSTRUCTIONS;
	public static Item MINI_CONNECT_FOUR_INSTRUCTIONS;
	/** Every game and how to craft it. Has a normal recipe, so it shows in the recipe book. */
	public static Item PARLOR_GAMES_GUIDE;

	private ModItems() {
	}

	private static Item booklet(RegisterEvent.RegisterHelper<Item> helper, String name, String bookId) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ParlorGames.id(name));
		Item item = new InstructionsItem(bookId, new Item.Properties().stacksTo(16).setId(key));
		helper.register(key, item);
		return item;
	}

	/** Called from the item RegisterEvent; the fields are set here. */
	static void register(RegisterEvent.RegisterHelper<Item> helper) {
		CHESS_BOARD_INSTRUCTIONS = booklet(helper, "chess_board_instructions", "chess_board");
		GO_BOARD_INSTRUCTIONS = booklet(helper, "go_board_instructions", "go_board");
		MINI_CHESS_INSTRUCTIONS = booklet(helper, "mini_chess_instructions", "mini_chess");
		MINI_CHECKERS_INSTRUCTIONS = booklet(helper, "mini_checkers_instructions", "mini_checkers");
		MINI_GO_INSTRUCTIONS = booklet(helper, "mini_go_instructions", "mini_go");
		MANCALA_INSTRUCTIONS = booklet(helper, "mancala_instructions", "mancala");
		CONNECT_FOUR_INSTRUCTIONS = booklet(helper, "connect_four_instructions", "connect_four");
		MINI_REVERSI_INSTRUCTIONS = booklet(helper, "mini_reversi_instructions", "mini_reversi");
		MINI_GOMOKU_INSTRUCTIONS = booklet(helper, "mini_gomoku_instructions", "mini_gomoku");
		MINI_MANCALA_INSTRUCTIONS = booklet(helper, "mini_mancala_instructions", "mini_mancala");
		MINI_CONNECT_FOUR_INSTRUCTIONS = booklet(helper, "mini_connect_four_instructions", "mini_connect_four");
		PARLOR_GAMES_GUIDE = booklet(helper, "parlor_games_guide", "guide");
	}
}
