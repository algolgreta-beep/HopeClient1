package dev.wtfpolar.manager.event_impl;

import dev.wtfpolar.manager.events.CancellableEvent;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class UsingItemEvent extends CancellableEvent {
    byte type;
}
