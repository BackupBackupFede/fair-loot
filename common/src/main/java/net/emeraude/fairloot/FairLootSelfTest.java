package net.emeraude.fairloot;

import net.emeraude.fairloot.compat.CommandTree;
import com.mojang.authlib.GameProfile;
import net.emeraude.fairloot.compat.Click;
import net.emeraude.fairloot.compat.ClickRelayMenu;
import net.emeraude.fairloot.core.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Behaviour check for a dedicated server, off unless the environment variable
 * {@code <MODID>_SELFTEST=true} is set. Gradle's runServer forks a JVM that inherits the
 * environment, so it works on both loaders without touching any build file.
 *
 * <p>Why this exists: "it compiles" says nothing about a mixin, which resolves its target only at
 * runtime, and "the server started" says nothing about a cold code path. This runs the real thing
 * on players with no connection, checks the outcome, and stops the server — so one command per
 * loader per Minecraft line tells you whether the mod still works.
 *
 * <p>The witness replays the core check with the mod switched off: there, the second player must
 * find the chest emptied by the first. If that still passed, the check would measure nothing.
 */
public final class FairLootSelfTest {

    /**
     * Derived from the mod id rather than written out, so the generator has nothing to rename and
     * the name can never drift from what selftest.ps1 sets. For mod id "coolmod": COOLMOD_SELFTEST.
     */
    private static final String SWITCH = FairLoot.MOD_ID.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "") + "_SELFTEST";
    private static final long SEED = 12345L;
    /** High in the sky, away from anything the world generated. */
    private static final int Y = 200;

    private FairLootSelfTest() {}

    public static boolean requested() {
        return "true".equalsIgnoreCase(System.getenv(SWITCH));
    }

    public static void run(MinecraftServer server) {
        List<String> failures = new ArrayList<>();
        try {
            ServerLevel level = server.overworld();
            check(failures, "commands", CommandTree.has(server, FairLoot.MOD_ID)
                ? null : "/fairloot is not registered");
            check(failures, "per player", perPlayer(server, level, new BlockPos(0, Y, 0)));
            check(failures, "double chest", doubleChest(server, level, new BlockPos(4, Y, 0)));
            check(failures, "barrel", barrel(server, level, new BlockPos(8, Y, 0)));
            check(failures, "breaking", breaking(server, level, new BlockPos(12, Y, 0)));
            check(failures, "reset", reset(server, level, new BlockPos(20, Y, 0)));
            check(failures, "settings menu", settingsMenu(server, level, new BlockPos(24, Y, 0)));
            check(failures, "witness", witness(server, level, new BlockPos(16, Y, 0)));
        } catch (Throwable t) {
            FairLoot.LOGGER.error("[SELFTEST] crashed", t);
            failures.add("crash: " + t);
        }
        FairLoot.LOGGER.info("[SELFTEST] RESULT {}", failures.isEmpty() ? "PASS" : "FAIL " + failures);
        server.halt(false);
    }

    private static void check(List<String> failures, String name, String error) {
        if (error == null) {
            FairLoot.LOGGER.info("[SELFTEST] {} OK", name);
        } else {
            FairLoot.LOGGER.error("[SELFTEST] {} FAILED: {}", name, error);
            failures.add(name + ": " + error);
        }
    }

    /**
     * A empties the chest; B still finds the full loot, the same as A's (same seed); A finds theirs
     * empty; the chest itself keeps its loot table; a hopper sees nothing; all of it survives a save.
     */
    private static String perPlayer(MinecraftServer server, ServerLevel level, BlockPos pos) {
        RandomizableContainerBlockEntity chest = place(level, pos, Blocks.CHEST.defaultBlockState());
        ServerPlayer alice = player(server, level);
        ServerPlayer bob = player(server, level);

        AbstractContainerMenu menu = open(level, pos, alice);
        if (!(menu instanceof FairLootMenu)) return "Alice got " + describe(menu) + ", not a personal copy";
        List<String> aliceLoot = contents(menu, 27);
        if (aliceLoot.isEmpty()) return "Alice's copy is empty";
        for (int slot = 0; slot < 27; slot++) menu.getSlot(slot).set(ItemStack.EMPTY);
        menu.removed(alice);

        AbstractContainerMenu bobs = open(level, pos, bob);
        List<String> bobLoot = contents(bobs, 27);
        bobs.removed(bob);
        if (bobLoot.isEmpty()) return "Bob found the chest empty after Alice took everything";
        if (!bobLoot.equals(aliceLoot)) return "Bob got " + bobLoot + ", Alice got " + aliceLoot + " (same seed, same loot expected)";

        AbstractContainerMenu again = open(level, pos, alice);
        List<String> aliceAgain = contents(again, 27);
        again.removed(alice);
        if (!aliceAgain.isEmpty()) return "Alice's emptied copy came back with " + aliceAgain;

        if (chest.getLootTable() == null) return "the chest lost its loot table";
        if (!chest.isEmpty()) return "the chest's own inventory was filled";
        if (HopperBlockEntity.getContainerAt(level, pos) != null) return "a hopper can reach the chest";

        Instancing.save(server);
        Instancing.reloadFromDisk(server);
        AbstractContainerMenu afterRestart = open(level, pos, bob);
        List<String> bobAfter = contents(afterRestart, 27);
        afterRestart.removed(bob);
        if (!bobAfter.equals(bobLoot)) return "after a save and reload Bob has " + bobAfter + ", had " + bobLoot;
        if (Instancing.ledger(server).holders(Instancing.key(level, pos)).size() != 2) return "the ledger did not keep both players";
        return null;
    }

    /** A double chest where only one half has loot: 54 slots, loot in the copy, the plain half shared. */
    private static String doubleChest(MinecraftServer server, ServerLevel level, BlockPos pos) {
        BlockState left = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT);
        BlockPos other = pos.relative(ChestBlock.getConnectedDirection(left));
        BlockState right = left.setValue(ChestBlock.TYPE, ChestType.RIGHT);
        place(level, pos, left);
        level.setBlock(other, right, 2 | 16);
        if (ChestBlock.getConnectedDirection(right) != ChestBlock.getConnectedDirection(left).getOpposite()) return "test setup: halves do not face each other";

        ServerPlayer alice = player(server, level);
        AbstractContainerMenu menu = open(level, pos, alice);
        if (!(menu instanceof FairLootMenu)) return "got " + describe(menu) + ", not a personal copy";
        if (menu.slots.size() != 54 + 36) return menu.slots.size() + " slots, a double chest has 90";
        List<String> loot = contents(menu, 54);
        menu.removed(alice);
        return loot.isEmpty() ? "no loot in the double chest" : null;
    }

    /** Barrels open through Player.openMenu, a different path from chests. */
    private static String barrel(MinecraftServer server, ServerLevel level, BlockPos pos) {
        RandomizableContainerBlockEntity barrel = place(level, pos, Blocks.BARREL.defaultBlockState());
        ServerPlayer alice = player(server, level);
        alice.openMenu(barrel);
        AbstractContainerMenu menu = alice.containerMenu;
        if (!(menu instanceof FairLootMenu)) return "got " + describe(menu) + ", not a personal copy";
        List<String> loot = contents(menu, 27);
        alice.closeContainer();
        if (loot.isEmpty()) return "no loot in the barrel";
        return barrel.getLootTable() == null ? "the barrel lost its loot table" : null;
    }

    /** Refused without sneaking, allowed while sneaking, and the record goes with the block. */
    private static String breaking(MinecraftServer server, ServerLevel level, BlockPos pos) {
        place(level, pos, Blocks.CHEST.defaultBlockState());
        ServerPlayer alice = player(server, level);
        open(level, pos, alice).removed(alice);
        if (!Instancing.refusesBreaking(alice, pos)) return "breaking without sneaking is allowed";
        if (alice.gameMode.destroyBlock(pos)) return "destroyBlock went through without sneaking";
        if (level.getBlockState(pos).isAir()) return "the chest is gone after a refused break";
        alice.setShiftKeyDown(true);
        if (Instancing.refusesBreaking(alice, pos)) return "breaking while sneaking is refused";
        if (!alice.gameMode.destroyBlock(pos)) return "destroyBlock failed while sneaking";
        return Instancing.ledger(server).has(Instancing.key(level, pos)) ? "the broken chest is still in the ledger" : null;
    }

    /** After a reset, the record is gone and the next look rolls different loot (a new seed). */
    private static String reset(MinecraftServer server, ServerLevel level, BlockPos pos) {
        RandomizableContainerBlockEntity chest = place(level, pos, Blocks.CHEST.defaultBlockState());
        ServerPlayer alice = player(server, level);
        AbstractContainerMenu before = open(level, pos, alice);
        List<String> first = contents(before, 27);
        before.removed(alice);
        if (Instancing.reset(level, pos) != 1) return "reset did not forget Alice's copy";
        if (chest.getLootTableSeed() == SEED) return "reset kept the same seed: the new roll would be identical";
        AbstractContainerMenu after = open(level, pos, alice);
        List<String> second = contents(after, 27);
        after.removed(alice);
        if (second.isEmpty()) return "no loot after a reset";
        return second.equals(first) ? "same loot after a reset: " + second : null;
    }

    /**
     * The chest: three switches, all green. A click on an icon turns it red and its setting off, a
     * click on the pane turns it back; shift-click, throw and number key change nothing and take
     * nothing. And the switch is real: with "Loot per player" red, a loot chest opens as vanilla.
     */
    private static String settingsMenu(MinecraftServer server, ServerLevel level, BlockPos pos) {
        Config on = FairLoot.config();
        FairLoot.useConfig(new Config());
        try {
            ServerPlayer alice = player(server, level);
            SettingsMenu menu = new SettingsMenu(1, alice);
            for (int icon : new int[]{SettingsMenu.PER_PLAYER, SettingsMenu.SNEAK_TO_BREAK, SettingsMenu.HOTBAR_MESSAGE}) {
                if (!id(menu.shown(icon + 9)).equals("minecraft:lime_stained_glass_pane")) return "switch " + icon + " starts as " + id(menu.shown(icon + 9));
            }

            ClickRelayMenu.click(menu, SettingsMenu.SNEAK_TO_BREAK, 0, Click.PICKUP, alice);
            if (FairLoot.config().protectBreaking) return "a click on the pickaxe did not switch sneak-to-break off";
            if (!id(menu.shown(SettingsMenu.SNEAK_TO_BREAK + 9)).equals("minecraft:red_stained_glass_pane")) return "the pane did not turn red";
            ClickRelayMenu.click(menu, SettingsMenu.SNEAK_TO_BREAK + 9, 0, Click.PICKUP, alice);
            if (!FairLoot.config().protectBreaking) return "a click on the pane did not switch sneak-to-break back on";

            ClickRelayMenu.click(menu, SettingsMenu.HOTBAR_MESSAGE, 0, Click.QUICK_MOVE, alice);
            ClickRelayMenu.click(menu, SettingsMenu.HOTBAR_MESSAGE, 0, Click.THROW, alice);
            ClickRelayMenu.click(menu, SettingsMenu.HOTBAR_MESSAGE + 9, 0, Click.SWAP, alice);
            if (!FairLoot.config().openedMessage) return "a shift-click, throw or swap switched the hotbar message";
            if (!alice.getInventory().isEmpty()) return "an icon ended up in the player's inventory";
            if (menu.shown(SettingsMenu.HOTBAR_MESSAGE).isEmpty()) return "an icon left the chest";

            ClickRelayMenu.click(menu, SettingsMenu.PER_PLAYER, 0, Click.PICKUP, alice);
            if (FairLoot.config().enabled) return "a click on the ender chest did not switch loot per player off";
            place(level, pos, Blocks.CHEST.defaultBlockState());
            AbstractContainerMenu opened = open(level, pos, alice);
            boolean personal = opened instanceof FairLootMenu;
            if (opened != null) opened.removed(alice);
            if (personal) return "loot per player switched off, yet the chest opened as a personal copy";
            return null;
        } finally {
            FairLoot.useConfig(on);
            FairLoot.saveConfig();
        }
    }

    private static String id(ItemStack stack) {
        return String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** With the mod off, the same story must fail exactly where Fair Loot makes the difference. */
    private static String witness(MinecraftServer server, ServerLevel level, BlockPos pos) {
        Config on = FairLoot.config();
        Config off = new Config();
        off.enabled = false;
        FairLoot.useConfig(off);
        try {
            place(level, pos, Blocks.CHEST.defaultBlockState());
            ServerPlayer alice = player(server, level);
            ServerPlayer bob = player(server, level);
            AbstractContainerMenu menu = open(level, pos, alice);
            if (menu instanceof FairLootMenu) return "a personal copy with the mod off";
            if (contents(menu, 27).isEmpty()) return "vanilla gave Alice nothing - the witness has nothing to compare";
            for (int slot = 0; slot < 27; slot++) menu.getSlot(slot).set(ItemStack.EMPTY);
            menu.removed(alice);
            AbstractContainerMenu bobs = open(level, pos, bob);
            List<String> bobLoot = contents(bobs, 27);
            bobs.removed(bob);
            if (!bobLoot.isEmpty()) return "with the mod off Bob still found " + bobLoot + " - the per-player check measures nothing";
            FairLoot.LOGGER.info("[SELFTEST] witness: with the mod off, Bob finds the chest Alice emptied, as he should");
            return null;
        } finally {
            FairLoot.useConfig(on);
        }
    }

    // --- helpers --------------------------------------------------------------------------------

    private static RandomizableContainerBlockEntity place(ServerLevel level, BlockPos pos, BlockState state) {
        // 2 | 16: tell clients, but skip neighbour shape updates, which would split a half-built double chest.
        level.setBlock(pos, state, 2 | 16);
        // The test world is reused from one run to the next: forget the fake players of earlier runs.
        Instancing.ledger(level.getServer()).forget(Instancing.key(level, pos));
        RandomizableContainerBlockEntity block = (RandomizableContainerBlockEntity) level.getBlockEntity(pos);
        block.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, SEED);
        return block;
    }

    /** What ChestBlock.useWithoutItem does, minus the stats. */
    private static AbstractContainerMenu open(ServerLevel level, BlockPos pos, ServerPlayer player) {
        MenuProvider provider = level.getBlockState(pos).getMenuProvider(level, pos);
        return provider == null ? null : provider.createMenu(1, player.getInventory(), player);
    }

    /** "minecraft:bread x3" per non-empty slot, sorted, so two rolls compare regardless of slot order. */
    private static List<String> contents(AbstractContainerMenu menu, int slots) {
        List<String> found = new ArrayList<>();
        if (menu == null) return found;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (!stack.isEmpty()) found.add(BuiltInRegistries.ITEM.getKey(stack.getItem()) + " x" + stack.getCount());
        }
        Collections.sort(found);
        return found;
    }

    private static String describe(AbstractContainerMenu menu) {
        return menu == null ? "no menu" : menu.getClass().getSimpleName();
    }

    /**
     * A player with a connection that has no channel. Vanilla sends packets on the way (a recipe
     * unlocking, for one), and an unopened Connection simply queues them instead of throwing.
     */
    private static ServerPlayer player(MinecraftServer server, ServerLevel level) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "selftest");
        ServerPlayer player = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player, CommonListenerCookie.createInitial(profile, false));
        player.getInventory().clearContent();
        player.setPos(0.5, Y + 1, 0.5);
        return player;
    }
}
