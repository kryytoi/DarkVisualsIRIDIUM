package com.example.darkiridium.client.performance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldFrameBudgetTest {
    @Test
    void netherPressureDoesNotFollowThePlayerToTheOverworld() {
        var budget = new WorldFrameBudget();
        var nether = new Object();
        var overworld = new Object();
        budget.setWorld(nether);
        render(budget, nether, 0, 14_000, 50);
        assertEquals(2, budget.pressure());

        budget.setWorld(overworld);
        assertEquals(0, budget.pressure());
        render(budget, nether, 14_000, 28_000, 50);
        assertEquals(0, budget.pressure());
        render(budget, overworld, 28_000, 36_000, 16);
        assertEquals(0, budget.pressure());
    }

    @Test
    void requiresSustainedSlowFramesAndRecoversInTheSameWorld() {
        var budget = new WorldFrameBudget();
        var level = new Object();
        budget.setWorld(level);
        render(budget, level, 0, 4_000, 50);
        assertEquals(0, budget.pressure());
        budget.pause();
        render(budget, level, 20_000, 27_000, 50);
        assertEquals(1, budget.pressure());
        render(budget, level, 27_000, 42_000, 16);
        assertEquals(0, budget.pressure());
    }

    private static void render(WorldFrameBudget budget, Object level, long start, long end, long frameMs) {
        for (long ms = start; ms < end; ms += frameMs) budget.frame(level, ms * 1_000_000L, 60);
    }
}
