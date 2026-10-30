package net.emeraude.fairloot.fabric;

import net.emeraude.fairloot.FairLoot;
import net.fabricmc.api.ModInitializer;

/** Fabric entry point (both sides). All logic is loader-agnostic in {@link FairLoot}. */
public final class FairLootFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        FairLoot.init();
    }
}
