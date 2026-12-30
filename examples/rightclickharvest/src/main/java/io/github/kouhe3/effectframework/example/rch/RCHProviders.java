package io.github.kouhe3.effectframework.example.rch;

import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.BlockUseItemRule;
import io.github.kouhe3.effectframework.api.BlockUseRule;
import io.github.kouhe3.effectframework.api.Provides;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;

/// Bridge-managed providers for the RightClickHarvest targets. Class selectors cover vanilla and
/// modded subclasses, and all behavior stays in [RCHRules].
public final class RCHProviders {
    private RCHProviders() {
    }

    public abstract static class UseBase implements BlockUseRule {
        @Override
        public RuleResult apply(BlockTickContext context) {
            return RCHRules.handle(context);
        }
    }

    public abstract static class UseItemBase implements BlockUseItemRule {
        @Override
        public RuleResult apply(BlockTickContext context) {
            return RCHRules.handle(context);
        }
    }

    @Provides(slot = Slots.BLOCK_USE, target = "class:net.minecraft.world.level.block.CropBlock", mode = SlotMode.FOLD)
    public static final class CropUse extends UseBase {
    }

    @Provides(slot = Slots.BLOCK_USE_ITEM, target = "class:net.minecraft.world.level.block.CropBlock", mode = SlotMode.FOLD)
    public static final class CropUseItem extends UseItemBase {
    }

    @Provides(slot = Slots.BLOCK_USE, target = "class:net.minecraft.world.level.block.CocoaBlock", mode = SlotMode.FOLD)
    public static final class CocoaUse extends UseBase {
    }

    @Provides(slot = Slots.BLOCK_USE_ITEM, target = "class:net.minecraft.world.level.block.CocoaBlock", mode = SlotMode.FOLD)
    public static final class CocoaUseItem extends UseItemBase {
    }

    @Provides(slot = Slots.BLOCK_USE, target = "class:net.minecraft.world.level.block.NetherWartBlock", mode = SlotMode.FOLD)
    public static final class NetherWartUse extends UseBase {
    }

    @Provides(slot = Slots.BLOCK_USE_ITEM, target = "class:net.minecraft.world.level.block.NetherWartBlock", mode = SlotMode.FOLD)
    public static final class NetherWartUseItem extends UseItemBase {
    }

    @Provides(slot = Slots.BLOCK_USE, target = "class:net.minecraft.world.level.block.SugarCaneBlock", mode = SlotMode.FOLD)
    public static final class SugarCaneUse extends UseBase {
    }

    @Provides(slot = Slots.BLOCK_USE_ITEM, target = "class:net.minecraft.world.level.block.SugarCaneBlock", mode = SlotMode.FOLD)
    public static final class SugarCaneUseItem extends UseItemBase {
    }

    @Provides(slot = Slots.BLOCK_USE, target = "class:net.minecraft.world.level.block.CactusBlock", mode = SlotMode.FOLD)
    public static final class CactusUse extends UseBase {
    }

    @Provides(slot = Slots.BLOCK_USE_ITEM, target = "class:net.minecraft.world.level.block.CactusBlock", mode = SlotMode.FOLD)
    public static final class CactusUseItem extends UseItemBase {
    }
}
