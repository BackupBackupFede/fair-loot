package net.emeraude.fairloot.mixin;

import net.emeraude.fairloot.Instancing;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Players' copies are saved with the world: autosave, /save-all and shutdown all pass here. */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {

    @Inject(method = "saveAllChunks", at = @At("RETURN"))
    private void fairloot$save(boolean silent, boolean flush, boolean force, CallbackInfoReturnable<Boolean> cir) {
        Instancing.save((MinecraftServer) (Object) this);
    }
}
