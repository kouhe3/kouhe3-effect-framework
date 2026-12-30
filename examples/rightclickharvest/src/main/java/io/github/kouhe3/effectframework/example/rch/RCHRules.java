package io.github.kouhe3.effectframework.example.rch;

import io.github.kouhe3.effectframework.api.BlockEvent;
import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.BlockSnapshot;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.ItemSnapshot;
import io.github.kouhe3.effectframework.api.PlayerSnapshot;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.RuleRandom;
import module java.base;

/// Pure rule implementation of RightClickHarvest's default server-side interaction behavior.
/// Targets are class selectors (so modded subclasses match) and behavior is driven only by
/// snapshots: block state properties/options/classes and item tags/components.
final class RCHRules {
    private static final String AIR = "minecraft:air";
    private static final String CROP_BLOCK = "net.minecraft.world.level.block.CropBlock";
    private static final String COCOA_BLOCK = "net.minecraft.world.level.block.CocoaBlock";
    private static final String NETHER_WART_BLOCK = "net.minecraft.world.level.block.NetherWartBlock";
    private static final String SUGAR_CANE_BLOCK = "net.minecraft.world.level.block.SugarCaneBlock";
    private static final String CACTUS_BLOCK = "net.minecraft.world.level.block.CactusBlock";

    private RCHRules() {
    }

