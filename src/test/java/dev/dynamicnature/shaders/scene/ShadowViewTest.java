package dev.dynamicnature.shaders.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class ShadowViewTest {
    private static final Vector3f MORNING = new Vector3f(0.8F, 0.55F, 0.2F).normalize();
    private static final Vector3f ABOVE = new Vector3f(0.0F, 1.0F, 0.0F);

    @Test
    void theMiddleOfTheWorldIsTheMiddleOfTheMap() {
        ShadowView view = new ShadowView(1000.0, 72.0, -2000.0, MORNING, 88.0, 200.0);
        Vector3f place = view.toMap(1000.0, 72.0, -2000.0).transformPosition(new Vector3f());
        assertEquals(0.5, place.x, 1.0e-5);
        assertEquals(0.5, place.y, 1.0e-5);
        assertEquals(0.5, place.z, 1.0e-5);
    }

    @Test
    void whateverIsNearerToTheLightHasTheSmallerDepth() {
        for (Vector3f light : new Vector3f[] {MORNING, ABOVE, new Vector3f(-0.99F, 0.1F, 0.05F).normalize()}) {
            Matrix4f map = new ShadowView(0.0, 64.0, 0.0, light, 88.0, 200.0).toMap(0.0, 64.0, 0.0);
            Vector3f here = map.transformPosition(new Vector3f(3.0F, 1.0F, -5.0F));
            Vector3f towardsLight = map.transformPosition(new Vector3f(3.0F, 1.0F, -5.0F).add(new Vector3f(light).mul(20.0F)));
            assertTrue(towardsLight.z < here.z, "depth");
            // On the way to the light nothing moves sideways. Otherwise a tree would not shade the ground behind it.
            assertEquals(here.x, towardsLight.x, 1.0e-4);
            assertEquals(here.y, towardsLight.y, 1.0e-4);
        }
    }

    @Test
    void aBlockIsEquallyWideInEveryDirection() {
        Matrix4f map = new ShadowView(0.0, 64.0, 0.0, ABOVE, 100.0, 300.0).toMap(0.0, 64.0, 0.0);
        Vector3f origin = map.transformPosition(new Vector3f());
        assertEquals(1.0 / 200.0, map.transformPosition(new Vector3f(1.0F, 0.0F, 0.0F)).distance(origin), 1.0e-5);
        assertEquals(1.0 / 200.0, map.transformPosition(new Vector3f(0.0F, 0.0F, 1.0F)).distance(origin), 1.0e-5);
        assertEquals(1.0 / 600.0, map.transformPosition(new Vector3f(0.0F, 1.0F, 0.0F)).distance(origin), 1.0e-5);
    }

    @Test
    void theMapOnlyMovesInSteps() {
        ShadowView first = new ShadowView(104.0, 72.0, 104.0, MORNING, 88.0, 200.0);
        ShadowView second = new ShadowView(107.0, 73.5, 101.0, MORNING, 88.0, 200.0);
        assertEquals(first.middleX(), second.middleX(), 0.0);
        assertEquals(first.middleY(), second.middleY(), 0.0);
        assertEquals(first.middleZ(), second.middleZ(), 0.0);
        assertTrue(second.distanceTo(107.0, 73.5, 101.0) < 8.0, "the player must stay near the middle");
    }

    @Test
    void sectionsInViewAreFoundAndOthersAreLeftOut() {
        ShadowView view = new ShadowView(0.0, 64.0, 0.0, MORNING, 88.0, 200.0);
        assertTrue(view.sees(0, 64, 0), "around the player");
        assertTrue(view.sees(Math.round(MORNING.x * 120.0F), 64 + Math.round(MORNING.y * 120.0F), 16), "a mountain towards the sun");
        assertFalse(view.sees(-400, 64, 0), "far away in the other direction");
        assertFalse(view.sees(0, 64, 300), "far to the side");
    }

    @Test
    void noCornerOfTheMapIsForgotten() {
        ShadowView view = new ShadowView(8.0, 64.0, 8.0, MORNING, 88.0, 200.0);
        Matrix4f clip = view.toClip();
        int around = view.sectionsAround() + 2;
        for (int x = -around; x <= around; x++) {
            for (int y = -4; y < 20; y++) {
                for (int z = -around; z <= around; z++) {
                    Vector3f middle = clip.transformPosition(new Vector3f((float) (x * 16 + 8 - view.middleX()), (float) (y * 16 + 8 - view.middleY()), (float) (z * 16 + 8 - view.middleZ())));
                    boolean inside = Math.abs(middle.x) < 1.0F && Math.abs(middle.y) < 1.0F && Math.abs(middle.z) < 0.9F;
                    if (!inside) continue;
                    assertTrue(view.sees(x * 16, y * 16, z * 16), "missing " + x + " " + y + " " + z);
                    assertTrue(Math.abs(x) <= view.sectionsAround() && Math.abs(z) <= view.sectionsAround(), "outside the search");
                }
            }
        }
    }
}
