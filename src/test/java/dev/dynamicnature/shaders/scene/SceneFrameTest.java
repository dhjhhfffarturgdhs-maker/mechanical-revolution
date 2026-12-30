package dev.dynamicnature.shaders.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dynamicnature.shaders.scene.SceneFrame.Row;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class SceneFrameTest {
    /** Java and the shaders read the same memory. If one side changes the order, all pictures would be nonsense. */
    @Test
    void theShaderReadsTheNumbersInTheSameOrder() throws IOException {
        List<String> expected = new ArrayList<>(List.of("mat4 CameraToWorld", "mat4 SunMap", "mat4 SkyMap"));
        for (Row row : Row.values()) expected.add("vec4 " + camelCase(row.name()));
        String source = read("/assets/dynamicnature/shaders/include/frame.glsl");
        String block = source.substring(source.indexOf("uniform NatureFrame {"), source.indexOf("};"));
        List<String> found = new ArrayList<>();
        Matcher line = Pattern.compile("(mat4|vec4) (\\w+);").matcher(block);
        while (line.find()) found.add(line.group(1) + " " + line.group(2));
        assertEquals(expected, found);
    }

    @Test
    void everyRowIsWrittenToItsPlace() {
        SceneFrame frame = new SceneFrame();
        for (Row row : Row.values()) frame.set(row, row.ordinal(), row.ordinal() + 0.25, row.ordinal() + 0.5, row.ordinal() + 0.75);
        ByteBuffer memory = ByteBuffer.allocateDirect(SceneFrame.BYTES).order(ByteOrder.nativeOrder());
        frame.writeTo(memory);
        assertEquals(1.0F, memory.getFloat(0), 0.0F);
        for (Row row : Row.values()) {
            int start = 3 * 64 + row.ordinal() * 16;
            for (int i = 0; i < 4; i++) assertEquals(row.ordinal() + i * 0.25F, memory.getFloat(start + i * 4), 0.0F);
        }
        assertEquals(SceneFrame.BYTES, 3 * 64 + Row.values().length * 16);
    }

    @Test
    void positionsStartAgain() {
        assertEquals(0.0, SceneFrame.wrap(SceneFrame.WRAP), 1.0e-9);
        assertEquals(SceneFrame.WRAP - 1.0, SceneFrame.wrap(-1.0), 1.0e-9);
        assertTrue(SceneFrame.wrap(29_999_984.3) < SceneFrame.WRAP, "far from the middle of the world");
    }

    private static String camelCase(String name) {
        StringBuilder result = new StringBuilder();
        for (String part : name.split("_")) result.append(part.charAt(0)).append(part.substring(1).toLowerCase(java.util.Locale.ROOT));
        return result.toString();
    }

    private static String read(String path) throws IOException {
        try (InputStream stream = SceneFrameTest.class.getResourceAsStream(path)) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
