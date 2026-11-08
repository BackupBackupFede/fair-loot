package net.emeraude.fairloot;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;

/**
 * A vanilla chest screen over a personal copy. The client sees an ordinary chest; this class only
 * adds what the copy cannot know on its own: the real blocks (for reach and lids).
 */
final class FairLootMenu extends ChestMenu {

    private final List<? extends BlockEntity> blocks;

    FairLootMenu(int containerId, Inventory inventory, Container container, List<? extends BlockEntity> blocks) {
        super(blocks.size() == 2 ? MenuType.GENERIC_9x6 : MenuType.GENERIC_9x3, containerId, inventory, container, blocks.size() * 3);
        this.blocks = blocks;
        for (BlockEntity block : blocks) Lids.open(block.getLevel(), block.getBlockPos());
    }

    /** The copy is always "valid": the real block decides, as vanilla's would (reach, still there). */
    @Override
    public boolean stillValid(Player player) {
        for (BlockEntity block : blocks) {
            if (!Container.stillValidBlockEntity(block, player)) return false;
        }
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        for (BlockEntity block : blocks) Lids.close(block.getLevel(), block.getBlockPos());
    }
}
