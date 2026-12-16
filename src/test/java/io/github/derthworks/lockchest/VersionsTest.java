package io.github.derthworks.lockchest;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class VersionsTest {
    @Test
    void comparesByNumberNotText() {
        assertTrue(Versions.newer("1.10.0", "1.9.2"));
        assertTrue(Versions.newer("1.1.0", "1.0.0"));
        assertTrue(Versions.newer("2", "1.9.9"));
        assertFalse(Versions.newer("1.1.0", "1.1.0"));
        assertFalse(Versions.newer("1.0.9", "1.1.0"));
    }

    @Test
    void readsMinecraftVersionFromServer() {
        assertEquals("1.21.4", Versions.game("1.21.4-R0.1-SNAPSHOT"));
        assertEquals("26.4", Versions.game("26.4.build.71-alpha"));
        assertEquals("1.20.6", Versions.game("1.20.6-R0.1-SNAPSHOT"));
    }

    @Test
    void ignoresPrefixAndSuffix() {
        assertEquals(0, Versions.compare("v1.2.0", "1.2.0"));
        assertEquals(0, Versions.compare("1.2.0-SNAPSHOT", "1.2"));
        assertTrue(Versions.newer("1.2.1+build.5", "1.2.0"));
    }
}
