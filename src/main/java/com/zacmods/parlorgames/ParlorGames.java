package com.zacmods.parlorgames;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import net.minecraft.core.registries.Registries;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;

import com.zacmods.parlorgames.network.ModNetworking;
import com.zacmods.parlorgames.recipe.ModRecipes;

@Mod(ParlorGames.MOD_ID)
public class ParlorGames {
	public static final String MOD_ID = "parlorgames";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Opens the board menu. Replaced by the client entrypoint; does nothing on a dedicated server. */
	public interface MenuOpener {
		void open(BlockPos origin);
	}

	public static MenuOpener menuOpener = origin -> {
	};

	/**
	 * Opens the 2D play-against-the-computer screen. {@code setPos} is the mini set that stores the
	 * game, or null to keep it in the player's config. Replaced by the client entrypoint.
	 */
	public interface SoloOpener {
		void open(int gameType, BlockPos setPos);
	}

	public static SoloOpener soloOpener = (gameType, setPos) -> {
	};

	/** Opens an instructions booklet. Replaced by the client entrypoint. */
	public interface BookOpener {
		void open(String bookId);
	}

	public static BookOpener bookOpener = bookId -> {
	};

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	public ParlorGames(IEventBus modBus) {
		modBus.addListener(ParlorGames::register);
		modBus.addListener(ModNetworking::registerPayloads);
		modBus.addListener(ModBlocks::addToCreativeTab);
		LOGGER.info("Parlor Games loaded");
	}

	/**
	 * NeoForge only accepts registrations while it fires a RegisterEvent for each registry, so each
	 * kind of object is created and registered in its own registry's event. Blocks come before items
	 * and block entity types.
	 */
	private static void register(RegisterEvent event) {
		event.register(Registries.DATA_COMPONENT_TYPE, ModComponents::register);
		event.register(Registries.BLOCK, ModBlocks::registerBlocks);
		event.register(Registries.ITEM, helper -> {
			ModItems.register(helper);
			ModBlocks.registerItems(helper);
		});
		event.register(Registries.BLOCK_ENTITY_TYPE, ModBlocks::registerBlockEntities);
		event.register(Registries.RECIPE_SERIALIZER, ModRecipes::register);
	}
}
