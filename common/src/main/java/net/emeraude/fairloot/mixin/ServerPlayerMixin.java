package net.emeraude.fairloot.mixin;

import net.emeraude.fairloot.Instancing;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Barrels and shulker boxes open themselves as menu providers: swap in a personal copy. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {

    @ModifyVariable(method = "openMenu", at = @At("HEAD"), argsOnly = true)
    private MenuProvider fairloot$personalCopy(MenuProvider provider) {
        return Instancing.swap(provider);
    }
}
