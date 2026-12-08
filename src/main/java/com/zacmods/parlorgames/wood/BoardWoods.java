package com.zacmods.parlorgames.wood;

import java.util.function.Consumer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;

/**
 * The wood(s) a game was crafted from. {@code second} is empty for one-wood games (Go).
 * {@code seeds} is the kind of seeds a Mancala game was made with, and {@code dyes} the two disc
 * colours of a Four in a Row game ("first,second"); both are empty for other games. {@code stones} is the
 * "light,dark" piece materials (see {@link PieceMaterials}); empty means quartz and polished deepslate.
 */
public record BoardWoods(String first, String second, String seeds, String dyes, String stones) implements TooltipProvider {
	public static final Codec<BoardWoods> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("first").forGetter(BoardWoods::first),
			Codec.STRING.optionalFieldOf("second", "").forGetter(BoardWoods::second),
			Codec.STRING.optionalFieldOf("seeds", "").forGetter(BoardWoods::seeds),
			Codec.STRING.optionalFieldOf("dyes", "").forGetter(BoardWoods::dyes),
			Codec.STRING.optionalFieldOf("stones", "").forGetter(BoardWoods::stones)
	).apply(instance, BoardWoods::new));

	public static final StreamCodec<ByteBuf, BoardWoods> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, BoardWoods::first,
			ByteBufCodecs.STRING_UTF8, BoardWoods::second,
			ByteBufCodecs.STRING_UTF8, BoardWoods::seeds,
			ByteBufCodecs.STRING_UTF8, BoardWoods::dyes,
			ByteBufCodecs.STRING_UTF8, BoardWoods::stones,
			BoardWoods::new);

	public BoardWoods(String first, String second) {
		this(first, second, "", "", "");
	}

	public BoardWoods(String first, String second, String seeds) {
		this(first, second, seeds, "", "");
	}

	public BoardWoods(String first, String second, String seeds, String dyes) {
		this(first, second, seeds, dyes, "");
	}

	public static final BoardWoods DEFAULT_TWO = new BoardWoods(Woods.DEFAULT_LIGHT, Woods.DEFAULT_DARK);
	public static final BoardWoods DEFAULT_ONE = new BoardWoods(Woods.DEFAULT_LIGHT, "");

	public boolean single() {
		return second.isEmpty();
	}

	public String save() {
		if (!stones.isEmpty()) return first + "|" + second + "|" + seeds + "|" + dyes + "|" + stones;
		if (dyes.isEmpty()) return seeds.isEmpty() ? first + "|" + second : first + "|" + second + "|" + seeds;
		return first + "|" + second + "|" + seeds + "|" + dyes;
	}

	public static BoardWoods load(String s, BoardWoods fallback) {
		if (s == null || s.isEmpty()) return fallback;
		String[] p = s.split("\\|", -1);
		return new BoardWoods(p[0], p.length > 1 ? p[1] : "", p.length > 2 ? p[2] : "", p.length > 3 ? p[3] : "",
				p.length > 4 ? p[4] : "");
	}

	@Override
	public void addToTooltip(TooltipContext context, Consumer<Component> tooltip, TooltipFlag flag, DataComponentGetter components) {
		String text = single() ? Woods.displayName(first) : Woods.displayName(first) + " & " + Woods.displayName(second);
		tooltip.accept(Component.translatable(single() ? "parlorgames.tooltip.wood" : "parlorgames.tooltip.woods", text)
				.withStyle(ChatFormatting.GRAY));
		if (!seeds.isEmpty()) {
			tooltip.accept(Component.translatable("parlorgames.tooltip.seeds", Component.translatable("parlorgames.seeds." + seeds))
					.withStyle(ChatFormatting.GRAY));
		}
		if (!stones.isEmpty()) {
			String[] m = PieceMaterials.pair(stones);
			tooltip.accept(Component.translatable("parlorgames.tooltip.pieces",
					Component.translatable("parlorgames.material." + m[0]), Component.translatable("parlorgames.material." + m[1]))
					.withStyle(ChatFormatting.GRAY));
		}
		if (!dyes.isEmpty()) {
			String[] d = com.zacmods.parlorgames.connectfour.DiscColors.dyes(dyes);
			tooltip.accept(Component.translatable("parlorgames.tooltip.discs",
					Component.translatable("parlorgames.dye." + d[0]), Component.translatable("parlorgames.dye." + d[1]))
					.withStyle(ChatFormatting.GRAY));
		}
	}
}
