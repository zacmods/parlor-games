package com.zacmods.parlorgames.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import com.zacmods.parlorgames.ParlorGames;

/** A rules booklet that comes with each game. Right-click to read it. */
public class InstructionsItem extends Item {
	private final String bookId;

	public InstructionsItem(String bookId, Properties properties) {
		super(properties);
		this.bookId = bookId;
	}

	public String bookId() {
		return bookId;
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (level.isClientSide()) {
			ParlorGames.bookOpener.open(bookId);
		}
		return InteractionResult.SUCCESS;
	}
}
