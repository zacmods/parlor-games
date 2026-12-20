package com.zacmods.parlorgames.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import com.zacmods.parlorgames.ModBlocks;
import com.zacmods.parlorgames.ModComponents;
import com.zacmods.parlorgames.ParlorGames;
import com.zacmods.parlorgames.client.solo.SoloGameScreen;
import com.zacmods.parlorgames.wood.BoardWoods;

@Mod(value = ParlorGames.MOD_ID, dist = Dist.CLIENT)
public class ParlorGamesClient {
	public ParlorGamesClient(IEventBus modBus) {
		modBus.addListener(ParlorGamesClient::registerRenderers);
		NeoForge.EVENT_BUS.addListener(ParlorGamesClient::addWoodsTooltip);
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
