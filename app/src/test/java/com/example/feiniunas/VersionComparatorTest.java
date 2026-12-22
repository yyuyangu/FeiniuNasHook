package com.example.feiniunas;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class VersionComparatorTest {
    @Test
    public void comparesReleaseVersions() {
        assertEquals(0, VersionComparator.compare("1.1.0", "v1.1.0"));
        assertTrue(VersionComparator.compare("1.10.0", "1.9.9") > 0);
        assertTrue(VersionComparator.compare("1.0.9", "1.1.0") < 0);
        assertEquals(0, VersionComparator.compare("1.1.0+build5", "1.1.0"));
    }

    @Test
    public void comparesPrereleaseVersions() {
        assertTrue(VersionComparator.compare("1.1.0", "1.1.0-beta.1") > 0);
        assertTrue(VersionComparator.compare("1.0.0-beta.2", "1.0.0-beta.11") < 0);
        assertTrue(VersionComparator.compare("1.0.0-alpha", "1.0.0") < 0);
    }
}
