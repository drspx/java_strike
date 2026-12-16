package dev;

import org.junit.jupiter.api.Test;

import java.awt.Polygon;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VisibilityTest {

    @Test
    void openGroundIsVisibleWithinRadiusOnly() {
        Polygon view = Visibility.compute(500, 400, 300, List.of());
        assertTrue(view.contains(600, 400));
        assertTrue(view.contains(500, 150));
        assertFalse(view.contains(500, 50));
        assertFalse(view.contains(900, 400));
    }

    @Test
    void wallHidesWhatIsBehindIt() {
        Polygon view = Visibility.compute(500, 400, 300, List.of(new Obstacle(600, 300, 20, 200)));
        assertTrue(view.contains(580, 400), "in front of the wall");
        assertFalse(view.contains(680, 400), "behind the wall");
        assertTrue(view.contains(500, 250), "beside the wall is still visible");
    }

    @Test
    void wallEdgeLeavesPeripheryVisible() {
        Polygon view = Visibility.compute(500, 400, 300, List.of(new Obstacle(600, 380, 20, 40)));
        assertFalse(view.contains(680, 400));
        assertTrue(view.contains(680, 330), "can see around a short wall");
    }
}
