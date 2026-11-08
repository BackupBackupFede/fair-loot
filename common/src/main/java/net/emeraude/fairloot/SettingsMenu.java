package net.emeraude.fairloot;

import net.emeraude.fairloot.compat.Click;
import net.emeraude.fairloot.compat.ClickRelayMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * {@code /fairloot settings}: the switches, in a vanilla chest so that no client mod is needed.
 * Each icon has a pane under it, green when on, red when off; a click on either switches it and
 * saves the config.
 *
 * <p>The chest only displays: its slots hold copies, every click is intercepted before vanilla sees
 * it, and the client is resynced afterwards because a vanilla client predicts the move it asked for.
 */
public final class SettingsMenu extends ClickRelayMenu {

    private static final int ROWS = 3, SIZE = ROWS * 9, RULE = 4;
    /** The switches' icons, in the middle row; each pane right under its icon. */
    public static final int PER_PLAYER = 11, SNEAK_TO_BREAK = 13, HOTBAR_MESSAGE = 15;

    private final ServerPlayer viewer;
    private final SimpleContainer display;
    private final ResourceKey<Level> openedIn;

    public SettingsMenu(int id, ServerPlayer viewer) {
        this(id, viewer, new SimpleContainer(SIZE));
    }

    private SettingsMenu(int id, ServerPlayer viewer, SimpleContainer display) {
        super(MenuType.GENERIC_9x3, id, viewer.getInventory(), display, ROWS);
        this.viewer = viewer;
        this.display = display;
        this.openedIn = viewer.level().dimension();
        draw();
    }

    public static void open(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new SettingsMenu(id, player),
            Component.literal("Fair Loot - loot per player")));
    }

    public ItemStack shown(int slot) {
        return display.getItem(slot);
    }

    private void draw() {
        for (int i = 0; i < SIZE; i++) display.setItem(i, ItemStack.EMPTY);
        display.setItem(RULE, icon(stack("minecraft:chest"), "Fixed rule", ChatFormatting.YELLOW,
            List.of("Loot chests stay vanilla blocks", "Remove the mod: the world is untouched")));
        boolean perPlayer = FairLoot.config().enabled;
        drawSwitch(PER_PLAYER, "minecraft:ender_chest", "Loot per player", "Each player rolls their own loot",
            perPlayer, perPlayer ? "On" : "Off (vanilla: first come, first served)");
        boolean sneak = FairLoot.config().protectBreaking;
        drawSwitch(SNEAK_TO_BREAK, "minecraft:iron_pickaxe", "Sneak to break", "Breaking a loot chest takes a sneak",
            sneak, sneak ? "On" : "Off (vanilla)");
        boolean message = FairLoot.config().openedMessage;
        drawSwitch(HOTBAR_MESSAGE, "minecraft:name_tag", "Hotbar message", "\"Yours alone\" or \"opened before\"",
            message, message ? "On" : "Off");
    }

    private void drawSwitch(int slot, String iconId, String title, String what, boolean on, String state) {
        display.setItem(slot, icon(stack(iconId), title, ChatFormatting.WHITE, List.of(what, state)));
        display.setItem(slot + 9, icon(stack(on ? "minecraft:lime_stained_glass_pane" : "minecraft:red_stained_glass_pane"),
            state, on ? ChatFormatting.GREEN : ChatFormatting.RED, List.of(title)));
    }

    @Override
    protected void onClick(int slot, int button, Click click, Player player) {
        try {
            if (player == viewer && click == Click.PICKUP && (button == 0 || button == 1)) {
                if (slot == PER_PLAYER || slot == PER_PLAYER + 9) {
                    FairLoot.config().enabled = !FairLoot.config().enabled;
                    saved("loot per player", FairLoot.config().enabled);
                } else if (slot == SNEAK_TO_BREAK || slot == SNEAK_TO_BREAK + 9) {
                    FairLoot.config().protectBreaking = !FairLoot.config().protectBreaking;
                    saved("sneak to break", FairLoot.config().protectBreaking);
                } else if (slot == HOTBAR_MESSAGE || slot == HOTBAR_MESSAGE + 9) {
                    FairLoot.config().openedMessage = !FairLoot.config().openedMessage;
                    saved("hotbar message", FairLoot.config().openedMessage);
                }
                draw();
            }
        } finally {
            // Undo whatever the client predicted: nothing on the cursor, every slot as the server has it.
            if (viewer.containerMenu == this) {
                setCarried(ItemStack.EMPTY);
                sendAllDataToRemote();
            }
            viewer.inventoryMenu.sendAllDataToRemote();
        }
    }

    private void saved(String what, boolean on) {
        String failure = FairLoot.saveConfig();
        FairLoot.LOGGER.info("{} set {} to {}", viewer.getName().getString(), what, on ? "on" : "off");
        if (failure != null) viewer.sendSystemMessage(Component.literal("Not saved: " + failure).withStyle(ChatFormatting.RED));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot slot) {
        return false;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return false;
    }

    /** Closed by vanilla's per-tick check on death, on a dimension change and on disconnect. */
    @Override
    public boolean stillValid(Player player) {
        return player == viewer && viewer.isAlive() && !viewer.isRemoved() && viewer.level().dimension() == openedIn;
    }

    /** Items resolved by id: several Items.* fields were renamed or regrouped in 26.x. */
    private static ItemStack stack(String id) {
        for (Item item : BuiltInRegistries.ITEM) {
            if (String.valueOf(BuiltInRegistries.ITEM.getKey(item)).equals(id)) return new ItemStack(item);
        }
        throw new IllegalArgumentException("unknown item " + id);
    }

    private static ItemStack icon(ItemStack stack, String name, ChatFormatting colour, List<String> lore) {
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(s -> s.withItalic(false).withColor(colour)));
        stack.set(DataComponents.LORE, new ItemLore(lore.stream()
            .map(line -> (Component) Component.literal(line).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY)))
            .toList()));
        return stack;
    }
}
