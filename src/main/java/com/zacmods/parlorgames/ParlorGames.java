package com.zacmods.parlorgames;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ModInitializer;

import com.zacmods.parlorgames.network.ModNetworking;

public class ParlorGames implements ModInitializer {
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

	@Override
	public void onInitialize() {
		ModComponents.initialize();
		ModItems.initialize();
		ModBlocks.initialize();
		com.zacmods.parlorgames.recipe.ModRecipes.initialize();
		ModNetworking.initialize();
		LOGGER.info("Parlor Games loaded");
	}
}
