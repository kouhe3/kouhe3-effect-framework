package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import io.github.kouhe3.effectframework.fabric.bridge.ContainerChangedBridge;
import io.github.kouhe3.effectframework.fabric.state.FabricStateStore;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import module java.base;

public final class ContainerGameTests {
    private static final String PLAYER_INVENTORY = "minecraft:player_inventory";

    @GameTest
    public void playerInventoryStateSurvivesMovementAndUsesEntityScope(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.CONTAINER_CHANGED,
                PLAYER_INVENTORY,
                SlotMode.FOLD,
                PlayerInventoryStatefulRule.class.getName()
        )), () -> {
            BlockPos posA = new BlockPos(0, 4, 0);
            BlockPos posB = new BlockPos(0, 4, 2);
            BlockPos posC = new BlockPos(0, 4, 4);
            BlockPos targetA = posA.offset(1, 0, 0);
            BlockPos targetB = posB.offset(1, 0, 0);
            BlockPos targetC = posC.offset(1, 0, 0);
            for (BlockPos pos : List.of(posA, posB, posC, targetA, targetB, targetC)) {
                helper.setBlock(pos, Blocks.AIR);
            }

            Player first = helper.makeMockPlayer(GameType.CREATIVE);
            placePlayer(helper, first, posA);
            first.getInventory().setItem(0, new ItemStack(Items.DIAMOND));
            helper.assertBlock(targetA, block -> block == Blocks.STONE,
                    block -> Component.literal("first inventory event should apply stone, got " + block));

            placePlayer(helper, first, posB);
            first.getInventory().setItem(0, new ItemStack(Items.EMERALD));
            helper.assertBlock(targetB, block -> block == Blocks.DIAMOND_BLOCK,
                    block -> Component.literal("moved player should keep state and apply diamond block, got " + block));
            helper.assertBlock(targetA, block -> block == Blocks.STONE,
                    block -> Component.literal("previous player position target should remain stone, got " + block));

            Player second = helper.makeMockPlayer(GameType.CREATIVE);
            placePlayer(helper, second, posC);
            second.getInventory().setItem(0, new ItemStack(Items.STONE));
            helper.assertBlock(targetC, block -> block == Blocks.STONE,
                    block -> Component.literal("second player should start with independent state, got " + block));

            String dimension = helper.getLevel().dimension().identifier().toString();
            String scope = "provider:" + PlayerInventoryStatefulRule.class.getName();
            FabricStateStore store = FabricStateStore.forServer(helper.getLevel().getServer());
            Map<String, String> firstState = store.snapshotEntity(dimension, first.getStringUUID(), scope);
            helper.assertTrue("2".equals(firstState.get(PlayerInventoryStatefulRule.COUNTER.id())),
                    "first player should have entity-scoped counter 2, got " + firstState);
            Map<String, String> secondState = store.snapshotEntity(dimension, second.getStringUUID(), scope);
            helper.assertTrue("1".equals(secondState.get(PlayerInventoryStatefulRule.COUNTER.id())),
                    "second player should have independent counter 1, got " + secondState);
            helper.assertTrue(store.snapshot(dimension, corePos(helper, posA), scope).isEmpty(),
                    "player inventory state must not be stored at the old player block position");
            helper.assertTrue(store.snapshot(dimension, corePos(helper, posB), scope).isEmpty(),
                    "player inventory state must not be stored at the new player block position");
            helper.succeed();
        });
    }

    @GameTest
    public void playerInventoryClearContentAndRemoveItemUseEntityState(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.CONTAINER_CHANGED,
                PLAYER_INVENTORY,
                SlotMode.FOLD,
                ContainerMutationMarkerRule.class.getName()
        )), () -> {
            BlockPos playerPos = new BlockPos(0, 4, 0);
            BlockPos setTarget = playerPos.offset(2, 0, 0);
            BlockPos clearTarget = playerPos.offset(3, 0, 0);
            helper.setBlock(playerPos, Blocks.AIR);
            helper.setBlock(setTarget, Blocks.AIR);
            helper.setBlock(clearTarget, Blocks.AIR);
            Player player = helper.makeMockPlayer(GameType.CREATIVE);
            placePlayer(helper, player, playerPos);

            player.getInventory().setItem(0, new ItemStack(Items.STONE));
            player.getInventory().setItem(1, new ItemStack(Items.DIRT));
            helper.assertBlock(setTarget, block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("setItem should apply gold block, got " + block));
            helper.assertBlock(clearTarget, block -> block == Blocks.AIR,
                    block -> Component.literal("clear target should be air before clearing, got " + block));

            player.getInventory().clearContent();
            helper.assertTrue(player.getInventory().isEmpty(), "clearContent should empty player inventory");
            helper.assertBlock(clearTarget, block -> block == Blocks.EMERALD_BLOCK,
                    block -> Component.literal("clearContent should dispatch clear events, got " + block));

            String dimension = helper.getLevel().dimension().identifier().toString();
            String scope = "provider:" + ContainerMutationMarkerRule.class.getName();
            FabricStateStore store = FabricStateStore.forServer(helper.getLevel().getServer());
            Map<String, String> cleared = store.snapshotEntity(dimension, player.getStringUUID(), scope);
            helper.assertTrue("4".equals(cleared.get(ContainerMutationMarkerRule.EVENTS.id())),
                    "two setItem and two clearContent slot events should be entity-scoped, got " + cleared);

            player.getInventory().setItem(0, new ItemStack(Items.STONE));
            ItemStack stack = player.getInventory().getItem(0);
            player.getInventory().removeItem(stack);
            helper.assertTrue(player.getInventory().isEmpty(), "removeItem(ItemStack) should remove the stack");
            Map<String, String> afterRemove = store.snapshotEntity(dimension, player.getStringUUID(), scope);
            helper.assertTrue("6".equals(afterRemove.get(ContainerMutationMarkerRule.EVENTS.id())),
                    "removeItem(ItemStack) should dispatch one event and keep entity scope, got " + afterRemove);
            helper.succeed();
        });
    }

    @GameTest
    public void blockContainersCoverFurnaceHopperAndClearContent(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(
                new ProviderDescriptor(
                        Slots.CONTAINER_CHANGED,
                        "minecraft:furnace",
                        SlotMode.FOLD,
                        ContainerMutationMarkerRule.class.getName()
                ),
                new ProviderDescriptor(
                        Slots.CONTAINER_CHANGED,
                        "minecraft:hopper",
                        SlotMode.FOLD,
                        ContainerMutationMarkerRule.class.getName()
                ),
                new ProviderDescriptor(
                        Slots.CONTAINER_CHANGED,
                        "minecraft:chest",
                        SlotMode.FOLD,
                        ContainerMutationMarkerRule.class.getName()
                )
        ), () -> {
            BlockPos furnacePos = new BlockPos(0, 1, 0);
            BlockPos hopperPos = new BlockPos(0, 1, 2);
            BlockPos chestPos = new BlockPos(0, 1, 4);
            helper.setBlock(furnacePos, Blocks.FURNACE);
            helper.setBlock(hopperPos, Blocks.HOPPER);
            helper.setBlock(chestPos, Blocks.CHEST);
            for (BlockPos pos : List.of(furnacePos, hopperPos, chestPos)) {
                helper.setBlock(pos.offset(2, 0, 0), Blocks.AIR);
                helper.setBlock(pos.offset(3, 0, 0), Blocks.AIR);
            }

            AbstractFurnaceBlockEntity furnace =
                    helper.getBlockEntity(furnacePos, AbstractFurnaceBlockEntity.class);
            furnace.setItem(0, new ItemStack(Items.STONE));
            helper.assertBlock(furnacePos.offset(2, 0, 0), block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("furnace setItem should apply gold block, got " + block));
            helper.assertBlock(furnacePos.offset(3, 0, 0), block -> block == Blocks.AIR,
                    block -> Component.literal("furnace clear target should remain air, got " + block));

            HopperBlockEntity hopper = helper.getBlockEntity(hopperPos, HopperBlockEntity.class);
            hopper.setItem(0, new ItemStack(Items.STONE));
            helper.assertBlock(hopperPos.offset(2, 0, 0), block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("hopper setItem should apply gold block, got " + block));
            ItemStack removed = hopper.removeItem(0, 1);
            helper.assertTrue(removed.getCount() == 1 && hopper.isEmpty(),
                    "hopper removeItem should remove the stack, removed count=" + removed.getCount());
            helper.assertBlock(hopperPos.offset(3, 0, 0), block -> block == Blocks.EMERALD_BLOCK,
                    block -> Component.literal("hopper removeItem should apply emerald block, got " + block));

            BaseContainerBlockEntity chest = helper.getBlockEntity(chestPos, BaseContainerBlockEntity.class);
            chest.setItem(0, new ItemStack(Items.STONE));
            chest.setItem(1, new ItemStack(Items.DIRT));
            helper.assertBlock(chestPos.offset(2, 0, 0), block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("chest setItem should apply gold block, got " + block));
            chest.clearContent();
            helper.assertTrue(chest.isEmpty(), "chest clearContent should empty the container");
            helper.assertBlock(chestPos.offset(3, 0, 0), block -> block == Blocks.EMERALD_BLOCK,
                    block -> Component.literal("chest clearContent should dispatch clear events, got " + block));

            String dimension = helper.getLevel().dimension().identifier().toString();
            String scope = "provider:" + ContainerMutationMarkerRule.class.getName();
            FabricStateStore store = FabricStateStore.forServer(helper.getLevel().getServer());
            helper.assertTrue("1".equals(store.snapshot(dimension, corePos(helper, furnacePos), scope)
                            .get(ContainerMutationMarkerRule.EVENTS.id())),
                    "furnace should record one setItem event");
            helper.assertTrue("2".equals(store.snapshot(dimension, corePos(helper, hopperPos), scope)
                            .get(ContainerMutationMarkerRule.EVENTS.id())),
                    "hopper should record setItem and removeItem events");
            helper.assertTrue("4".equals(store.snapshot(dimension, corePos(helper, chestPos), scope)
                            .get(ContainerMutationMarkerRule.EVENTS.id())),
                    "chest should record two setItem and two clearContent events");
            helper.succeed();
        });
    }

    @GameTest
    public void entityContainersCoverMinecartHopperAndChestWithEntityScope(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(
                new ProviderDescriptor(
                        Slots.CONTAINER_CHANGED,
                        "minecraft:hopper_minecart",
                        SlotMode.FOLD,
                        ContainerMutationMarkerRule.class.getName()
                ),
                new ProviderDescriptor(
                        Slots.CONTAINER_CHANGED,
                        "minecraft:chest_minecart",
                        SlotMode.FOLD,
                        ContainerMutationMarkerRule.class.getName()
                )
        ), () -> {
            BlockPos hopperPos = new BlockPos(0, 1, 0);
            BlockPos hopperSetTarget = hopperPos.offset(2, 0, 0);
            BlockPos hopperClearTarget = hopperPos.offset(3, 0, 0);
            BlockPos movedPos = new BlockPos(0, 1, 2);
            BlockPos movedSetTarget = movedPos.offset(2, 0, 0);
            BlockPos chestPos = new BlockPos(0, 1, 4);
            BlockPos chestSetTarget = chestPos.offset(2, 0, 0);
            BlockPos chestClearTarget = chestPos.offset(3, 0, 0);
            for (BlockPos pos : List.of(
                    hopperSetTarget, hopperClearTarget, movedSetTarget, chestSetTarget, chestClearTarget)) {
                helper.setBlock(pos, Blocks.AIR);
            }

            MinecartHopper hopper = helper.spawn(EntityTypes.HOPPER_MINECART, hopperPos);
            hopper.setNoGravity(true);
            hopper.setItem(0, new ItemStack(Items.STONE));
            helper.assertBlock(hopperSetTarget, block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("hopper minecart setItem should apply gold block, got " + block));
            helper.assertBlock(hopperClearTarget, block -> block == Blocks.AIR,
                    block -> Component.literal("hopper minecart clear target should remain air, got " + block));
            ItemStack removed = hopper.removeItem(0, 1);
            helper.assertTrue(removed.getCount() == 1 && hopper.isEmpty(),
                    "hopper minecart removeItem should remove the stack, removed count=" + removed.getCount());
            helper.assertBlock(hopperClearTarget, block -> block == Blocks.EMERALD_BLOCK,
                    block -> Component.literal("hopper minecart removeItem should apply emerald block, got " + block));

            net.minecraft.core.BlockPos absoluteMoved = helper.absolutePos(movedPos);
            hopper.setPos(absoluteMoved.getX() + 0.5, absoluteMoved.getY(), absoluteMoved.getZ() + 0.5);
            hopper.setItem(1, new ItemStack(Items.DIRT));
            helper.assertBlock(movedSetTarget, block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("moved hopper minecart should keep entity state, got " + block));

            MinecartChest chest = helper.spawn(EntityTypes.CHEST_MINECART, chestPos);
            chest.setNoGravity(true);
            chest.setItem(0, new ItemStack(Items.STONE));
            chest.setItem(1, new ItemStack(Items.DIRT));
            helper.assertBlock(chestSetTarget, block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("chest minecart setItem should apply gold block, got " + block));
            chest.clearContent();
            helper.assertTrue(chest.isEmpty(), "chest minecart clearContent should empty the container");
            helper.assertBlock(chestClearTarget, block -> block == Blocks.EMERALD_BLOCK,
                    block -> Component.literal("chest minecart clearContent should apply emerald block, got " + block));

            String dimension = helper.getLevel().dimension().identifier().toString();
            String scope = "provider:" + ContainerMutationMarkerRule.class.getName();
            FabricStateStore store = FabricStateStore.forServer(helper.getLevel().getServer());
            helper.assertTrue("3".equals(store.snapshotEntity(dimension, hopper.getStringUUID(), scope)
                            .get(ContainerMutationMarkerRule.EVENTS.id())),
                    "hopper minecart should record setItem, removeItem, and moved setItem events");
            helper.assertTrue(store.snapshot(dimension, corePos(helper, hopperPos), scope).isEmpty(),
                    "entity container state must not be stored at block positions");
            helper.assertTrue("4".equals(store.snapshotEntity(dimension, chest.getStringUUID(), scope)
                            .get(ContainerMutationMarkerRule.EVENTS.id())),
                    "chest minecart should record two setItem and two clearContent events");
            helper.succeed();
        });
    }

    @GameTest
    public void simpleContainerBindingDispatchesChanges(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.CONTAINER_CHANGED,
                "minecraft:simple_container",
                SlotMode.FOLD,
                ContainerMutationMarkerRule.class.getName()
        )), () -> {
            BlockPos pos = new BlockPos(0, 4, 0);
            BlockPos setTarget = pos.offset(2, 0, 0);
            BlockPos clearTarget = pos.offset(3, 0, 0);
            helper.setBlock(setTarget, Blocks.AIR);
            helper.setBlock(clearTarget, Blocks.AIR);
            SimpleContainer container = new SimpleContainer(2);
            ContainerChangedBridge.bindSimpleContainer(
                    container,
                    helper.getLevel(),
                    helper.absolutePos(pos),
                    "minecraft:simple_container",
                    null
            );
            try {
                container.setItem(0, new ItemStack(Items.STONE));
                container.setItem(1, new ItemStack(Items.DIRT));
                helper.assertBlock(setTarget, block -> block == Blocks.GOLD_BLOCK,
                        block -> Component.literal("SimpleContainer setItem should apply gold block, got " + block));
                container.clearContent();
                helper.assertTrue(container.isEmpty(), "SimpleContainer clearContent should empty the container");
                helper.assertBlock(clearTarget, block -> block == Blocks.EMERALD_BLOCK,
                        block -> Component.literal("SimpleContainer clearContent should apply emerald block, got " + block));
                container.setItem(0, new ItemStack(Items.STONE));
                ItemStack removed = container.removeItem(0, 1);
                helper.assertTrue(removed.getCount() == 1 && container.isEmpty(),
                        "SimpleContainer removeItem should remove the stack, removed count=" + removed.getCount());

                String dimension = helper.getLevel().dimension().identifier().toString();
                String scope = "provider:" + ContainerMutationMarkerRule.class.getName();
                FabricStateStore store = FabricStateStore.forServer(helper.getLevel().getServer());
                helper.assertTrue("6".equals(store.snapshot(dimension, corePos(helper, pos), scope)
                                .get(ContainerMutationMarkerRule.EVENTS.id())),
                        "SimpleContainer should record two setItem, two clearContent, setItem, and removeItem events");
            } finally {
                ContainerChangedBridge.unbindSimpleContainer(container);
            }
            helper.succeed();
        });
    }

    private static void placePlayer(GameTestHelper helper, Player player, BlockPos pos) {
        net.minecraft.core.BlockPos absolute = helper.absolutePos(pos);
        player.setPos(absolute.getX() + 0.5, absolute.getY(), absolute.getZ() + 0.5);
    }

    private static io.github.kouhe3.effectframework.api.BlockPos corePos(GameTestHelper helper, BlockPos pos) {
        net.minecraft.core.BlockPos absolute = helper.absolutePos(pos);
        return new io.github.kouhe3.effectframework.api.BlockPos(
                absolute.getX(), absolute.getY(), absolute.getZ());
    }
}
