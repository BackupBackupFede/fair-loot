package net.emeraude.fairloot;

import net.emeraude.fairloot.compat.Compat;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/**
 * Lid animation and sounds for containers opened through a personal copy.
 *
 * <p>Vanilla drives them from the block entity's own opener count, which only counts menus that
 * show the block entity itself — a personal copy is not it, and vanilla's periodic recheck would
 * slam the lid shut after five ticks. So the count is kept here, and the client is told directly:
 * block event 1 for chests and shulker boxes, the OPEN property for barrels.
 */
final class Lids {

    private static final Map<String, Integer> OPEN = new HashMap<>();

    private Lids() {}

    static void open(Level level, BlockPos pos) {
        String key = Compat.dimensionId(level) + "|" + pos.asLong();
        int count = OPEN.merge(key, 1, Integer::sum);
        show(level, pos, count, count == 1);
    }

    static void close(Level level, BlockPos pos) {
        String key = Compat.dimensionId(level) + "|" + pos.asLong();
        Integer left = OPEN.computeIfPresent(key, (k, n) -> n > 1 ? n - 1 : null);
        int count = left == null ? 0 : left;
        show(level, pos, count, count == 0);
    }

    private static void show(Level level, BlockPos pos, int count, boolean sound) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock chest) {
            level.blockEvent(pos, chest, 1, count);
            if (sound) play(level, pos, count > 0 ? Compat.openSound(chest) : Compat.closeSound(chest));
        } else if (state.getBlock() instanceof ShulkerBoxBlock shulker) {
            level.blockEvent(pos, shulker, 1, count);
            if (sound) play(level, pos, count > 0 ? SoundEvents.SHULKER_BOX_OPEN : SoundEvents.SHULKER_BOX_CLOSE);
        } else if (state.getBlock() instanceof BarrelBlock && state.hasProperty(BarrelBlock.OPEN)) {
            level.setBlock(pos, state.setValue(BarrelBlock.OPEN, count > 0), 3);
            if (sound) play(level, pos, count > 0 ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE);
        }
    }

    private static void play(Level level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.5F, level.getRandom().nextFloat() * 0.1F + 0.9F);
    }
}