    static RuleResult handle(BlockTickContext context) {
        BlockEvent event = context.event();
        if (event.sneaking()) {
            return RuleResult.empty();
        }
        if (!event.hand().isEmpty() && !event.hand().equals("MAIN_HAND")) {
            return RuleResult.empty();
        }

        RCHConfig config = RCHConfig.from(context.config());
        BlockSnapshot self = context.self();
        if (self.hasTag("rightclickharvest:blacklist")) {
            return RuleResult.empty();
        }
        PlayerSnapshot player = event.player();
        if (config.hungerLevel() != RCHConfig.HungerLevel.NONE
                && !player.infiniteMaterials()
                && player.foodLevel() <= 0) {
            return RuleResult.empty();
        }
        if (config.experienceType() == RCHConfig.ExperienceType.COST
                && !player.infiniteMaterials()
                && player.experienceLevel() < 2) {
            return RuleResult.empty();
        }
        ItemSnapshot item = event.item();
        boolean hoe = isHoe(item);
        if (config.requireHoe()
                && !self.hasTag("rightclickharvest:hoe_never_required")
                && !hoe) {
            return RuleResult.empty();
        }
        List<Effect> effects = new ArrayList<>();

        if (isCropLike(self)) {
            if (!isMature(self)) {
                return RuleResult.empty();
            }
            int radius = config.harvestInRadius()
                    && !self.hasTag("rightclickharvest:radius_harvest_blacklist")
                    ? radiusFor(item)
                    : 0;
            int harvested = 0;
            if (radius > 0) {
                boolean circle = isCircleTier(item);
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (dx == 0 && dz == 0) {
                            continue;
                        }
                        if (circle && Math.abs(dx) + Math.abs(dz) > radius) {
                            continue;
                        }
                        BlockPos neighborPos = context.pos().offset(dx, 0, dz);
                        BlockSnapshot neighbor = context.world().blockAt(neighborPos);
                        if (isRadiusHarvestable(neighbor)) {
                            addHarvestEffects(
                                    neighborPos, neighbor, item, config, context.random(), effects);
                            harvested++;
                        }
                    }
                }
            }
            addHarvestEffects(context.pos(), self, item, config, context.random(), effects);
            harvested++;
            if (hoe) {
                effects.add(Effect.damageTool(harvested));
            }
            return RuleResult.of(effects).withCancel();
        }

        if (self.isClass(SUGAR_CANE_BLOCK) || self.isClass(CACTUS_BLOCK)) {
            if ("UP".equals(event.hitFace())
                    && ((self.isClass(SUGAR_CANE_BLOCK) && "minecraft:sugar_cane".equals(item.itemId()))
                    || (self.isClass(CACTUS_BLOCK) && "minecraft:cactus".equals(item.itemId())))) {
                return RuleResult.empty();
            }
            String blockId = self.block().id();
            BlockPos bottom = context.pos();
            while (context.world().blockAt(bottom.offset(0, -1, 0)).block().id().equals(blockId)) {
                bottom = bottom.offset(0, -1, 0);
            }
            BlockPos breakPos = bottom.above();
            if (!context.world().blockAt(breakPos).block().id().equals(blockId)) {
                return RuleResult.empty();
            }
            effects.add(Effect.dropLoot(breakPos, false));
            effects.add(Effect.setBlock(breakPos, BlockKey.of(AIR)));
            addHarvestMetadataEffects(self, item, config, context.random(), effects);
            if (hoe) {
                effects.add(Effect.damageTool(1));
            }
            return RuleResult.of(effects).withCancel();
        }

        return RuleResult.empty();
    }

    private static boolean isCropLike(BlockSnapshot snapshot) {
        return snapshot.isClass(CROP_BLOCK)
                || snapshot.isClass(COCOA_BLOCK)
                || snapshot.isClass(NETHER_WART_BLOCK);
    }

    private static boolean isCocoa(BlockSnapshot snapshot) {
        return snapshot.isClass(COCOA_BLOCK);
    }

    private static boolean isRadiusHarvestable(BlockSnapshot snapshot) {
        return !snapshot.hasTag("rightclickharvest:blacklist")
                && !snapshot.hasTag("rightclickharvest:radius_harvest_blacklist")
                && (snapshot.isClass(CROP_BLOCK)
                        || snapshot.isClass(COCOA_BLOCK)
                        || snapshot.isClass(NETHER_WART_BLOCK))
                && isMature(snapshot);
    }

    private static void addHarvestEffects(
            BlockPos pos,
            BlockSnapshot snapshot,
            ItemSnapshot item,
            RCHConfig config,
            RuleRandom random,
            List<Effect> effects
    ) {
        Map<String, String> replant = new LinkedHashMap<>(snapshot.properties());
        replant.put("age", replantAge(snapshot));
        effects.add(Effect.dropLoot(pos, true));
        effects.add(Effect.setBlockState(pos, snapshot.block(), replant));
        addHarvestMetadataEffects(snapshot, item, config, random, effects);
    }

    private static void addHarvestMetadataEffects(
            BlockSnapshot snapshot,
            ItemSnapshot item,
            RCHConfig config,
            RuleRandom random,
            List<Effect> effects
    ) {
        effects.add(Effect.awardStat("minecraft:block_mined", snapshot.block().id()));
        effects.add(Effect.awardStat(
                "minecraft:item_used",
                item.isEmpty() ? "minecraft:air" : item.itemId()));
        if (config.hungerLevel().modifier() > 0.0f) {
            effects.add(Effect.causeExhaustion(0.008f * config.hungerLevel().modifier()));
        }
        int experience = random.nextInt(3);
        if (experience > 0) {
            if (config.experienceType() == RCHConfig.ExperienceType.COST) {
                effects.add(Effect.changeExperience(-experience));
            } else if (config.experienceType() == RCHConfig.ExperienceType.REWARD) {
                effects.add(Effect.awardExperience(experience));
            }
        }
        String sound = snapshot.isClass(NETHER_WART_BLOCK)
                ? "minecraft:item.nether_wart.plant"
                : "minecraft:item.crop.plant";
        effects.add(Effect.playSound(sound, "PLAYERS", 1.0f, 1.0f));
    }

    private static String replantAge(BlockSnapshot snapshot) {
        List<String> options = snapshot.propertyOptions().get("age");
        if (options == null || options.isEmpty()) {
            return "0";
        }
        return minOption(options);
    }

    private static boolean isMature(BlockSnapshot snapshot) {
        String age = snapshot.properties().get("age");
        if (age == null) {
            return false;
        }
        List<String> options = snapshot.propertyOptions().get("age");
        if (options == null || options.isEmpty()) {
            return false;
        }
        return compareNumericOrLexicographic(age, maxOption(options)) >= 0;
    }

    private static String minOption(List<String> options) {
        String min = options.getFirst();
        for (String option : options) {
            if (compareNumericOrLexicographic(option, min) < 0) {
                min = option;
            }
        }
        return min;
    }

    private static String maxOption(List<String> options) {
        String max = options.getFirst();
        for (String option : options) {
            if (compareNumericOrLexicographic(option, max) > 0) {
                max = option;
            }
        }
        return max;
    }

    private static int compareNumericOrLexicographic(String left, String right) {
        try {
            return Integer.compare(Integer.parseInt(left), Integer.parseInt(right));
        } catch (NumberFormatException _) {
            return left.compareTo(right);
        }
    }

    private static boolean isHoe(ItemSnapshot item) {
        return item.hasTag("minecraft:hoes")
                || isLowTier(item)
                || isMidTier(item)
                || isHighTier(item)
                || "minecraft:hoe".equals(item.component("minecraft:block_transformer"));
    }

    private static boolean isLowTier(ItemSnapshot item) {
        return item.hasTag("rightclickharvest:low_tier_hoes");
    }

    private static boolean isMidTier(ItemSnapshot item) {
        return item.hasTag("rightclickharvest:mid_tier_hoes");
    }

    private static boolean isHighTier(ItemSnapshot item) {
        return item.hasTag("rightclickharvest:high_tier_hoes");
    }

    private static int radiusFor(ItemSnapshot item) {
        if (isHighTier(item)) {
            return 2;
        }
        if (isMidTier(item) || isLowTier(item)) {
            return 1;
        }
        return 0;
    }

    private static boolean isCircleTier(ItemSnapshot item) {
        return isHighTier(item) || isLowTier(item);
    }
}
