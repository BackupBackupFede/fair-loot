package net.emeraude.fairloot.compat;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;

/** The few calls whose shape differs between 1.21.1 and 26.x. This is the 26.x side. */
public final class Compat {

    private Compat() {}

    public static String id(ResourceKey<?> key) {
        return key.identifier().toString();
    }

    public static String dimensionId(Level level) {
        return id(level.dimension());
    }

    public static boolean hasPermission(CommandSourceStack source, int level) {
        return source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.byId(level)));
    }

    /** Each chest kind has its own sounds in 26.x (copper chests creak). */
    public static SoundEvent openSound(ChestBlock chest) {
        return chest.getOpenChestSound();
    }

    public static SoundEvent closeSound(ChestBlock chest) {
        return chest.getCloseChestSound();
    }

    /**
     * Operator-level gate for Commands.requires(). 26.4 rejects arbitrary lambdas there ("use
     * PermissionProviderCheck instead") because the tree is serialised; this form works on 26.2+.
     */
    public static java.util.function.Predicate<CommandSourceStack> requiresLevel(int level) {
        return net.minecraft.commands.Commands.hasPermission(new net.minecraft.server.permissions.PermissionCheck.Require(
            new Permission.HasCommandLevel(PermissionLevel.byId(level))));
    }
}
