package dev.wtfpolar.manager.event_impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.minecraft.entity.Entity;
import dev.wtfpolar.manager.events.Event;

@Getter
@AllArgsConstructor
public class AttackedEvent extends Event {
    private final Entity target;
}