package net.emeraude.fairloot.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.emeraude.fairloot.Instancing;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * An instanced container never rolls its shared loot: every read or write of its own inventory
 * (hoppers, comparators, breaking, other mods) would otherwise roll it for nobody and keep it.
 * Its inventory stays empty and its loot table stays put, for each player's copy to roll from.
 */
@Mixin(RandomizableContainerBlockEntity.class)
public abstract class RandomizableContainerBlockEntityMixin {

    @WrapOperation(
        method = {"isEmpty", "getItem", "removeItem", "removeItemNoUpdate", "setItem"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/RandomizableContainerBlockEntity;unpackLootTable(Lnet/minecraft/world/entity/player/Player;)V"))
    private void fairloot$keepLootTable(RandomizableContainerBlockEntity self, Player player, Operation<Void> original) {
        if (!Instancing.isInstanced(self)) original.call(self, player);
    }
}
