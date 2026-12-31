package fr.traqueur.ingenia.internal.nms;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NmsAdapterTest {

    @Test
    void choosesTheModuleOfTheVersion() {
        assertEquals("v1_21", NmsAdapter.module("1.21.4"));
        assertEquals("v1_21", NmsAdapter.module("1.21.11"));
        assertEquals("v26", NmsAdapter.module("26.4.1"));
        assertNull(NmsAdapter.module("1.22"));
        assertNull(NmsAdapter.module("27.1"));
    }
}
