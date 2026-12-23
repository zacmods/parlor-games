package com.zacmods.parlorgames.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.registries.RegisterEvent;

import com.zacmods.parlorgames.ModComponents;
import com.zacmods.parlorgames.ParlorGames;
import com.zacmods.parlorgames.block.GameBoardBlockEntity;
import com.zacmods.parlorgames.block.MiniSetBlockEntity;
import com.zacmods.parlorgames.client.solo.SoloGameScreen;
import com.zacmods.parlorgames.wood.BoardWoods;

/** Client setup, started from the ParlorGames constructor on a client only. */
public final class ParlorGamesClient {
	private ParlorGamesClient() {
	}

	public static void initialize(BusGroup modBus) {
		RegisterEvent.getBus(modBus).addListener(ParlorGamesClient::registerRenderers);
		ItemTooltipEvent.BUS.addListener(ParlorGamesClient::addWoodsTooltip);
		ParlorGames.menuOpener = origin -> Minecraft.getInstance().gui.setScreen(new BoardMenuScreen(origin));
		ParlorGames.soloOpener = SoloGameScreen::open;
		ParlorGames.bookOpener = InstructionsScreen::open;
	}

	/**
	 * Since 26.4, block entity renderers live in a client registry. Each renderer is registered under
	 * the same name as its block entity type (see ModBlocks.registerBlockEntities).
	 */
	private static void registerRenderers(RegisterEvent event) {
		event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, helper -> {
			BlockEntityRendererProvider<GameBoardBlockEntity, BoardRenderState> board = BoardRenderer::new;
			BlockEntityRendererProvider<MiniSetBlockEntity, BoardRenderState> mini = MiniSetRenderer::new;
			helper.register(ParlorGames.id("game_board"), board);
			helper.register(ParlorGames.id("mini_set"), mini);
		});
	}

	/** The "Woods: …" / "Pieces: …" lines, placed right under the item's name. */
	private static void addWoodsTooltip(ItemTooltipEvent event) {
		ItemStack stack = event.getItemStack();
		BoardWoods woods = stack.get(ModComponents.WOODS);
		if (woods == null || event.getToolTip().isEmpty()) return;
		List<Component> lines = new ArrayList<>();
		woods.addToTooltip(event.getContext(), lines::add, event.getFlags(), stack);
		event.getToolTip().addAll(1, lines);
	}
}
