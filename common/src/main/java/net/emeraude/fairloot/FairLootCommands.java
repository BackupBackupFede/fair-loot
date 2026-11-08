package net.emeraude.fairloot;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.emeraude.fairloot.compat.Compat;
import net.emeraude.fairloot.core.Ledger;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * {@code /fairloot check} for everyone; {@code reset}, {@code settings} and {@code reload} for operators. Without
 * coordinates, check and reset act on the container the player is looking at.
 */
public final class FairLootCommands {

    private static final int OPERATOR = 2;
    /** How far "the container you are looking at" may be: a survival player's reach. */
    private static final double REACH = 5.0;

    private FairLootCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // The Commands constructor runs more than once (startup validation, /reload).
        if (dispatcher.getRoot().getChild(FairLoot.MOD_ID) != null) return;
        dispatcher.register(Commands.literal(FairLoot.MOD_ID)
            .then(Commands.literal("check")
                .executes(ctx -> onTarget(ctx, null, FairLootCommands::check))
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                    .executes(ctx -> onTarget(ctx, BlockPosArgument.getBlockPos(ctx, "pos"), FairLootCommands::check))))
            .then(Commands.literal("reset")
                .requires(source -> Compat.hasPermission(source, OPERATOR))
                .executes(ctx -> onTarget(ctx, null, FairLootCommands::reset))
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                    .executes(ctx -> onTarget(ctx, BlockPosArgument.getBlockPos(ctx, "pos"), FairLootCommands::reset))))
            .then(Commands.literal("settings")
                .requires(source -> Compat.hasPermission(source, OPERATOR))
                .executes(FairLootCommands::settings))
            .then(Commands.literal("reload")
                .requires(source -> Compat.hasPermission(source, OPERATOR))
                .executes(FairLootCommands::reload)));
    }

    private static int settings(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendSystemMessage(error("Open this as a player, or edit config/fairloot.json."));
            return 0;
        }
        SettingsMenu.open(player);
        return 1;
    }

    /** Runs {@code action} on the given position, or on the block the player looks at. */
    private static int onTarget(CommandContext<CommandSourceStack> ctx, BlockPos pos,
                                BiFunction<CommandSourceStack, BlockPos, Integer> action) {
        CommandSourceStack source = ctx.getSource();
        if (pos == null) {
            ServerPlayer player = source.getPlayer();
            pos = player == null ? null : lookedAt(player);
            if (pos == null) {
                source.sendSystemMessage(error("Look at a container (within " + (int) REACH + " blocks), or give its coordinates."));
                return 0;
            }
        }
        return action.apply(source, pos);
    }

    private static BlockPos lookedAt(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(REACH));
        BlockHitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    private static int check(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        BlockEntity block = level.getBlockEntity(pos);
        Map<UUID, Ledger.Entry<PersonalLoot>> holders = Instancing.ledger(source.getServer()).holders(Instancing.key(level, pos));
        if (!(block instanceof RandomizableContainerBlockEntity container) || container.getLootTable() == null) {
            source.sendSystemMessage(info(holders.isEmpty()
                ? "Not a loot container (or its loot was already taken before Fair Loot)."
                : "No loot table here any more, but " + holders.size() + " player(s) still have a copy."));
            return 0;
        }
        String table = Compat.id(container.getLootTable());
        if (!Instancing.isInstanced(block)) {
            source.sendSystemMessage(info(table + ": left to vanilla (excluded, or Fair Loot is off)."));
            return 1;
        }
        ServerPlayer player = source.getPlayer();
        String yours = player == null ? "" : holders.containsKey(player.getUUID()) ? " You have opened it." : " You have not opened it yet.";
        source.sendSystemMessage(info(table + ": one copy per player, " + holders.size() + " opened so far." + yours));
        return 1;
    }

    private static int reset(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        if (!Instancing.isInstancedAt(level, pos)) {
            source.sendSystemMessage(error("Not a Fair Loot container: nothing to reset."));
            return 0;
        }
        int forgotten = Instancing.reset(level, pos);
        source.sendSystemMessage(info(forgotten == 0
            ? "Nobody had opened it yet. Its loot is rerolled anyway."
            : forgotten + " copy(ies) forgotten: everyone finds new loot in it."));
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        String failure = FairLoot.reloadConfig();
        ctx.getSource().sendSystemMessage(failure == null
            ? info("Fair Loot config reloaded.")
            : error("Config not reloaded: " + failure));
        return failure == null ? 1 : 0;
    }

    private static Component info(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GRAY);
    }

    private static Component error(String text) {
        return Component.literal(text).withStyle(ChatFormatting.RED);
    }
}
