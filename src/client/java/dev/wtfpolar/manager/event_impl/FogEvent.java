package dev.wtfpolar.manager.event_impl;

import dev.wtfpolar.manager.events.CancellableEvent;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FogEvent extends CancellableEvent {
    float distance;
    int color;
}
