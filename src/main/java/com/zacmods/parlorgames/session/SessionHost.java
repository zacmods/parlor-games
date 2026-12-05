package com.zacmods.parlorgames.session;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;

/** What a session needs from the block entity that owns it. */
public interface SessionHost {
	void sound(SoundEvent sound, float volume, float pitch);

	/** Shows a message above the hotbar of everyone near the board. */
	void broadcast(Component message);

	/** Saves and sends the new state to clients. */
	void sync();
}
