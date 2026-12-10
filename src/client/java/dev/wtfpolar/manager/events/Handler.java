package dev.wtfpolar.manager.events;

import dev.wtfpolar.Client;

public abstract class Handler {
    public Handler() {
        Client.eventHandler().subscribe(this);
    }
}