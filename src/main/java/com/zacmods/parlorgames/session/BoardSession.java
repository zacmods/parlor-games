package com.zacmods.parlorgames.session;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** One game being played on a board. Lives in the origin block entity on both server and client. */
public interface BoardSession {
	/** Save id: "chess", "checkers" or "go". */
	String typeId();

	/** Handles a click on a cell. Server side only. */
	void click(Player player, int cell, SessionHost host);

	/** Height in pixels of what stands on a cell, for picking. */
	double heightAt(int cell);

	/** Half the width of a piece in pixels, for picking. */
	double pieceHalfWidthPx();

	/** Short description of the game state, shown in the menu and when the game is over. */
	Component status();

	String save();
}
