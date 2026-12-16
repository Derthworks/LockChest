package io.github.derthworks.lockchest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LockTest {
    private final UUID owner = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();

    @Test
    void membersRoundTrip() {
        List<UUID> ids = List.of(owner, friend);
        assertEquals(ids, Lock.decode(Lock.encode(ids)));
        assertTrue(Lock.decode("").isEmpty());
        assertEquals(List.of(friend), Lock.decode("broken," + friend));
    }

    @Test
    void ownerIsNeverAMember() {
        Lock lock = new Lock(new BlockKey("world", 1, 64, 1), owner, "Owner", true, 0);
        assertFalse(lock.addMember(owner));
        assertTrue(lock.addMember(friend));
        assertTrue(lock.canUse(friend));
        lock.owner(friend, "Friend");
        assertTrue(lock.members().isEmpty());
        assertTrue(lock.isOwner(friend));
        assertFalse(lock.canUse(owner));
    }

    @Test
    void chunkKeysWorkForNegativeCoordinates() {
        assertEquals(BlockKey.chunk(-1, -1), new BlockKey("w", -5, 0, -16).chunk());
        assertEquals(BlockKey.chunk(0, -2), new BlockKey("w", 15, 0, -17).chunk());
    }

    @Test
    void lockCountBuckets() {
        assertEquals("0", LockChest.bucket(0));
        assertEquals("100-999", LockChest.bucket(100));
        assertEquals("10000+", LockChest.bucket(50000));
    }
}
