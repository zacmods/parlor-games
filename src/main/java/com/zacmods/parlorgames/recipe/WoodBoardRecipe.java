package com.zacmods.parlorgames.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import com.zacmods.parlorgames.ModBlocks;
import com.zacmods.parlorgames.ModComponents;
import com.zacmods.parlorgames.connectfour.DiscColors;
import com.zacmods.parlorgames.mancala.SeedStyle;
import com.zacmods.parlorgames.wood.PieceMaterials;
import com.zacmods.parlorgames.wood.BoardWoods;
import com.zacmods.parlorgames.wood.Woods;

/**
 * Shaped crafting that accepts any wood and remembers which woods were used. Each game has a fixed
 * layout (it also matches flipped left to right). Pattern letters:
 * W / B = wood (planks for the big boards, slabs for the mini sets), Q = block of quartz,
 * D = polished deepslate (Q / D take any light / dark piece material, see {@link PieceMaterials}), P = paper, R = redstone dust, E = seeds (wheat, beetroot, pumpkin or melon;
 * the kind is remembered and sets the look of the Mancala pieces), r / y = two different dyes (the
 * Four in a Row disc colours; r is the side that moves first),
 * space = empty.
 * Two-wood games need all W slots to be one wood and all B slots another, different wood.
 * One-wood games need every W slot to be the same wood.
 */
public class WoodBoardRecipe extends CustomRecipe {
	public enum Layout {
		CHESS_BOARD(() -> ModBlocks.CHESS_BOARD.asItem(), false, true, "WBW", "BWB", "QDP"),
		GO_BOARD_9(() -> ModBlocks.GO_BOARD_9.asItem(), false, false, "QDP", "WW "),
		GO_BOARD_13(() -> ModBlocks.GO_BOARD_13.asItem(), false, false, "QDP", "WW ", "WW "),
		GO_BOARD_19(() -> ModBlocks.GO_BOARD_19.asItem(), false, false, "QDP", "WWW", "WWW"),
		MINI_CHESS(() -> ModBlocks.MINI_CHESS_SET.asItem(), true, true, "WBQ", "BWD", "RP "),
		MINI_CHECKERS(() -> ModBlocks.MINI_CHECKERS_SET.asItem(), true, true, "QDR", "PWB", " BW"),
		MINI_GO(() -> ModBlocks.MINI_GO_SET.asItem(), true, false, "QDR", "WWP", "WW "),
		MANCALA(() -> ModBlocks.MANCALA_BOARD.asItem(), false, false, "WWW", "QDP", " E "),
		CONNECT_FOUR(() -> ModBlocks.CONNECT_FOUR.asItem(), false, false, "WrW", "WyW", "QDP"),
		MINI_REVERSI(() -> ModBlocks.MINI_REVERSI_SET.asItem(), true, true, "RWB", "PBW", "QD "),
		MINI_GOMOKU(() -> ModBlocks.MINI_GOMOKU_SET.asItem(), true, false, "QWD", "WWW", "RP "),
		MINI_MANCALA(() -> ModBlocks.MINI_MANCALA_SET.asItem(), true, false, "WWW", "QDP", "RE "),
		MINI_CONNECT_FOUR(() -> ModBlocks.MINI_CONNECT_FOUR_SET.asItem(), true, false, "WrW", "QyD", "R P");

		final Supplier<Item> result;
		final boolean slabs;
		final boolean twoWoods;
		final String[] pattern;

		Layout(Supplier<Item> result, boolean slabs, boolean twoWoods, String... pattern) {
			this.result = result;
			this.slabs = slabs;
			this.twoWoods = twoWoods;
			this.pattern = pattern;
		}

		/** Used by the guide to draw the recipe. */
		public String[] pattern() {
			return pattern.clone();
		}

		public boolean usesSlabs() {
			return slabs;
		}

		public boolean usesTwoWoods() {
			return twoWoods;
		}

		public Item resultItem() {
			return result.get();
		}
	}

	private final Layout layout;

	public WoodBoardRecipe(Layout layout) {
		this.layout = layout;
	}

