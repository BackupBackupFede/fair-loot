package net.emeraude.fairloot.fabric;

import net.emeraude.fairloot.FairLoot;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** Fabric entry point (both sides). All logic is loader-agnostic in {@link FairLoot}. */
public final class FairLootFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        FairLoot.init(FabricLoader.getInstance().getConfigDir());
    }
}
