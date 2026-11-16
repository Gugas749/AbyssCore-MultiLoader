package com.gugas749.abysscore.api.gui.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The two positioning conventions must read saved numbers exactly as AbyssOrigins / AbyssMagic did. */
class HudPositioningTest {

    private static final int SW = 427, SH = 240;   // a 1280x720 window at GUI scale 3

    // -- ALIGNED (AbyssOrigins' convention) -------------------------------------

    @Test
    void alignedMatchesTheOldOriginsFormula() {
        HudBounds bounds = HudBounds.ofSize(136, 26);
        HudPlacement p = new HudPlacement(HudAnchor.BOTTOM_RIGHT, -10, -6, 1.25f, true);
        HudBox box = HudPositioning.ALIGNED.place(p, bounds, 1.25f, SW, SH);

        // Old code: w = ceil(size * scale), x = round(fx * (sw - w)) + offsetX, clamped on screen
        int w = (int) Math.ceil(136 * 1.25f), h = (int) Math.ceil(26 * 1.25f);
        assertEquals(w, box.w());
        assertEquals(h, box.h());
        assertEquals(Math.round(1f * (SW - w)) - 10, box.x());
        assertEquals(Math.round(1f * (SH - h)) - 6, box.y());
    }

    @Test
    void alignedKeepsTheBoxOnScreen() {
        HudBounds bounds = HudBounds.ofSize(50, 20);
        HudBox box = HudPositioning.ALIGNED.place(HudPlacement.at(HudAnchor.TOP_LEFT, -500, 9000), bounds, 1f, SW, SH);
        assertEquals(0, box.x());
        assertEquals(SH - 20, box.y());
    }

    @Test
    void alignedMoveToRoundTripsAndPicksTheNearestAnchor() {
        HudBounds bounds = HudBounds.ofSize(40, 30);
        HudPlacement start = new HudPlacement(null, 0, 0, 1f, false);
        HudPlacement moved = HudPositioning.ALIGNED.moveTo(start, bounds, 1f, 380, 200, SW, SH);

        assertEquals(HudAnchor.BOTTOM_RIGHT, moved.anchor());
        assertFalse(moved.visible(), "visibility is kept");
        HudBox box = HudPositioning.ALIGNED.place(moved, bounds, 1f, SW, SH);
        assertEquals(380, box.x());
        assertEquals(200, box.y());
    }

    @Test
    void alignedElementStaysPinnedToItsCornerWhenTheScreenGrows() {
        HudBounds bounds = HudBounds.ofSize(40, 30);
        HudPlacement moved = HudPositioning.ALIGNED.moveTo(HudPlacement.auto(), bounds, 1f, SW - 40 - 6, 4, SW, SH);
        HudBox bigger = HudPositioning.ALIGNED.place(moved, bounds, 1f, SW + 100, SH);
        assertEquals(SW + 100 - 40 - 6, bigger.x(), "6 px from the right edge, like before");
    }

    // -- ORIGIN (AbyssMagic's convention) ---------------------------------------

    @Test
    void originMatchesTheOldMagicFormula() {
        // The mana phial: drawn around its centre, default MIDDLE_LEFT +14, 0
        HudBounds bounds = new HudBounds(-14, -64, 14, 68);
        HudPlacement p = new HudPlacement(HudAnchor.CENTER_LEFT, 14, 0, 1.5f, true);
        HudBox box = HudPositioning.ORIGIN.place(p, bounds, 1.5f, SW, SH);

        // Old code: origin = clamp(sw * fx + x, 0, sw); box = origin + bounds * scale
        float ox = 14, oy = SH * 0.5f;
        assertEquals(ox - 14 * 1.5f, box.x(), 1e-4);
        assertEquals(oy - 64 * 1.5f, box.y(), 1e-4);
        assertEquals(28 * 1.5f, box.w(), 1e-4);
        assertEquals(132 * 1.5f, box.h(), 1e-4);
    }

    @Test
    void originClampsTheOriginNotTheBox() {
        HudBounds bounds = new HudBounds(-13, -13, 13, 13);
        HudBox box = HudPositioning.ORIGIN.place(HudPlacement.at(HudAnchor.TOP_LEFT, -50, -50), bounds, 1f, SW, SH);
        assertEquals(-13, box.x(), 1e-4);
        assertEquals(-13, box.y(), 1e-4);
    }

    @Test
    void originMoveToRoundTripsAndKeepsTheWholeBoxOnScreen() {
        HudBounds bounds = new HudBounds(-13, -13, 13, 13);
        HudPlacement moved = HudPositioning.ORIGIN.moveTo(HudPlacement.at(HudAnchor.CENTER, 0, 0), bounds, 1f, 100, 50, SW, SH);
        HudBox box = HudPositioning.ORIGIN.place(moved, bounds, 1f, SW, SH);
        assertEquals(100, box.x(), 1e-4);
        assertEquals(50, box.y(), 1e-4);

        HudPlacement offScreen = HudPositioning.ORIGIN.moveTo(moved, bounds, 1f, -40, SH + 40, SW, SH);
        HudBox clamped = HudPositioning.ORIGIN.place(offScreen, bounds, 1f, SW, SH);
        assertEquals(0, clamped.x(), 1e-4);
        assertEquals(SH - 26, clamped.y(), 1e-4);
        assertEquals(HudAnchor.BOTTOM_LEFT, offScreen.anchor());
    }

    @Test
    void autoPlacementsAreNotPlacedByThePositioning() {
        assertThrows(IllegalArgumentException.class,
                () -> HudPositioning.ALIGNED.place(HudPlacement.auto(), HudBounds.ofSize(1, 1), 1f, SW, SH));
    }

    // -- Anchors ----------------------------------------------------------------

    @Test
    void anchorsAreRowMajorSoModEnumsCanMapByOrdinal() {
        HudAnchor[] all = HudAnchor.values();
        for (int i = 0; i < all.length; i++) {
            assertEquals((i % 3) / 2f, all[i].fx, 1e-6);
            assertEquals((i / 3) / 2f, all[i].fy, 1e-6);
            assertSame(all[i], HudAnchor.of(i % 3, i / 3));
        }
    }

    @Test
    void nearestUsesScreenThirds() {
        assertEquals(HudAnchor.TOP_LEFT, HudAnchor.nearest(0.1f, 0.2f));
        assertEquals(HudAnchor.CENTER, HudAnchor.nearest(0.5f, 0.5f));
        assertEquals(HudAnchor.BOTTOM_RIGHT, HudAnchor.nearest(0.9f, 0.99f));
        assertEquals(HudAnchor.CENTER_RIGHT, HudAnchor.nearest(2 / 3f, 0.4f));
    }
}
