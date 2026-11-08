package net.emeraude.fairloot.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Server configuration, read from {@code config/fairloot.json}. Missing keys keep their default. */
public final class Config {

    /** Off: loot containers behave exactly as in vanilla (the first opener gets everything). */
    public boolean enabled = true;
    /** Breaking a loot container needs sneaking, so nobody destroys everyone's loot by accident. */
    public boolean protectBreaking = true;
    /** Minutes after a player's first look before their loot rolls again. 0 = never. */
    public int refreshMinutes = 0;
    /** Tell the player, in the action bar, whether this loot is fresh or already theirs. */
    public boolean openedMessage = true;
    /**
     * Loot tables left to vanilla: an exact id ({@code minecraft:chests/end_city_treasure}) or a
     * whole namespace ({@code somemod:*}).
     */
    public List<String> excludedLootTables = new ArrayList<>();
    /** Dimensions left to vanilla, by id ({@code minecraft:the_nether}). */
    public List<String> excludedDimensions = new ArrayList<>();

    /** Whether a container with this loot table, in this dimension, gets one inventory per player. */
    public boolean instances(String lootTable, String dimension) {
        if (!enabled || lootTable == null) return false;
        if (excludedDimensions.contains(dimension)) return false;
        for (String rule : excludedLootTables) {
            if (rule.equals(lootTable)) return false;
            if (rule.endsWith(":*") && lootTable.startsWith(rule.substring(0, rule.length() - 1))) return false;
        }
        return true;
    }

    public long refreshTicks() {
        return Math.max(0, refreshMinutes) * 1200L;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** Reads the file, writing it with every default filled in when it is missing or incomplete. */
    public static Config load(Path file) throws IOException {
        Config config = null;
        if (Files.exists(file)) {
            try {
                config = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Config.class);
            } catch (JsonParseException e) {
                throw new IOException("unreadable " + file + ": " + e.getMessage(), e);
            }
        }
        if (config == null) config = new Config();
        if (config.excludedLootTables == null) config.excludedLootTables = new ArrayList<>();
        if (config.excludedDimensions == null) config.excludedDimensions = new ArrayList<>();
        config.save(file);
        return config;
    }

    public void save(Path file) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file, GSON.toJson(this), StandardCharsets.UTF_8);
    }
}
