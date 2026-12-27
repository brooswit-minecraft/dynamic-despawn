package io.github.brooswitminecraft.dynamicdespawn.api;

import net.minecraft.world.entity.item.ItemEntity;

/**
 * Lets another mod give one dropped item a short life that ends in nothing.
 *
 * <p>When its time is up the whole stack is gone: Dynamic Despawn places no block, uses no barrel and gives no
 * remainder another cycle. Every item that is not passed to {@link #makeShortLived} keeps the ordinary behavior.
 *
 * <p>The choice belongs to the dropped entity, not to the stack in it. Whoever collects it, by hand or by
 * hopper, gets a plain stack, and dropping that again is an ordinary drop.
 */
public final class ShortLivedDrops {
    /** The longest life, in ticks. */
    public static final int MAX_TICKS = 24000;

    /** From this age on vanilla neither merges an item into another nor another into it. */
    private static final int UNMERGEABLE_AGE = 6000;
    private static final String MARK = "dynamicdespawn:short_lived";

    private ShortLivedDrops() {}

    /**
     * Gives the item {@code ticks} ticks to live, counted while it is ticking in a loaded chunk and saved with
     * it. Call it before adding the item to the level, so that nothing can merge with it first.
     *
     * @return false, with nothing changed, if the item is short-lived already: its time cannot be extended
     */
    public static boolean makeShortLived(ItemEntity item, int ticks) {
        if (ticks < 1 || ticks > MAX_TICKS) {
            throw new IllegalArgumentException("ticks must be from 1 to " + MAX_TICKS + ": " + ticks);
        }
        if (isShortLived(item)) {
            return false;
        }
        item.getPersistentData().putBoolean(MARK, true);
        item.age = UNMERGEABLE_AGE;
        item.lifespan = UNMERGEABLE_AGE + ticks;
        return true;
    }

    public static boolean isShortLived(ItemEntity item) {
        return item.getPersistentData().getBoolean(MARK);
    }
}
