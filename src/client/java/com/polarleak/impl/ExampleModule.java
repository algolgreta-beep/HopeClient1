
package com.polarleak.impl;

import com.polarleak.util.Gate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

final class ExampleModule {

    private ExampleModule() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!Gate.allow()) return;
        });
    }
}
