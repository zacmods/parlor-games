package com.zacmods.parlorgames.session;

import java.util.Locale;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

import com.zacmods.parlorgames.go.GoGame;

public final class GoSession implements BoardSession {
	public static final double STONE_HEIGHT_PX = 1.3;

	private GoGame game;

	public GoSession(int size) {
		this.game = new GoGame(size);
	}

	public GoGame game() {
		return game;
	}

	@Override
	public String typeId() {
		return "go";
	}

	@Override
	public double heightAt(int point) {
		return game.stoneAt(point) == GoGame.EMPTY ? 0 : STONE_HEIGHT_PX;
	}

	@Override
	public double pieceHalfWidthPx() {
		return 1.5;
	}

	private static Component colour(boolean black) {
		return Component.translatable(black ? "parlorgames.side.black" : "parlorgames.side.white");
	}

	@Override
	public void click(Player player, int point, SessionHost host) {
		switch (game.phase()) {
			case FINISHED -> player.sendOverlayMessage(Component.translatable("parlorgames.msg.go_finished", status()));
			case SCORING -> {
				if (game.toggleDead(point)) {
					host.sound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 0.4f, 1.2f);
					host.broadcast(scoreLine());
					host.sync();
				} else {
					player.sendOverlayMessage(Component.translatable("parlorgames.msg.go_scoring_help"));
				}
			}
			case PLAYING -> {
				boolean black = game.isBlackToMove();
				int capturedBefore = game.capturedByBlack() + game.capturedByWhite();
				GoGame.PlayResult r = game.play(point);
				switch (r) {
					case OK -> {
						boolean captured = game.capturedByBlack() + game.capturedByWhite() > capturedBefore;
						host.sound(captured ? SoundEvents.WOOD.hitSound().orElseThrow().value() : SoundEvents.WOOD.placeSound().orElseThrow().value(), 0.6f, captured ? 1.0f : 1.7f);
						host.broadcast(Component.translatable("parlorgames.msg.go_played", colour(black), colour(!black)));
						host.sync();
					}
					case OCCUPIED -> player.sendOverlayMessage(Component.translatable("parlorgames.msg.go_occupied"));
					case KO -> player.sendOverlayMessage(Component.translatable("parlorgames.msg.go_ko"));
					case SUICIDE -> player.sendOverlayMessage(Component.translatable("parlorgames.msg.go_suicide"));
					default -> {
					}
				}
			}
		}
	}

	// ---------------------------------------------------------------- menu actions

	public void pass(SessionHost host) {
		if (game.phase() != GoGame.Phase.PLAYING) return;
		boolean black = game.isBlackToMove();
		game.pass();
		host.sound(SoundEvents.WOODEN_BUTTON_CLICK_OFF, 0.5f, 1.0f);
		if (game.phase() == GoGame.Phase.SCORING) {
			host.broadcast(Component.translatable("parlorgames.msg.go_scoring_start"));
		} else {
			host.broadcast(Component.translatable("parlorgames.msg.go_passed", colour(black), colour(!black)));
		}
		host.sync();
	}

	public void resign(boolean black, SessionHost host) {
		if (game.phase() == GoGame.Phase.FINISHED) return;
		game.resign(black ? GoGame.BLACK : GoGame.WHITE);
		host.sound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.0f);
		host.broadcast(status());
		host.sync();
	}

	public void accept(SessionHost host) {
		if (game.phase() != GoGame.Phase.SCORING) return;
		game.accept();
		host.sound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.0f);
		host.broadcast(status());
		host.sync();
	}

	public void resume(SessionHost host) {
		if (game.phase() != GoGame.Phase.SCORING) return;
		game.resume();
		host.broadcast(Component.translatable("parlorgames.msg.go_resumed", colour(game.isBlackToMove())));
		host.sync();
	}

	// ---------------------------------------------------------------- text

	private static String points(double v) {
		return v == Math.floor(v) ? String.valueOf((int) v) : String.format(Locale.ROOT, "%.1f", v);
	}

	public Component scoreLine() {
		double[] s = game.score();
		return Component.translatable("parlorgames.msg.go_score", points(s[0]), points(s[1]));
	}

	@Override
	public Component status() {
		return switch (game.phase()) {
			case PLAYING -> Component.translatable("parlorgames.msg.go_status",
					Component.translatable(game.isBlackToMove() ? "parlorgames.msg.blacks_turn" : "parlorgames.msg.whites_turn"),
					game.capturedByBlack(), game.capturedByWhite());
			case SCORING -> Component.translatable("parlorgames.msg.go_scoring_status", scoreLine());
			case FINISHED -> {
				if (game.winner() == GoGame.EMPTY) {
					yield Component.translatable("parlorgames.msg.go_tie");
				}
				Component winner = colour(game.winner() == GoGame.BLACK);
				yield game.byResignation()
						? Component.translatable("parlorgames.msg.go_win_resign", winner)
						: Component.translatable("parlorgames.msg.go_win_points", winner, points(game.margin()));
			}
		};
	}

	@Override
	public String save() {
		return game.serialize();
	}

	public static GoSession load(String data, int size) {
		GoSession s = new GoSession(size);
		s.game = GoGame.deserialize(data, size);
		return s;
	}
}
