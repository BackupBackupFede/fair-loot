package net.emeraude.fairloot.mixin;

import net.emeraude.fairloot.Instancing;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Breaking a loot container takes a sneak (the client is re-sent the block when refused), and
 * once it is gone the breaker's own copy drops where it stood.
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    @Shadow @Final protected ServerPlayer player;

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void fairloot$protect(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (Instancing.refusesBreaking(player, pos)) cir.setReturnValue(false);
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void fairloot$broken(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) Instancing.broken(player, pos);
    }
}
