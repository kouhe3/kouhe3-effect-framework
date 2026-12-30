package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.fabric.bridge.GrassRandomTickBridge;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import io.github.kouhe3.effectframework.runtime.BridgeRuntime;
import module java.base;
import net.minecraft.gametest.framework.GameTestHelper;

final class GameTestSupport {
    private GameTestSupport() {
    }

    static void withDescriptors(
            GameTestHelper helper,
            List<ProviderDescriptor> descriptors,
            Runnable body
    ) {
        GrassRandomTickBridge.clearStateForTests(helper.getLevel());
        try {
            BridgeRuntime.runWithDescriptors(descriptors, body);
        } finally {
            GrassRandomTickBridge.clearStateForTests(helper.getLevel());
        }
    }
}
