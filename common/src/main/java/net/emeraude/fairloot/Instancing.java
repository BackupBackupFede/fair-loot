package net.emeraude.fairloot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.emeraude.fairloot.compat.Compat;
import net.emeraude.fairloot.core.Ledger;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoubleBlockCombiner;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.LootTable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The whole idea: a loot container never rolls its own loot. It keeps its loot table for good, and
 * each player who opens it gets their own copy, rolled by vanilla on their first look.
 *
 * <p>The blocks stay vanilla. Remove the mod and every container still holds its loot table, so
 * the world simply goes back to first-come-first-served — nothing is converted, nothing is lost.
 */
public final class Instancing {

    private static Ledger<PersonalLoot> ledger = new Ledger<>();
    private static MinecraftServer loadedFor;

    private Instancing() {}

    // --- which containers -----------------------------------------------------------------------

    /** A chest, barrel or shulker box that still has its loot table, in a place the config allows. */
    public static boolean isInstanced(BlockEntity block) {
        if (!(block instanceof RandomizableContainerBlockEntity container)) return false;
        if (!(block instanceof ChestBlockEntity || block instanceof BarrelBlockEntity || block instanceof ShulkerBoxBlockEntity)) return false;
        ResourceKey<LootTable> table = container.getLootTable();
        Level level = block.getLevel();
        if (table == null || !(level instanceof ServerLevel)) return false;
        return FairLoot.config().instances(Compat.id(table), Compat.dimensionId(level));
    }

