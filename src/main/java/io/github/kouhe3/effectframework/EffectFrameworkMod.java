package io.github.kouhe3.effectframework;

import io.github.kouhe3.effectframework.fabric.ContentRegistrar;
import io.github.kouhe3.effectframework.runtime.BridgeRuntime;
import io.github.kouhe3.effectframework.runtime.ContentRegistry;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class EffectFrameworkMod implements ModInitializer {
    public static final String MOD_ID = "kouhe3_effect_framework";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ContentRegistrar.registerAll();
        LOGGER.info("kouhe3 effect framework initialized ({} verified provider(s))",
                BridgeRuntime.descriptors().size());
        LOGGER.info("kouhe3 effect framework registered {} declared content item(s)",
                ContentRegistry.descriptors().size());
    }
}
