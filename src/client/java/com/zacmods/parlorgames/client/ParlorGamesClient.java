package com.zacmods.parlorgames.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

import com.zacmods.parlorgames.ModBlocks;
import com.zacmods.parlorgames.ModComponents;
import com.zacmods.parlorgames.ParlorGames;
import com.zacmods.parlorgames.client.solo.SoloGameScreen;
import com.zacmods.parlorgames.wood.BoardWoods;

/** Client setup, started from the ParlorGames constructor on a client only. */
public final class ParlorGamesClient {
	private ParlorGamesClient() {
	}

	public static void initialize(BusGroup modBus) {
		EntityRenderersEvent.RegisterRenderers.BUS.addListener(ParlorGamesClient::registerRenderers);
		ItemTooltipEvent.BUS.addListener(ParlorGamesClient::addWoodsTooltip);
		ParlorGames.menuOpener = origin -> Minecraft.getInstance().gui.setScreen(new BoardMenuScreen(origin));
		ParlorGames.soloOpener = SoloGameScreen::open;
		ParlorGames.bookOpener = InstructionsScreen::open;
	}

	private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(ModBlocks.GAME_BOARD_ENTITY, BoardRenderer::new);
		event.registerBlockEntityRenderer(ModBlocks.MINI_SET_ENTITY, MiniSetRenderer::new);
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
