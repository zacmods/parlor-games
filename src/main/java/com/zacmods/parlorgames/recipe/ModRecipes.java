package com.zacmods.parlorgames.recipe;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.world.item.crafting.RecipeSerializer;

import net.neoforged.neoforge.registries.RegisterEvent;

import com.zacmods.parlorgames.ParlorGames;

public final class ModRecipes {
	private static final Map<WoodBoardRecipe.Layout, RecipeSerializer<WoodBoardRecipe>> SERIALIZERS = new EnumMap<>(WoodBoardRecipe.Layout.class);

	private ModRecipes() {
	}

	static RecipeSerializer<WoodBoardRecipe> serializerFor(WoodBoardRecipe.Layout layout) {
		return SERIALIZERS.get(layout);
	}

	public static void register(RegisterEvent.RegisterHelper<RecipeSerializer<?>> helper) {
		for (WoodBoardRecipe.Layout layout : WoodBoardRecipe.Layout.values()) {
			RecipeSerializer<WoodBoardRecipe> serializer = WoodBoardRecipe.createSerializer(layout);
			SERIALIZERS.put(layout, serializer);
			helper.register(ParlorGames.id("craft_" + layout.name().toLowerCase(Locale.ROOT)), serializer);
		}
	}
}
