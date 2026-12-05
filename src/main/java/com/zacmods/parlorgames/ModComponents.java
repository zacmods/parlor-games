package com.zacmods.parlorgames;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;

import net.fabricmc.fabric.api.item.v1.ItemComponentTooltipProviderRegistry;

import com.zacmods.parlorgames.wood.BoardWoods;

public final class ModComponents {
	/** Which woods a game was crafted from. */
	public static final DataComponentType<BoardWoods> WOODS = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			ParlorGames.id("woods"),
			DataComponentType.<BoardWoods>builder().persistent(BoardWoods.CODEC).networkSynchronized(BoardWoods.STREAM_CODEC).build());

	private ModComponents() {
	}

	public static void initialize() {
		ItemComponentTooltipProviderRegistry.addAfter(DataComponents.DAMAGE, WOODS);
	}
}
