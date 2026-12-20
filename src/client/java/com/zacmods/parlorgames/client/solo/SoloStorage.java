package com.zacmods.parlorgames.client.solo;

import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import com.zacmods.parlorgames.SoloData;
import com.zacmods.parlorgames.block.MiniSetBlockEntity;
import com.zacmods.parlorgames.network.SoloStatePayload;

/** Where a game against the computer is kept: in a mini set block, or in the player's config. */
interface SoloStorage {
	String get(String key, String fallback);

	void put(String key, String value);

	void save();

	/** The woods of the board this game is on (defaults for config-file games). */
	default com.zacmods.parlorgames.wood.BoardWoods woods(boolean go) {
		return go ? com.zacmods.parlorgames.wood.BoardWoods.DEFAULT_ONE : com.zacmods.parlorgames.wood.BoardWoods.DEFAULT_TWO;
	}

	default int getInt(String key, int fallback) {
		try {
			return Integer.parseInt(get(key, String.valueOf(fallback)));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	/** config/parlorgames-solo.properties (games started from a full-size board's menu). */
	final class Config implements SoloStorage {
		@Override
		public String get(String key, String fallback) {
			return SoloSaves.get(key, fallback);
		}

		@Override
		public void put(String key, String value) {
			SoloSaves.put(key, value);
		}

		@Override
		public void save() {
			SoloSaves.save();
		}
	}

	/** The mini set block: saved on the server and shown on the block to everyone nearby. */
	final class Block implements SoloStorage {
		private final BlockPos pos;
		private final Map<String, String> map;

		Block(BlockPos pos) {
			this.pos = pos;
			Minecraft mc = Minecraft.getInstance();
			String data = mc.level != null && mc.level.getBlockEntity(pos) instanceof MiniSetBlockEntity be ? be.data() : "";
			this.map = SoloData.parse(data);
		}

		@Override
		public String get(String key, String fallback) {
			return map.getOrDefault(key, fallback);
		}

		@Override
		public com.zacmods.parlorgames.wood.BoardWoods woods(boolean go) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level != null && mc.level.getBlockEntity(pos) instanceof MiniSetBlockEntity be) return be.woods();
			return SoloStorage.super.woods(go);
		}

		@Override
		public void put(String key, String value) {
			map.put(key, value);
		}

		@Override
		public void save() {
			String text = SoloData.format(map);
			Minecraft mc = Minecraft.getInstance();
			if (mc.level != null && mc.level.getBlockEntity(pos) instanceof MiniSetBlockEntity be) {
				be.setDataLocally(text);
			}
			ClientPacketDistributor.sendToServer(new SoloStatePayload(pos, text));
		}
	}
}
