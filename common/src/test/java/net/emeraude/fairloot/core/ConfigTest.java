package net.emeraude.fairloot.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConfigTest {

    @Test
    void everyLootTableIsInstancedByDefault() {
        Config config = new Config();
        assertTrue(config.instances("minecraft:chests/simple_dungeon", "minecraft:overworld"));
        assertFalse(config.instances(null, "minecraft:overworld"));
    }

    @Test
    void disabledInstancesNothing() {
        Config config = new Config();
        config.enabled = false;
        assertFalse(config.instances("minecraft:chests/simple_dungeon", "minecraft:overworld"));
    }

    @Test
    void exclusionsByIdNamespaceAndDimension() {
        Config config = new Config();
        config.excludedLootTables = List.of("minecraft:chests/end_city_treasure", "somemod:*");
        config.excludedDimensions = List.of("minecraft:the_nether");
        assertFalse(config.instances("minecraft:chests/end_city_treasure", "minecraft:the_end"));
        assertTrue(config.instances("minecraft:chests/end_city_treasure_2", "minecraft:the_end"));
        assertFalse(config.instances("somemod:chests/tower", "minecraft:overworld"));
        assertTrue(config.instances("somemodextra:chests/tower", "minecraft:overworld"));
        assertFalse(config.instances("minecraft:chests/nether_bridge", "minecraft:the_nether"));
    }

    @Test
    void refreshInTicks() {
        Config config = new Config();
        assertEquals(0, config.refreshTicks());
        config.refreshMinutes = 30;
        assertEquals(36_000, config.refreshTicks());
        config.refreshMinutes = -5;
        assertEquals(0, config.refreshTicks());
    }

    @Test
    void loadFillsDefaultsAndWritesThem(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("fairloot.json");
        Files.writeString(file, "{\"refreshMinutes\": 10, \"excludedLootTables\": null}");
        Config config = Config.load(file);
        assertEquals(10, config.refreshMinutes);
        assertTrue(config.enabled);
        assertNotNull(config.excludedLootTables);
        assertTrue(Files.readString(file).contains("protectBreaking"));
    }

    @Test
    void brokenFileIsAnError(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("fairloot.json");
        Files.writeString(file, "{ not json");
        assertThrows(java.io.IOException.class, () -> Config.load(file));
    }
}
