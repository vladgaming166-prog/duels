package ro.blazemc.duels.statistics;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PlayerStats {
    private static final Gson GSON = new Gson();
    private static final Type MAP_TYPE = new TypeToken<Map<String, KitStat>>() {}.getType();

    private final UUID uuid;
    private String name;
    private int wins;
    private int losses;
    private int matches;
    private int kills;
    private int deaths;
    private int streak;
    private int bestStreak;
    private int elo;
    private int rankedWins;
    private int rankedLosses;
    private int unrankedWins;
    private int unrankedLosses;
    private int lossStreak;
    private int placementsLeft = 5;
    private String previousRank = "bronze";
    private String currentRank = "bronze";
    private String favoriteKit = "-";
    private final Map<String, KitStat> kitStats = new HashMap<>();
    private volatile boolean dirty;

    public PlayerStats(UUID uuid, String name, int startingElo) {
        this.uuid = uuid;
        this.name = name;
        this.elo = startingElo;
    }

    public synchronized void recordWin(String kitId, int newElo) {
        recordWin(kitId, newElo, true);
    }

    public synchronized void recordWin(String kitId, int newElo, boolean ranked) {
        wins++;
        matches++;
        kills++;
        streak++;
        lossStreak = 0;
        bestStreak = Math.max(bestStreak, streak);
        this.elo = newElo;
        if (ranked) {
            rankedWins++;
            if (placementsLeft > 0) {
                placementsLeft--;
            }
        } else {
            unrankedWins++;
        }
        kit(kitId).wins++;
        refreshFavorite();
        dirty = true;
    }

    public synchronized void recordLoss(String kitId, int newElo) {
        recordLoss(kitId, newElo, true);
    }

    public synchronized void recordLoss(String kitId, int newElo, boolean ranked) {
        losses++;
        matches++;
        deaths++;
        streak = 0;
        lossStreak++;
        this.elo = newElo;
        if (ranked) {
            rankedLosses++;
            if (placementsLeft > 0) {
                placementsLeft--;
            }
        } else {
            unrankedLosses++;
        }
        kit(kitId).losses++;
        refreshFavorite();
        dirty = true;
    }

    public synchronized void recordDraw(String kitId) {
        matches++;
        streak = 0;
        kit(kitId).draws++;
        dirty = true;
    }

    private KitStat kit(String kitId) {
        return kitStats.computeIfAbsent(kitId == null ? "unknown" : kitId, key -> new KitStat());
    }

    private void refreshFavorite() {
        String best = favoriteKit;
        int bestMatches = -1;
        for (Map.Entry<String, KitStat> entry : kitStats.entrySet()) {
            int total = entry.getValue().wins + entry.getValue().losses;
            if (total > bestMatches) {
                bestMatches = total;
                best = entry.getKey();
            }
        }
        if (best != null) {
            favoriteKit = best;
        }
    }

    public double winRate() {
        if (matches <= 0) {
            return 0.0;
        }
        return (wins * 100.0) / matches;
    }

    public String kitStatsJson() {
        synchronized (this) {
            return GSON.toJson(kitStats);
        }
    }

    public void loadKitStats(String json) {
        if (json == null || json.isBlank()) {
            return;
        }
        Map<String, KitStat> parsed = GSON.fromJson(json, MAP_TYPE);
        if (parsed != null) {
            kitStats.clear();
            kitStats.putAll(parsed);
        }
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }

    public void name(String name) {
        this.name = name;
        dirty = true;
    }

    public int wins() {
        return wins;
    }

    public void wins(int wins) {
        this.wins = wins;
    }

    public int losses() {
        return losses;
    }

    public void losses(int losses) {
        this.losses = losses;
    }

    public int matches() {
        return matches;
    }

    public void matches(int matches) {
        this.matches = matches;
    }

    public int kills() {
        return kills;
    }

    public void kills(int kills) {
        this.kills = kills;
    }

    public int deaths() {
        return deaths;
    }

    public void deaths(int deaths) {
        this.deaths = deaths;
    }

    public int streak() {
        return streak;
    }

    public void streak(int streak) {
        this.streak = streak;
    }

    public int bestStreak() {
        return bestStreak;
    }

    public void bestStreak(int bestStreak) {
        this.bestStreak = bestStreak;
    }

    public int elo() {
        return elo;
    }

    public void elo(int elo) {
        this.elo = elo;
        dirty = true;
    }

    public int rankedWins() {
        return rankedWins;
    }

    public void rankedWins(int rankedWins) {
        this.rankedWins = rankedWins;
    }

    public int rankedLosses() {
        return rankedLosses;
    }

    public void rankedLosses(int rankedLosses) {
        this.rankedLosses = rankedLosses;
    }

    public int unrankedWins() {
        return unrankedWins;
    }

    public void unrankedWins(int unrankedWins) {
        this.unrankedWins = unrankedWins;
    }

    public int unrankedLosses() {
        return unrankedLosses;
    }

    public void unrankedLosses(int unrankedLosses) {
        this.unrankedLosses = unrankedLosses;
    }

    public int lossStreak() {
        return lossStreak;
    }

    public void lossStreak(int lossStreak) {
        this.lossStreak = lossStreak;
    }

    public int placementsLeft() {
        return placementsLeft;
    }

    public void placementsLeft(int placementsLeft) {
        this.placementsLeft = placementsLeft;
        dirty = true;
    }

    public String previousRank() {
        return previousRank;
    }

    public void previousRank(String previousRank) {
        this.previousRank = previousRank == null ? "bronze" : previousRank;
        dirty = true;
    }

    public String currentRank() {
        return currentRank == null || currentRank.isBlank() ? "bronze" : currentRank;
    }

    public void currentRank(String currentRank) {
        this.currentRank = currentRank == null || currentRank.isBlank() ? "bronze" : currentRank;
        dirty = true;
    }

    public String favoriteKit() {
        return favoriteKit == null || favoriteKit.isBlank() ? "-" : favoriteKit;
    }

    public void favoriteKit(String favoriteKit) {
        this.favoriteKit = favoriteKit;
    }

    public boolean dirty() {
        return dirty;
    }

    public void clearDirty() {
        dirty = false;
    }

    public static final class KitStat {
        int wins;
        int losses;
        int draws;
    }
}
