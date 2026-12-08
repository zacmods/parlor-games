package com.zacmods.parlorgames.session;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

import com.zacmods.parlorgames.connectfour.ConnectFourGame;
import com.zacmods.parlorgames.connectfour.DiscColors;

/** Four in a Row on the standing frame. A click picks a column (the cell index is the column). */
public final class ConnectFourSession implements BoardSession {
	private ConnectFourGame game = new ConnectFourGame();
	/** Dye names of the first and second side's discs (from the recipe). */
	private String[] dyes = DiscColors.dyes("");

	/** Sets the disc colours from the board's "first,second" dye string. */
	public void setDyes(String spec) {
		dyes = DiscColors.dyes(spec);
	}

	public ConnectFourGame game() {
		return game;
	}

	@Override
	public String typeId() {
		return "connect_four";
	}

	@Override
	public double heightAt(int cell) {
		return 0;
	}

	@Override
	public double pieceHalfWidthPx() {
		return 1.0;
	}

	private Component colour(boolean first) {
		return Component.translatable("parlorgames.dye." + dyes[first ? 0 : 1]);
	}

	@Override
	public void click(Player player, int column, SessionHost host) {
		if (game.isOver()) {
			player.sendOverlayMessage(Component.translatable("parlorgames.msg.game_over", status()));
			return;
		}
		if (!game.isLegal(column)) {
			player.sendOverlayMessage(Component.translatable("parlorgames.msg.c4_full"));
			return;
		}
		boolean red = game.isRedToMove();
		game.play(column);
		host.sound(SoundEvents.WOOD.hitSound().orElseThrow().value(), 0.6f, 1.4f);
		if (game.isOver()) {
			host.sound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.0f);
			host.broadcast(status());
		} else {
			host.broadcast(Component.translatable("parlorgames.msg.c4_moved", colour(red), colour(!red)));
		}
		host.sync();
	}

	@Override
	public Component status() {
		if (game.isOver()) {
			return game.winner() == ConnectFourGame.EMPTY
					? Component.translatable("parlorgames.msg.c4_draw")
					: Component.translatable("parlorgames.msg.c4_win", colour(game.winner() == ConnectFourGame.RED));
		}
		return Component.translatable("parlorgames.msg.c4_status", colour(game.isRedToMove()));
	}

	@Override
	public String save() {
		return game.serialize();
	}

	public static ConnectFourSession load(String data) {
		ConnectFourSession s = new ConnectFourSession();
		s.game = ConnectFourGame.deserialize(data);
		return s;
	}
}
