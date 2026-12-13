package net.emeraude.fairloot.compat;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;

/** The few calls whose shape differs between 1.21.1 and 26.x. This is the 1.21.1 side. */
public final class Compat {

    private Compat() {}

    public static String id(ResourceKey<?> key) {
        return key.location().toString();
    }

    public static String dimensionId(Level level) {
        return id(level.dimension());
    }

    public static boolean hasPermission(CommandSourceStack source, int level) {
        return source.hasPermission(level);
    }

    public static SoundEvent openSound(ChestBlock chest) {
        return SoundEvents.CHEST_OPEN;
    }

    public static SoundEvent closeSound(ChestBlock chest) {
        return SoundEvents.CHEST_CLOSE;
    }

    /** Operator-level gate for Commands.requires() (1.21.1: a plain predicate is fine). */
    public static java.util.function.Predicate<CommandSourceStack> requiresLevel(int level) {
        return source -> source.hasPermission(level);
    }
}
