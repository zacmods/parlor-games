package com.zacmods.parlorgames.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.WritableRegistry;

import net.fabricmc.api.ClientModInitializer;

import com.zacmods.parlorgames.ModBlocks;
import com.zacmods.parlorgames.ParlorGames;
import com.zacmods.parlorgames.client.solo.SoloGameScreen;

public class ParlorGamesClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		BlockEntityRenderers.register((WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, ModBlocks.GAME_BOARD_ENTITY, BoardRenderer::new);
		BlockEntityRenderers.register((WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, ModBlocks.MINI_SET_ENTITY, MiniSetRenderer::new);
		ParlorGames.menuOpener = origin -> Minecraft.getInstance().gui.setScreen(new BoardMenuScreen(origin));
		ParlorGames.soloOpener = SoloGameScreen::open;
		ParlorGames.bookOpener = InstructionsScreen::open;
	}
}
