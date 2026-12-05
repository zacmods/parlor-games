package com.zacmods.parlorgames.item;

import java.util.function.Supplier;

import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** A game's item. Crafting it also gives its instructions booklet as a separate item. */
public class GameBlockItem extends BlockItem {
	private final Supplier<Item> instructions;

	public GameBlockItem(Block block, Properties properties, Supplier<Item> instructions) {
		super(block, properties);
		this.instructions = instructions;
	}

	@Override
	public void onCraftedBy(ItemStack stack, Player player) {
		super.onCraftedBy(stack, player);
		if (player.level().isClientSide()) return;
		// Goes into the inventory, or drops at the player's feet if it's full.
		player.getInventory().placeItemBackInInventory(new ItemStack(instructions.get()), Prediction.SERVER_ONLY);
	}
}
