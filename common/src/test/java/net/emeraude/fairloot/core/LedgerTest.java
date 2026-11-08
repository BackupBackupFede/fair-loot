package net.emeraude.fairloot.core;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LedgerTest {

    private static final UUID ALICE = UUID.randomUUID();
    private static final UUID BOB = UUID.randomUUID();
    private static final String CHEST = Ledger.key("minecraft:overworld", 1, 64, -2);

    @Test
    void eachPlayerHasTheirOwn() {
        Ledger<String> ledger = new Ledger<>();
        assertNull(ledger.current(CHEST, ALICE, 0, 0));
        ledger.put(CHEST, ALICE, "alice loot", 0);
        assertEquals("alice loot", ledger.current(CHEST, ALICE, 100, 0).items());
        assertNull(ledger.current(CHEST, BOB, 100, 0));
        assertEquals(1, ledger.holders(CHEST).size());
    }

    @Test
    void neverExpiresWithoutRefresh() {
        Ledger<String> ledger = new Ledger<>();
        ledger.put(CHEST, ALICE, "loot", 0);
        assertNotNull(ledger.current(CHEST, ALICE, Long.MAX_VALUE / 2, 0));
    }

    @Test
    void refreshExpiresAtTheBoundary() {
        Ledger<String> ledger = new Ledger<>();
        ledger.put(CHEST, ALICE, "loot", 1000);
        assertNotNull(ledger.current(CHEST, ALICE, 1999, 1000));
        assertNull(ledger.current(CHEST, ALICE, 2000, 1000));
    }

    @Test
    void forgetClearsEveryone() {
        Ledger<String> ledger = new Ledger<>();
        ledger.put(CHEST, ALICE, "a", 0);
        ledger.put(CHEST, BOB, "b", 0);
        assertEquals(2, ledger.forget(CHEST).size());
        assertFalse(ledger.has(CHEST));
        assertTrue(ledger.forget(CHEST).isEmpty());
    }

    @Test
    void dirtyTracksChangesNotRestores() {
        Ledger<String> ledger = new Ledger<>();
        ledger.restore(CHEST, ALICE, "from disk", 5);
        assertFalse(ledger.dirty());
        assertEquals(5, ledger.current(CHEST, ALICE, 5, 0).rolledAt());
        ledger.put(CHEST, BOB, "new", 6);
        assertTrue(ledger.dirty());
        ledger.markSaved();
        assertFalse(ledger.dirty());
    }

    @Test
    void keysAreDistinctPerDimensionAndPosition() {
        assertNotEquals(Ledger.key("minecraft:overworld", 1, 2, 3), Ledger.key("minecraft:the_nether", 1, 2, 3));
        assertNotEquals(Ledger.key("minecraft:overworld", 12, 3, 4), Ledger.key("minecraft:overworld", 1, 23, 4));
    }
}
