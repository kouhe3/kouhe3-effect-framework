package io.github.kouhe3.effectframework;

import io.github.kouhe3.effectframework.fabric.ContentRegistrar;
import io.github.kouhe3.effectframework.runtime.BridgeRuntime;
import io.github.kouhe3.effectframework.runtime.ConfigFiles;
import io.github.kouhe3.effectframework.runtime.ContentRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.Path;

public final class EffectFrameworkMod implements ModInitializer {
    public static final String MOD_ID = "kouhe3_effect_framework";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        Path configPath = FabricLoader.getInstance().getConfigDir().resolve("kouhe3-effect-framework.properties");
        try {
            BridgeRuntime.setConfig(ConfigFiles.loadProperties(configPath));
        } catch (IOException error) {
            throw new IllegalStateException("failed to load effect framework config " + configPath, error);
        }
        ContentRegistrar.registerAll();
        LOGGER.info("kouhe3 effect framework initialized ({} verified provider(s))",
                BridgeRuntime.descriptors().size());
        LOGGER.info("kouhe3 effect framework registered {} declared content item(s)",
                ContentRegistry.descriptors().size());
    }
}
