package dev.dynamicnature.shaders;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Optional;

/**
 * Talks to Iris, and to other mods that contain the public Iris API.
 *
 * <p>The API is looked up by name while the game runs. The mod therefore starts without any shader mod, and it needs no
 * shader mod to be compiled.</p>
 */
final class IrisBridge implements ShaderBridge {
    private static final String API_CLASS = "net.irisshaders.iris.api.v0.IrisApi";

    private final MethodHandle shaderPackInUse;
    private boolean broken;

    private IrisBridge(MethodHandle shaderPackInUse) {
        this.shaderPackInUse = shaderPackInUse;
    }

    /** Empty if there is no Iris API in this game. */
    static Optional<ShaderBridge> find() {
        try {
            Class<?> api = Class.forName(API_CLASS);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Object instance = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
            MethodHandle inUse = lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(instance);
            return Optional.of(new IrisBridge(inUse));
        } catch (ClassNotFoundException absent) {
            return Optional.empty();
        } catch (Throwable problem) {
            ShaderSupport.warn("The Iris API exists but cannot be used", problem);
            return Optional.empty();
        }
    }

    @Override
    public String name() {
        return "Iris API";
    }

    @Override
    public boolean isShaderPackActive() {
        if (broken) return true;
        try {
            return (boolean) shaderPackInUse.invoke();
        } catch (Throwable problem) {
            broken = true;
            ShaderSupport.warn("The Iris API stopped working, using the compatible effects from now on", problem);
            return true;
        }
    }
}
