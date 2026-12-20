package com.zacmods.parlorgames;

import net.minecraft.core.component.DataComponentType;

import net.neoforged.neoforge.registries.RegisterEvent;

import com.zacmods.parlorgames.wood.BoardWoods;

public final class ModComponents {
	/** Which woods a game was crafted from. */
	public static final DataComponentType<BoardWoods> WOODS =
			DataComponentType.<BoardWoods>builder().persistent(BoardWoods.CODEC).networkSynchronized(BoardWoods.STREAM_CODEC).build();

	private ModComponents() {
	}

	static void register(RegisterEvent.RegisterHelper<DataComponentType<?>> helper) {
		helper.register(ParlorGames.id("woods"), WOODS);
		// The tooltip line is added by the client's ItemTooltipEvent listener (see ParlorGamesClient).
	}
}
