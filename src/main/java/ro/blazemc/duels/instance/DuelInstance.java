package ro.blazemc.duels.instance;

import org.bukkit.World;
import ro.blazemc.duels.arena.Arena;

import java.io.File;
import java.util.UUID;

public final class DuelInstance {
    private final long numericId;
    private final String worldName;
    private final File folder;
    private final File metadataFile;
    private UUID matchId;
    private World world;
    private Arena boundArena;

    public DuelInstance(long numericId, String worldName, File folder, File metadataFile) {
        this.numericId = numericId;
        this.worldName = worldName;
        this.folder = folder;
        this.metadataFile = metadataFile;
    }

    public long numericId() {
        return numericId;
    }

    public String worldName() {
        return worldName;
    }

    public File folder() {
        return folder;
    }

    public File metadataFile() {
        return metadataFile;
    }

    public UUID matchId() {
        return matchId;
    }

    public void matchId(UUID matchId) {
        this.matchId = matchId;
    }

    public World world() {
        return world;
    }

    public void world(World world) {
        this.world = world;
    }

    public Arena boundArena() {
        return boundArena;
    }

    public void boundArena(Arena boundArena) {
        this.boundArena = boundArena;
    }
}
