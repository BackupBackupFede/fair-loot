package net.emeraude.fairloot.mixin;

import net.emeraude.fairloot.Instancing;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hoppers, hopper minecarts and droppers ignore instanced containers: pulling would find nothing
 * (the loot is per player), and pushing would hide items where no player can see them.
 */
@Mixin(HopperBlockEntity.class)
public abstract class HopperBlockEntityMixin {

    @Inject(method = "getContainerAt(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/Container;", at = @At("RETURN"), cancellable = true)
    private static void fairloot$ignoreInstanced(Level level, BlockPos pos, CallbackInfoReturnable<Container> cir) {
        if (cir.getReturnValue() != null && Instancing.isInstancedAt(level, pos)) cir.setReturnValue(null);
    }
}
