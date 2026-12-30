package dev.dynamicnature.shaders;

/**
 * What the mod needs to know about a shader mod. There is one implementation per kind of shader mod, and the rest of
 * the mod only ever talks to {@link ShaderSupport}.
 */
public interface ShaderBridge {
    /** There is no shader mod: everything is drawn by this mod itself. */
    ShaderBridge NONE = new ShaderBridge() {
        @Override
        public String name() {
            return "none";
        }

        @Override
        public boolean isShaderPackActive() {
            return false;
        }
    };

    String name();

    /** Whether a shader pack is switched on at this moment. Players can change it at any time. */
    boolean isShaderPackActive();
}
