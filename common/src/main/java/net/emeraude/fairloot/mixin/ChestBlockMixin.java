package net.emeraude.fairloot.mixin;

import net.emeraude.fairloot.Instancing;
import net.minecraft.core.BlockPos;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chests, single or double: a personal copy when either half is instanced. */
@Mixin(ChestBlock.class)
public abstract class ChestBlockMixin {

    @Inject(method = "getMenuProvider", at = @At("HEAD"), cancellable = true)
    private void fairloot$personalCopy(BlockState state, Level level, BlockPos pos, CallbackInfoReturnable<MenuProvider> cir) {
        MenuProvider provider = Instancing.chestProvider((ChestBlock) (Object) this, state, level, pos);
        if (provider != null) cir.setReturnValue(provider);
    }
}
