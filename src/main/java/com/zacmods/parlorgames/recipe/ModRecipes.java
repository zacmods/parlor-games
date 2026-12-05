package com.zacmods.parlorgames.recipe;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.RecipeSerializer;

import com.zacmods.parlorgames.ParlorGames;

public final class ModRecipes {
	private static final Map<WoodBoardRecipe.Layout, RecipeSerializer<WoodBoardRecipe>> SERIALIZERS = new EnumMap<>(WoodBoardRecipe.Layout.class);

	private ModRecipes() {
	}

	static RecipeSerializer<WoodBoardRecipe> serializerFor(WoodBoardRecipe.Layout layout) {
		return SERIALIZERS.get(layout);
	}

	public static void initialize() {
		for (WoodBoardRecipe.Layout layout : WoodBoardRecipe.Layout.values()) {
			RecipeSerializer<WoodBoardRecipe> serializer = WoodBoardRecipe.createSerializer(layout);
			SERIALIZERS.put(layout, serializer);
			Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, ParlorGames.id("craft_" + layout.name().toLowerCase(Locale.ROOT)), serializer);
		}
	}
}
