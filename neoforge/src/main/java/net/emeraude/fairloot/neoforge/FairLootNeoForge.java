package net.emeraude.fairloot.neoforge;

import net.emeraude.fairloot.FairLoot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;

/** NeoForge entry point (both sides). All logic is loader-agnostic in {@link FairLoot}. */
@Mod(FairLoot.MOD_ID)
public final class FairLootNeoForge {

    public FairLootNeoForge(IEventBus modBus, ModContainer container) {
        FairLoot.init(FMLPaths.CONFIGDIR.get());
    }
}
