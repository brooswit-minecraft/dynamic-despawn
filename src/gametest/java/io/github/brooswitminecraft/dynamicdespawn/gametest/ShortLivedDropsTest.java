package io.github.brooswitminecraft.dynamicdespawn.gametest;

import io.github.brooswitminecraft.dynamicdespawn.api.ShortLivedDrops;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Short-lived drops, and ordinary ones beside them, in a real level. */
@Mod(ShortLivedDropsTest.ID)
@EventBusSubscriber(modid = ShortLivedDropsTest.ID)
@GameTestHolder(ShortLivedDropsTest.ID)
@PrefixGameTestTemplate(false)
public final class ShortLivedDropsTest {
    static final String ID = "dynamicdespawngametest";
    private static final String EXTEND = "extend";
    private static final BlockPos MIDDLE = new BlockPos(4, 1, 4);

    /** Another mod that wants to keep the items it tagged. */
    @SubscribeEvent
    public static void extend(ItemExpireEvent event) {
        if (event.getEntity().getTags().contains(EXTEND)) event.addExtraLife(6000);
    }

    @GameTest(template = "empty")
    public static void goneOnItsTickWithNoBlock(GameTestHelper test) {
        floor(test);
        ItemEntity item = shortLived(test, MIDDLE, new ItemStack(Items.GOLD_BLOCK, 3), 30);
        test.runAfterDelay(20, () -> test.assertFalse(item.isRemoved(), "gone too early"));
        test.runAfterDelay(40, () -> {
            goneAfter(test, 30, item);
            nothingPlaced(test);
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void ordinaryBlockItemStillPlacesOneAndKeepsTheRest(GameTestHelper test) {
        floor(test);
        ItemEntity item = ordinary(test, MIDDLE, new ItemStack(Items.GOLD_BLOCK, 3));
        item.lifespan = 30;
        test.runAfterDelay(40, () -> {
            test.assertBlockPresent(Blocks.GOLD_BLOCK, MIDDLE);
            test.assertFalse(item.isRemoved(), "the rest of the stack is gone");
            test.assertTrue(item.getItem().getCount() == 2, "not exactly one was used: " + item.getItem());
            test.assertTrue(item.lifespan == 6030, "the rest did not get a new cycle: " + item.lifespan);
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void usesNoBarrelWhileAnOrdinaryItemDoes(GameTestHelper test) {
        floor(test);
        BlockPos barrel = new BlockPos(1, 1, 1);
        test.setBlock(barrel, Blocks.BARREL);
        ItemEntity stick = shortLived(test, MIDDLE, new ItemStack(Items.STICK), 20);
        ItemEntity feather = ordinary(test, new BlockPos(6, 1, 6), new ItemStack(Items.FEATHER));
        feather.lifespan = 20;
        test.runAfterDelay(30, () -> {
            goneAfter(test, 20, stick);
            test.assertTrue(feather.isRemoved(), "the ordinary item is still there");
            RandomizableContainerBlockEntity storage = test.getBlockEntity(barrel);
            test.assertTrue(storage.countItem(Items.FEATHER) == 1, "the ordinary item was not stored");
            test.assertTrue(storage.countItem(Items.STICK) == 0, "the short-lived item was stored");
            test.setBlock(barrel, Blocks.AIR);
            nothingPlaced(test);
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void mergesWithNothing(GameTestHelper test) {
        floor(test);
        BlockPos pair = new BlockPos(1, 1, 1);
        BlockPos mixed = new BlockPos(7, 1, 1);
        BlockPos plain = new BlockPos(4, 1, 7);
        ItemEntity first = shortLived(test, pair, new ItemStack(Items.DIAMOND), 60);
        ItemEntity second = shortLived(test, pair, new ItemStack(Items.DIAMOND), 90);
        ItemEntity beside = shortLived(test, mixed, new ItemStack(Items.DIAMOND), 60);
        ItemEntity neighbor = ordinary(test, mixed, new ItemStack(Items.DIAMOND));
        List<ItemEntity> control = List.of(ordinary(test, plain, new ItemStack(Items.DIAMOND)),
            ordinary(test, plain, new ItemStack(Items.DIAMOND)));
        test.runAfterDelay(50, () -> {
            for (ItemEntity item : List.of(first, second, beside, neighbor)) {
                test.assertTrue(!item.isRemoved() && item.getItem().getCount() == 1, "merged: " + item);
            }
            test.assertTrue(control.stream().filter(ItemEntity::isRemoved).count() == 1
                && control.stream().anyMatch(item -> !item.isRemoved() && item.getItem().getCount() == 2),
                "two ordinary items did not merge, so this test shows nothing");
        });
        test.runAfterDelay(95, () -> {
            goneAfter(test, 60, first);
            goneAfter(test, 90, second);
            goneAfter(test, 60, beside);
            test.assertTrue(!neighbor.isRemoved() && neighbor.getItem().getCount() == 1 && neighbor.lifespan == 6000,
                "the ordinary item was changed: " + neighbor);
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void keepsItsTimeWhenSavedAndLoaded(GameTestHelper test) {
        floor(test);
        ItemEntity before = shortLived(test, MIDDLE, new ItemStack(Items.GOLD_BLOCK, 2), 40);
        ItemEntity after = new ItemEntity(EntityType.ITEM, test.getLevel());
        test.runAfterDelay(15, () -> {
            CompoundTag saved = before.saveWithoutId(new CompoundTag());
            before.discard();
            after.load(saved);
            test.assertTrue(ShortLivedDrops.isShortLived(after), "loaded as an ordinary item");
            test.assertFalse(ShortLivedDrops.makeShortLived(after, 1000), "loading allowed a second life");
            test.assertTrue(test.getLevel().addFreshEntity(after), "not added");
        });
        test.runAfterDelay(50, () -> {
            goneAfter(test, 40 - before.tickCount, after);
            nothingPlaced(test);
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void hopperGetsAnOrdinaryStack(GameTestHelper test) {
        floor(test);
        test.setBlock(MIDDLE, Blocks.HOPPER);
        ItemEntity item = shortLived(test, MIDDLE.above(), new ItemStack(Items.GOLD_BLOCK, 2), 60);
        test.runAfterDelay(40, () -> {
            test.assertTrue(item.isRemoved(), "the hopper did not take it");
            RandomizableContainerBlockEntity hopper = test.getBlockEntity(MIDDLE);
            test.assertTrue(ItemStack.matches(hopper.getItem(0), new ItemStack(Items.GOLD_BLOCK, 2)),
                "not an ordinary stack: " + hopper.getItem(0));
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void playerGetsAnOrdinaryStack(GameTestHelper test) {
        floor(test);
        ItemEntity item = shortLived(test, MIDDLE, new ItemStack(Items.GOLD_BLOCK, 2), 60);
        Player player = test.makeMockPlayer(GameType.SURVIVAL);
        item.setNoPickUpDelay();
        item.playerTouch(player);
        ItemStack held = player.getInventory().getItem(0);
        test.assertTrue(item.isRemoved(), "still on the floor");
        test.assertTrue(ItemStack.matches(held, new ItemStack(Items.GOLD_BLOCK, 2)), "not an ordinary stack: " + held);
        ItemEntity again = ordinary(test, MIDDLE, held.copy());
        test.assertTrue(!ShortLivedDrops.isShortLived(again) && again.getAge() == 0 && again.lifespan == 6000,
            "dropped again it is not an ordinary item");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void nothingExtendsItsTime(GameTestHelper test) {
        floor(test);
        ItemEntity item = shortLived(test, MIDDLE, new ItemStack(Items.GOLD_BLOCK), 20);
        item.addTag(EXTEND);
        test.assertFalse(ShortLivedDrops.makeShortLived(item, 1000), "a second call extended it");
        ItemEntity control = ordinary(test, new BlockPos(1, 1, 1), new ItemStack(Items.FEATHER, 2));
        test.runAfterDelay(30, () -> {
            goneAfter(test, 20, item);
            nothingPlaced(test);
            test.assertFalse(control.isRemoved(), "an ordinary item is gone");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void refusesATimeOutOfRange(GameTestHelper test) {
        ItemEntity item = new ItemEntity(EntityType.ITEM, test.getLevel());
        for (int ticks : new int[] {Integer.MIN_VALUE, -1, 0, ShortLivedDrops.MAX_TICKS + 1}) {
            try {
                ShortLivedDrops.makeShortLived(item, ticks);
            } catch (IllegalArgumentException expected) {
                test.assertFalse(ShortLivedDrops.isShortLived(item), "refused and still marked");
                continue;
            }
            test.fail("accepted " + ticks);
        }
        test.assertTrue(ShortLivedDrops.makeShortLived(item, ShortLivedDrops.MAX_TICKS), "refused the longest life");
        test.succeed();
    }

    private static ItemEntity shortLived(GameTestHelper test, BlockPos at, ItemStack stack, int ticks) {
        ItemEntity item = at(test, at, stack);
        test.assertTrue(ShortLivedDrops.makeShortLived(item, ticks), "refused");
        test.assertTrue(test.getLevel().addFreshEntity(item), "not added");
        return item;
    }

    private static ItemEntity ordinary(GameTestHelper test, BlockPos at, ItemStack stack) {
        ItemEntity item = at(test, at, stack);
        test.assertTrue(test.getLevel().addFreshEntity(item), "not added");
        return item;
    }

    private static ItemEntity at(GameTestHelper test, BlockPos at, ItemStack stack) {
        Vec3 position = Vec3.atBottomCenterOf(test.absolutePos(at));
        return new ItemEntity(test.getLevel(), position.x, position.y, position.z, stack, 0, 0, 0);
    }

    private static void goneAfter(GameTestHelper test, int ticks, ItemEntity item) {
        test.assertTrue(item.isRemoved(), "still there after " + item.tickCount + " ticks");
        test.assertTrue(item.tickCount == ticks, "gone after " + item.tickCount + " ticks and not " + ticks);
    }

    private static void floor(GameTestHelper test) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) test.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    private static void nothingPlaced(GameTestHelper test) {
        for (BlockPos at : BlockPos.betweenClosed(0, 1, 0, 8, 4, 8)) {
            Block block = test.getBlockState(at).getBlock();
            test.assertTrue(block == Blocks.AIR, "placed " + block + " at " + at);
        }
    }
}
