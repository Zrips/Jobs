package com.gamingmesh.jobs.container;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.Nullable;

import com.gamingmesh.jobs.Jobs;

public class JobsPointsTop {

    private static final int CACHE_LIMIT = 150;
    private static final long CACHE_COOLDOWN_MS = 5000;

    private static JobsPointsTop globalTop = new JobsPointsTop();

    public static void updateGlobalTop(UUID uuid, PlayerPoints points) {
        // Total is read inside the lock so out of order async updates always end with the latest value
        CompletableFuture.runAsync(() -> globalTop.update(uuid, points));
    }

    public static void removeFromGlobalTop(UUID uuid) {
        globalTop.remove(uuid);
    }

    public static @Nullable UUID getGlobalTop(int index) {
        return globalTop.getByPosition(index);
    }

    public static List<UUID> getGlobalTopList(int limit) {
        return globalTop.getTop(limit);
    }

    public static @Nullable Double getGlobalPoints(UUID uuid) {
        return globalTop.getPoints(uuid);
    }

    private final NavigableMap<Double, Set<UUID>> rankingMap = new TreeMap<>(Comparator.reverseOrder());
    private final Map<UUID, Double> uuidToStats = new HashMap<>();
    private List<UUID> topCache = new ArrayList<>();

    private boolean cacheDirty = true;
    private long lastCacheUpdate = 0L;
    private volatile boolean cacheRebuilding = false;

    public synchronized void update(UUID uuid, PlayerPoints points) {
        double total = points.getTotalPoints();

        Double prev = uuidToStats.remove(uuid);
        if (prev != null)
            removeFromMap(uuid, prev);

        // Only add if player has earned any points to avoid empty entries
        if (total > 0) {
            rankingMap
                .computeIfAbsent(total, l -> new HashSet<>())
                .add(uuid);

            uuidToStats.put(uuid, total);
        }

        if (prev == null && total <= 0)
            return;

        cacheDirty = true;

        if (Jobs.fullyLoaded)
            rebuildCacheAsync();
    }

    public synchronized @Nullable Double getPoints(UUID uuid) {
        return uuidToStats.get(uuid);
    }

    public synchronized void remove(UUID uuid) {
        Double points = uuidToStats.remove(uuid);
        if (points != null) {
            removeFromMap(uuid, points);
            cacheDirty = true;

            rebuildCacheAsync();
        }
    }

    private void removeFromMap(UUID uuid, double points) {
        Set<UUID> uuids = rankingMap.get(points);
        if (uuids == null)
            return;

        uuids.remove(uuid);
        if (uuids.isEmpty())
            rankingMap.remove(points);
    }

    private void rebuildCacheAsync() {
        CompletableFuture.runAsync(this::rebuildCache);
    }

    private void rebuildCache() {
        long now = System.currentTimeMillis();
        if (!cacheDirty || now - lastCacheUpdate < CACHE_COOLDOWN_MS || cacheRebuilding)
            return;
        cacheRebuilding = true;
        synchronized (this) {
            cycle();
            lastCacheUpdate = now;
            cacheDirty = false;
            cacheRebuilding = false;
        }
    }

    private void cycle() {
        topCache = new ArrayList<>(CACHE_LIMIT);
        for (Entry<Double, Set<UUID>> pointsEntry : rankingMap.entrySet()) {
            for (UUID uuid : pointsEntry.getValue()) {
                topCache.add(uuid);
                if (topCache.size() >= CACHE_LIMIT)
                    return;
            }
        }
    }

    /**
     * Points change often, so reads rebuild a stale cache right away instead of returning the old order.
     * Rebuilding only walks the top CACHE_LIMIT entries, so this stays cheap.
     */
    private synchronized void refreshIfDirty() {
        if (!cacheDirty && !topCache.isEmpty())
            return;
        cycle();
        lastCacheUpdate = System.currentTimeMillis();
        cacheDirty = false;
    }

    public synchronized List<UUID> getTop(int limit) {
        refreshIfDirty();
        if (limit < 1)
            return new ArrayList<>(topCache);

        return new ArrayList<>(topCache.subList(0, Math.min(limit, topCache.size())));
    }

    public synchronized @Nullable UUID getByPosition(int index) {
        refreshIfDirty();
        return (index >= 0 && index < topCache.size()) ? topCache.get(index) : null;
    }
}
