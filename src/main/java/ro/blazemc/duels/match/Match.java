package ro.blazemc.duels.match;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import ro.blazemc.duels.arena.Arena;
import ro.blazemc.duels.instance.DuelInstance;
import ro.blazemc.duels.kit.Kit;
import ro.blazemc.duels.util.Text;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

public final class Match {
    private final UUID id;
    private final Kit kit;
    private final Arena arena;
    private final UUID playerOne;
    private final UUID playerTwo;
    private final String playerOneName;
    private final String playerTwoName;
    private final boolean ranked;
    private final DuelMode mode;
    private final boolean keepInventoryOne;
    private final boolean keepInventoryTwo;
    private DuelInstance instance;
    private Arena occupiedArena;
    private final long createdAt = System.currentTimeMillis();
    private final AtomicReference<MatchState> state = new AtomicReference<>(MatchState.WAITING);
    private UUID winner;
    private UUID loser;
    private boolean draw;
    private int countdownLeft;
    private long startedAt;
    private long endsAt;
    private BossBar bossBar;
    private Location freezeOne;
    private Location freezeTwo;
    private int teleportsReady;

    public Match(UUID id, Kit kit, Arena arena, Player one, Player two, boolean ranked) {
        this(id, kit, arena, one, two, ranked, kit == null ? DuelMode.OWN_INVENTORY : DuelMode.KIT, true, true);
    }

    public Match(UUID id, Kit kit, Arena arena, Player one, Player two, boolean ranked, DuelMode mode,
                 boolean keepInventoryOne, boolean keepInventoryTwo) {
        this.id = id;
        this.kit = kit;
        this.arena = arena;
        this.occupiedArena = arena;
        this.playerOne = one.getUniqueId();
        this.playerTwo = two.getUniqueId();
        this.playerOneName = one.getName();
        this.playerTwoName = two.getName();
        this.ranked = ranked;
        this.mode = mode == null ? DuelMode.KIT : mode;
        this.keepInventoryOne = keepInventoryOne;
        this.keepInventoryTwo = keepInventoryTwo;
        this.countdownLeft = kit == null ? 5 : Math.max(1, kit.countdown());
    }

    public Player playerOne() {
        return Bukkit.getPlayer(playerOne);
    }

    public Player playerTwo() {
        return Bukkit.getPlayer(playerTwo);
    }

    public Player opponent(UUID uuid) {
        return uuid.equals(playerOne) ? playerTwo() : playerOne();
    }

    public Player participant(UUID uuid) {
        if (uuid.equals(playerOne)) {
            return playerOne();
        }
        if (uuid.equals(playerTwo)) {
            return playerTwo();
        }
        return null;
    }

    public boolean isParticipant(UUID uuid) {
        return playerOne.equals(uuid) || playerTwo.equals(uuid);
    }

    public String nameOf(UUID uuid) {
        return uuid.equals(playerOne) ? playerOneName : playerTwoName;
    }

    public Location freezeFor(UUID uuid) {
        return uuid.equals(playerOne) ? freezeOne : freezeTwo;
    }

    public void freezeLocations(Location one, Location two) {
        this.freezeOne = one;
        this.freezeTwo = two;
    }

    public boolean tryState(MatchState expected, MatchState next) {
        return state.compareAndSet(expected, next);
    }

    public void state(MatchState next) {
        state.set(next);
    }

    public MatchState state() {
        return state.get();
    }

    public boolean active() {
        MatchState current = state.get();
        return current != MatchState.FINISHED && current != MatchState.RESTORING && current != MatchState.CLOSED;
    }

    public boolean fighting() {
        MatchState current = state.get();
        return current == MatchState.COUNTDOWN || current == MatchState.IN_PROGRESS;
    }

    public boolean countdown() {
        return state.get() == MatchState.COUNTDOWN;
    }

    public boolean inProgress() {
        return state.get() == MatchState.IN_PROGRESS;
    }

    public int remainingSeconds() {
        if (endsAt <= 0) {
            return 0;
        }
        return (int) Math.max(0, (endsAt - System.currentTimeMillis()) / 1000L);
    }

    public float bossProgress(int durationSeconds) {
        if (durationSeconds <= 0) {
            return 0f;
        }
        return Math.max(0f, Math.min(1f, remainingSeconds() / (float) durationSeconds));
    }

    public Component bossName() {
        return Text.parse("<white>" + playerOneName + " <dark_gray>vs</dark_gray> <white>" + playerTwoName
                + "  <gray>" + remainingSeconds() + "s");
    }

    public UUID id() {
        return id;
    }

    public Kit kit() {
        return kit;
    }

    public Arena arena() {
        return arena;
    }

    public Arena occupiedArena() {
        return occupiedArena;
    }

    public void occupiedArena(Arena occupiedArena) {
        this.occupiedArena = occupiedArena;
    }

    public DuelMode mode() {
        return mode;
    }

    public boolean ownInventory() {
        return mode == DuelMode.OWN_INVENTORY;
    }

    public boolean keepInventory(UUID uuid) {
        return uuid.equals(playerOne) ? keepInventoryOne : keepInventoryTwo;
    }

    public String kitId() {
        return kit == null ? "own" : kit.id();
    }

    public DuelInstance instance() {
        return instance;
    }

    public void instance(DuelInstance instance) {
        this.instance = instance;
    }

    public Arena playArena() {
        if (instance != null && instance.boundArena() != null) {
            return instance.boundArena();
        }
        if (occupiedArena != null) {
            occupiedArena.bindWorlds();
            return occupiedArena;
        }
        if (arena != null) {
            arena.bindWorlds();
        }
        return arena;
    }

    public Location spawnFor(UUID uuid) {
        Arena source = playArena();
        if (source == null) {
            return null;
        }
        return uuid.equals(playerOne) ? source.spawn1() : source.spawn2();
    }

    public Location spectatorSpawn() {
        Arena source = playArena();
        if (source == null) {
            return null;
        }
        return source.spectatorSpawn() != null ? source.spectatorSpawn() : source.spawn1();
    }

    public UUID playerOneId() {
        return playerOne;
    }

    public UUID playerTwoId() {
        return playerTwo;
    }

    public String playerOneName() {
        return playerOneName;
    }

    public String playerTwoName() {
        return playerTwoName;
    }

    public boolean ranked() {
        return ranked;
    }

    public UUID winner() {
        return winner;
    }

    public UUID loser() {
        return loser;
    }

    public boolean draw() {
        return draw;
    }

    public void finish(UUID winner, UUID loser, boolean draw) {
        this.winner = winner;
        this.loser = loser;
        this.draw = draw;
    }

    public int countdownLeft() {
        return countdownLeft;
    }

    public void countdownLeft(int countdownLeft) {
        this.countdownLeft = countdownLeft;
    }

    public void markStarted(long durationSeconds) {
        this.startedAt = System.currentTimeMillis();
        this.endsAt = startedAt + durationSeconds * 1000L;
    }

    public long createdAt() {
        return createdAt;
    }

    public long startedAt() {
        return startedAt;
    }

    public BossBar bossBar() {
        return bossBar;
    }

    public void bossBar(BossBar bossBar) {
        this.bossBar = bossBar;
    }

    public synchronized boolean markTeleported() {
        teleportsReady++;
        return teleportsReady >= 2;
    }
}