	/** The woods used, or null if the grid doesn't match this recipe. */
	BoardWoods match(CraftingInput input) {
		// Trim the grid to the box around its items so the pattern can sit anywhere.
		int w = input.width(), h = input.height();
		int minX = w, minY = h, maxX = -1, maxY = -1;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				if (!input.getItem(x, y).isEmpty()) {
					minX = Math.min(minX, x);
					minY = Math.min(minY, y);
					maxX = Math.max(maxX, x);
					maxY = Math.max(maxY, y);
				}
			}
		}
		if (maxX < 0) return null;
		int bw = maxX - minX + 1, bh = maxY - minY + 1;
		String[] p = layout.pattern;
		int pw = p[0].length(), ph = p.length;
		// Patterns may have empty edges (e.g. "WW " rows); compare against the pattern's own box.
		int[] box = patternBox(p);
		if (bw != box[2] - box[0] + 1 || bh != box[3] - box[1] + 1) return null;
		for (int mirror = 0; mirror < 2; mirror++) {
			BoardWoods woods = tryMatch(input, minX, minY, p, box, mirror == 1, pw, ph);
			if (woods != null) return woods;
		}
		return null;
	}

	/** {minX, minY, maxX, maxY} of the non-space letters of a pattern. */
	private static int[] patternBox(String[] p) {
		int minX = 99, minY = 99, maxX = -1, maxY = -1;
		for (int y = 0; y < p.length; y++) {
			for (int x = 0; x < p[y].length(); x++) {
				if (p[y].charAt(x) != ' ') {
					minX = Math.min(minX, x);
					minY = Math.min(minY, y);
					maxX = Math.max(maxX, x);
					maxY = Math.max(maxY, y);
				}
			}
		}
		return new int[] {minX, minY, maxX, maxY};
	}

	private BoardWoods tryMatch(CraftingInput input, int ox, int oy, String[] p, int[] box, boolean mirror, int pw, int ph) {
		String woodW = null, woodB = null, seeds = "", dyeR = null, dyeY = null, lightStone = null, darkStone = null;
		int bw = box[2] - box[0] + 1, bh = box[3] - box[1] + 1;
		for (int y = 0; y < bh; y++) {
			for (int x = 0; x < bw; x++) {
				int px = mirror ? box[2] - x : box[0] + x;
				char c = p[box[1] + y].charAt(px);
				ItemStack stack = input.getItem(ox + x, oy + y);
				switch (c) {
					case ' ' -> {
						if (!stack.isEmpty()) return null;
					}
					case 'Q' -> {
						lightStone = PieceMaterials.lightOf(itemId(stack));
						if (lightStone == null) return null;
					}
					case 'D' -> {
						darkStone = PieceMaterials.darkOf(itemId(stack));
						if (darkStone == null) return null;
					}
					case 'P' -> {
						if (!stack.is(Items.PAPER)) return null;
					}
					case 'R' -> {
						if (!stack.is(Items.REDSTONE)) return null;
					}
					case 'E' -> {
						seeds = seedKind(stack);
						if (seeds == null) return null;
					}
					case 'r' -> {
						dyeR = dyeKind(stack);
						if (dyeR == null) return null;
					}
					case 'y' -> {
						dyeY = dyeKind(stack);
						if (dyeY == null) return null;
					}
					case 'W', 'B' -> {
						boolean ok = layout.slabs ? Woods.isSlab(stack) : Woods.isPlanks(stack);
						if (!ok) return null;
						String wood = Woods.woodOf(stack);
						if (c == 'W') {
							if (woodW == null) woodW = wood;
							else if (!woodW.equals(wood)) return null;
						} else {
							if (woodB == null) woodB = wood;
							else if (!woodB.equals(wood)) return null;
						}
					}
					default -> {
						return null;
					}
				}
			}
		}
		if (woodW == null) return null;
		if (layout.twoWoods) {
			if (woodB == null || woodB.equals(woodW)) return null;
			return new BoardWoods(woodW, woodB, "", "", stones(lightStone, darkStone));
		}
		String dyes = "";
		if (dyeR != null || dyeY != null) {
			if (dyeR == null || dyeY == null || dyeR.equals(dyeY)) return null;
			dyes = DiscColors.spec(dyeR, dyeY);
		}
		return new BoardWoods(woodW, "", seeds, dyes, stones(lightStone, darkStone));
	}

	/** The "light,dark" piece materials, or "" for games whose pieces come from seeds or dyes. */
	private String stones(String light, String dark) {
		if (light == null || dark == null) return "";
		return switch (layout) {
			case MANCALA, MINI_MANCALA, CONNECT_FOUR, MINI_CONNECT_FOUR -> "";
			default -> PieceMaterials.spec(light, dark);
		};
	}

	private static String itemId(ItemStack stack) {
		return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
	}

	/**
	 * The dye's colour name (matching {@link DiscColors#DYES}), or null if the stack isn't a vanilla dye.
	 * Dyes are recognised by item id ("minecraft:red_dye"), since 26.3 groups them in a colour collection.
	 */
	static String dyeKind(ItemStack stack) {
		if (stack.isEmpty()) return null;
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (!"minecraft".equals(id.getNamespace())) return null;
		String path = id.getPath();
		if (!path.endsWith("_dye")) return null;
		String colour = path.substring(0, path.length() - 4);
		for (String dye : DiscColors.DYES) if (dye.equals(colour)) return dye;
		return null;
	}

	/** The kind of seeds in a slot, or null if it isn't one of the four that work. */
	static String seedKind(ItemStack stack) {
		if (stack.is(Items.WHEAT_SEEDS)) return SeedStyle.WHEAT;
		if (stack.is(Items.BEETROOT_SEEDS)) return SeedStyle.BEETROOT;
		if (stack.is(Items.PUMPKIN_SEEDS)) return SeedStyle.PUMPKIN;
		if (stack.is(Items.MELON_SEEDS)) return SeedStyle.MELON;
		return null;
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return match(input) != null;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		BoardWoods woods = match(input);
		if (woods == null) return ItemStack.EMPTY;
		ItemStack stack = new ItemStack(layout.result.get());
		stack.set(ModComponents.WOODS, woods);
		return stack;
	}

	@Override
	public RecipeSerializer<? extends CustomRecipe> getSerializer() {
		return ModRecipes.serializerFor(layout);
	}

	/** One serializer per layout: the recipe JSON only names its type. */
	static RecipeSerializer<WoodBoardRecipe> createSerializer(Layout layout) {
		WoodBoardRecipe instance = new WoodBoardRecipe(layout);
		MapCodec<WoodBoardRecipe> codec = MapCodec.unit(instance);
		StreamCodec<RegistryFriendlyByteBuf, WoodBoardRecipe> stream = StreamCodec.unit(instance);
		return new RecipeSerializer<>(codec, stream);
	}

	/** For tests: the layouts in order. */
	static List<Layout> layouts() {
		return new ArrayList<>(List.of(Layout.values()));
	}
}
