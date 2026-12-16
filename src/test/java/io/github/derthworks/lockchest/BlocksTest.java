package io.github.derthworks.lockchest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

class BlocksTest {
    @Test
    void blockIdsMatchInAnyForm() {
        assertTrue(Blocks.pattern("BEACON").matcher("BEACON").matches());
        assertTrue(Blocks.pattern("minecraft:beacon").matcher("BEACON").matches());
        assertTrue(Blocks.pattern(" Beacon ").matcher("BEACON").matches());
        assertFalse(Blocks.pattern("BEACON").matcher("BEACON_X").matches());
    }

    @Test
    void wildcardsPickUpNewBlocks() {
        assertTrue(Blocks.pattern("*_DOOR").matcher("PALE_OAK_DOOR").matches());
        assertFalse(Blocks.pattern("*_DOOR").matcher("OAK_TRAPDOOR").matches());
        assertTrue(Blocks.pattern("*SHULKER_BOX").matcher("SHULKER_BOX").matches());
        assertTrue(Blocks.pattern("*COPPER_CHEST").matcher("WAXED_OXIDIZED_COPPER_CHEST").matches());
    }

    @Test
    void standingSignFacesThePlayer() {
        assertEquals(BlockFace.SOUTH, Blocks.facing(180f));
        assertEquals(BlockFace.NORTH, Blocks.facing(0f));
        assertEquals(BlockFace.EAST, Blocks.facing(90f));
        assertEquals(BlockFace.WEST, Blocks.facing(-90f));
    }
}
