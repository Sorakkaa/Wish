package com.wish.client.features;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ArmorDyeCatalogTest {

    @Test
    void containsAllCategoriesAndLookupWorks() {
        List<ArmorDyeCatalog.DyeEntry> mc = new ArrayList<>();
        ArmorDyeCatalog.populateFiltered(ArmorDyeCatalog.DyeCategory.MINECRAFT, "", mc);
        assertEquals(16, mc.size());

        List<ArmorDyeCatalog.DyeEntry> hp = new ArrayList<>();
        ArmorDyeCatalog.populateFiltered(ArmorDyeCatalog.DyeCategory.HYPIXEL, "", hp);
        assertEquals(42, hp.size());

        List<ArmorDyeCatalog.DyeEntry> anim = new ArrayList<>();
        ArmorDyeCatalog.populateFiltered(ArmorDyeCatalog.DyeCategory.ANIMATED, "", anim);
        assertEquals(27, anim.size());

        ArmorDyeCatalog.DyeEntry necron = ArmorDyeCatalog.findById("hp_necron");
        assertNotNull(necron);
        assertFalse(necron.isAnimated());
        assertEquals(0xE7413C, necron.resolveRgb(0L));
    }

    @Test
    void animatedDyesInterpolateSmoothlyAcrossTime() {
        ArmorDyeCatalog.DyeEntry aurora = ArmorDyeCatalog.findById("anim_aurora");
        assertNotNull(aurora);
        assertTrue(aurora.isAnimated());

        int c0 = aurora.resolveRgb(0L);
        int cMid = aurora.resolveRgb(aurora.cycleMs() / 2L);
        assertNotEquals(c0, cMid);
        assertEquals(c0, aurora.resolveRgb(aurora.cycleMs()));
    }
}
