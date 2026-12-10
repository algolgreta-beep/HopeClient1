package dev.wtfpolar.manager.event_impl;

import lombok.Getter;
import dev.wtfpolar.manager.events.Event;
import net.minecraft.client.sound.SoundInstance;

@Getter
public class EventSound extends Event {
	private final SoundInstance sound;

	public EventSound(SoundInstance sound) {
		this.sound = sound;
	}
}
