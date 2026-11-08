package net.emeraude.fairloot;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * One player's own copy of a loot container.
 *
 * <p>It is a {@link RandomizableContainer} so that vanilla's own {@code unpackLootTable} rolls the
 * loot into it — same parameters, same luck, same advancement trigger, whatever the Minecraft
 * version. Nothing else of the interface is used once the loot is in.
 */
public final class PersonalLoot extends SimpleContainer implements RandomizableContainer {

    private final Level level;
    private final BlockPos pos;
    private ResourceKey<LootTable> lootTable;
    private long lootTableSeed;

    /** Read back from disk: already rolled. */
    public PersonalLoot(int size) {
        this(size, null, BlockPos.ZERO, null, 0L);
    }

    /** To be rolled for a player, from the container at {@code pos}. */
    public PersonalLoot(int size, Level level, BlockPos pos, ResourceKey<LootTable> lootTable, long seed) {
        super(size);
        this.level = level;
        this.pos = pos;
        this.lootTable = lootTable;
        this.lootTableSeed = seed;
    }

    @Override
    public ResourceKey<LootTable> getLootTable() {
        return lootTable;
    }

    @Override
    public void setLootTable(ResourceKey<LootTable> lootTable) {
        this.lootTable = lootTable;
    }

    @Override
    public long getLootTableSeed() {
        return lootTableSeed;
    }

    @Override
    public void setLootTableSeed(long seed) {
        this.lootTableSeed = seed;
    }

    @Override
    public BlockPos getBlockPos() {
        return pos;
    }

    @Override
    public Level getLevel() {
        return level;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        Instancing.ledgerChanged();
    }
}
