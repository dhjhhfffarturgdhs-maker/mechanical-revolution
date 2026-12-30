package dev.dynamicnature.simulation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Keeps the snapshot of a dimension in the world folder, in the file {@code data/dynamicnature.dat}. */
public final class NatureSavedData extends SavedData {
    // The last argument would be Minecraft's own data fixer. Fabric API allows null for data of mods.
    private static final SavedDataType<NatureSavedData> TYPE = new SavedDataType<>("dynamicnature",
            () -> new NatureSavedData(NatureSnapshot.DEFAULT, true),
            NatureCodecs.SNAPSHOT.xmap(snapshot -> new NatureSavedData(snapshot, false), NatureSavedData::snapshot),
            null);

    private final boolean fresh;
    private NatureSnapshot snapshot;

    private NatureSavedData(NatureSnapshot snapshot, boolean fresh) {
        this.snapshot = snapshot;
        this.fresh = fresh;
    }

    public static NatureSavedData of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** {@code true} if this world has never been used with the mod before. */
    public boolean isFresh() {
        return fresh;
    }

    public NatureSnapshot snapshot() {
        return snapshot;
    }

    public void update(NatureSnapshot newSnapshot) {
        snapshot = newSnapshot;
        setDirty();
    }
}