    /** The block at {@code pos}, or the other half of its double chest, is instanced. */
    public static boolean isInstancedAt(Level level, BlockPos pos) {
        if (isInstanced(level.getBlockEntity(pos))) return true;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            return isInstanced(level.getBlockEntity(pos.relative(ChestBlock.getConnectedDirection(state))));
        }
        return false;
    }

    static String key(Level level, BlockPos pos) {
        return Ledger.key(Compat.dimensionId(level), pos.getX(), pos.getY(), pos.getZ());
    }

    // --- opening --------------------------------------------------------------------------------

    /** For ChestBlock.getMenuProvider: our provider when either half is instanced, else null (vanilla's turn). */
    public static MenuProvider chestProvider(ChestBlock block, BlockState state, Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel)) return null;
        return block.combine(state, level, pos, false).apply(new DoubleBlockCombiner.Combiner<ChestBlockEntity, MenuProvider>() {
            @Override
            public MenuProvider acceptDouble(ChestBlockEntity first, ChestBlockEntity second) {
                if (!isInstanced(first) && !isInstanced(second)) return null;
                Component title = first.hasCustomName() ? first.getDisplayName()
                    : second.hasCustomName() ? second.getDisplayName() : Component.translatable("container.chestDouble");
                return provider(List.of(first, second), title);
            }

            @Override
            public MenuProvider acceptSingle(ChestBlockEntity single) {
                return isInstanced(single) ? provider(List.of(single), single.getDisplayName()) : null;
            }

            @Override
            public MenuProvider acceptNone() {
                return null;
            }
        });
    }

    /** For Player.openMenu: barrels and shulker boxes hand themselves over directly. */
    public static MenuProvider swap(MenuProvider provider) {
        if (provider instanceof RandomizableContainerBlockEntity block && isInstanced(block)) {
            return provider(List.of(block), block.getDisplayName());
        }
        return provider;
    }

    private static MenuProvider provider(List<RandomizableContainerBlockEntity> blocks, Component title) {
        return new SimpleMenuProvider((id, inventory, player) -> open(id, inventory, player, blocks), title);
    }

    private static AbstractContainerMenu open(int id, Inventory inventory, Player player, List<RandomizableContainerBlockEntity> blocks) {
        // Vanilla keeps spectators out of loot containers, so they cannot roll anything.
        if (player.isSpectator() || !(player instanceof ServerPlayer serverPlayer)) return null;
        List<Container> parts = new ArrayList<>();
        boolean fresh = false;
        for (RandomizableContainerBlockEntity block : blocks) {
            if (isInstanced(block)) {
                Rolled rolled = loot(serverPlayer, block);
                parts.add(rolled.loot());
                fresh |= rolled.fresh();
            } else {
                // The plain half of a mixed double chest (excluded table, or a chest placed next to it).
                block.unpackLootTable(player);
                parts.add(block);
            }
        }
        Container container = parts.size() == 2 ? new CompoundContainer(parts.get(0), parts.get(1)) : parts.get(0);
        if (FairLoot.config().openedMessage) {
            serverPlayer.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(fresh
                ? "Fair Loot: this loot is yours alone."
                : "Fair Loot: you have opened this before.").withStyle(ChatFormatting.GRAY)));
        }
        return new FairLootMenu(id, inventory, container, blocks);
    }

    record Rolled(PersonalLoot loot, boolean fresh) {}

    /** This player's copy of the container, rolled now if they have none (or theirs has expired). */
    static Rolled loot(ServerPlayer player, RandomizableContainerBlockEntity block) {
        Level level = block.getLevel();
        Ledger<PersonalLoot> ledger = ledger(level.getServer());
        String key = key(level, block.getBlockPos());
        UUID uuid = player.getUUID();
        long now = level.getGameTime();
        Ledger.Entry<PersonalLoot> current = ledger.current(key, uuid, now, FairLoot.config().refreshTicks());
        if (current != null) return new Rolled(current.items(), false);

        // First look: the container's own seed, so every player finds what the first one would have.
        // A refresh rolls fresh (seed 0 = random), or a refresh would hand back the same items.
        boolean refresh = ledger.holders(key).containsKey(uuid);
        PersonalLoot loot = new PersonalLoot(block.getContainerSize(), level, block.getBlockPos(),
            block.getLootTable(), refresh ? 0L : block.getLootTableSeed());
        loot.unpackLootTable(player);
        ledger.put(key, uuid, loot, now);
        return new Rolled(loot, true);
    }

    /**
     * Everyone rolls this container again — and the roll is new: the container gets a fresh seed,
     * or every player would simply find the same items as before. Both halves of a double chest.
     * Returns how many copies were forgotten.
     */
    public static int reset(Level level, BlockPos pos) {
        List<BlockPos> halves = new ArrayList<>(List.of(pos));
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            halves.add(pos.relative(ChestBlock.getConnectedDirection(state)));
        }
        int forgotten = 0;
        for (BlockPos half : halves) {
            forgotten += ledger(level.getServer()).forget(key(level, half)).size();
            if (level.getBlockEntity(half) instanceof RandomizableContainerBlockEntity container && isInstanced(container)) {
                container.setLootTableSeed(level.getRandom().nextLong());
                container.setChanged();
            }
        }
        return forgotten;
    }

    // --- breaking -------------------------------------------------------------------------------

    /** True when this player must not break the block: everyone's loot is in it. Tells them why. */
    public static boolean refusesBreaking(ServerPlayer player, BlockPos pos) {
        if (!FairLoot.config().protectBreaking || player.isCreative() || player.isShiftKeyDown()) return false;
        if (!isInstancedAt(player.level(), pos)) return false;
        player.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(
            "Everyone has their own loot in here. Sneak to break it.").withStyle(ChatFormatting.YELLOW)));
        return true;
    }

    /** After a loot container is broken: the breaker's own copy drops, the record is forgotten. */
    public static void broken(ServerPlayer player, BlockPos pos) {
        Level level = player.level();
        Map<UUID, Ledger.Entry<PersonalLoot>> holders = ledger(level.getServer()).forget(key(level, pos));
        Ledger.Entry<PersonalLoot> own = holders.get(player.getUUID());
        if (own != null) Containers.dropContents(level, pos, own.items());
    }

    // --- the ledger on disk ---------------------------------------------------------------------

    private record Saved(long rolledAt, List<ItemStack> items) {}

    private static final Codec<Saved> SAVED = RecordCodecBuilder.create(i -> i.group(
        Codec.LONG.fieldOf("rolledAt").forGetter(Saved::rolledAt),
        ItemStack.OPTIONAL_CODEC.listOf().fieldOf("items").forGetter(Saved::items)
    ).apply(i, Saved::new));

    /** container key -> player UUID -> saved copy */
    private static final Codec<Map<String, Map<String, Saved>>> FILE = Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, SAVED));

    static Ledger<PersonalLoot> ledger(MinecraftServer server) {
        if (server != loadedFor) {
            loadedFor = server;
            ledger = load(server);
        }
        return ledger;
    }

    static void ledgerChanged() {
        ledger.markDirty();
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(FairLoot.MOD_ID + ".dat");
    }

    private static Ledger<PersonalLoot> load(MinecraftServer server) {
        Ledger<PersonalLoot> loaded = new Ledger<>();
        Path file = file(server);
        if (!Files.exists(file)) return loaded;
        try {
            Tag tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).get("containers");
            DynamicOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            FILE.parse(ops, tag).resultOrPartial(e -> FairLoot.LOGGER.error("Part of {} is unreadable: {}", file, e))
                .ifPresent(map -> map.forEach((key, players) -> players.forEach((uuid, saved) -> {
                    PersonalLoot loot = new PersonalLoot(saved.items().size());
                    for (int slot = 0; slot < saved.items().size(); slot++) loot.setItem(slot, saved.items().get(slot));
                    loaded.restore(key, UUID.fromString(uuid), loot, saved.rolledAt());
                })));
            loaded.markSaved();
        } catch (IOException | RuntimeException e) {
            FairLoot.LOGGER.error("Could not read {} - players will roll fresh loot", file, e);
        }
        return loaded;
    }

    /** Written next to the world's own data, on every world save. Atomic: a crash leaves the old file. */
    public static void save(MinecraftServer server) {
        if (server != loadedFor || !ledger.dirty()) return;
        Map<String, Map<String, Saved>> map = new LinkedHashMap<>();
        ledger.all().forEach((key, players) -> {
            Map<String, Saved> saved = new LinkedHashMap<>();
            players.forEach((uuid, entry) -> saved.put(uuid.toString(), new Saved(entry.rolledAt(), new ArrayList<>(entry.items().getItems()))));
            map.put(key, saved);
        });
        Path file = file(server);
        try {
            DynamicOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            Tag tag = FILE.encodeStart(ops, map).getOrThrow();
            CompoundTag root = new CompoundTag();
            root.put("containers", tag);
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            NbtIo.writeCompressed(root, temp);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            ledger.markSaved();
        } catch (IOException | RuntimeException e) {
            FairLoot.LOGGER.error("Could not save {}", file, e);
        }
    }

    /** For the self-test: drop what is in memory and read the file again, as after a restart. */
    static void reloadFromDisk(MinecraftServer server) {
        loadedFor = null;
        ledger(server);
    }
}
