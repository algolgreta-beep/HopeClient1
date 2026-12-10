
package com.polarleak.impl;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

final class Modules {

    static void init() {
        ExampleModule.register();
    }
}
