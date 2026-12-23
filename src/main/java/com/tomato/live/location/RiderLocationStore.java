package com.tomato.live.location;

import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * In-memory grid index. A ping never touches the database.
 * Cells are about 1.1 km, so a nearby search reads only the surrounding cells.
 */
@Component
public class RiderLocationStore {
    public static final Duration OFFLINE_AFTER = Duration.ofSeconds(60);
    private static final double CELL = 0.01;

    public record Position(Long riderId, double lat, double lng, Instant seenAt) {}
    public record Nearby(Long riderId, double distanceKm) {}
    private record CellKey(int x, int y) {}

    private final Map<Long, Position> positions = new ConcurrentHashMap<>();
    private final Map<CellKey, Set<Long>> cells = new ConcurrentHashMap<>();

    public void update(Long riderId, double lat, double lng, Instant now) {
        positions.compute(riderId, (id, old) -> {
            CellKey next = cell(lat, lng);
            if (old != null && !cell(old.lat(), old.lng()).equals(next)) removeFromCell(old);
            cells.compute(next, (k, set) -> {
                if (set == null) set = ConcurrentHashMap.newKeySet();
                set.add(id);
                return set;
            });
            return new Position(id, lat, lng, now);
        });
    }

    /** Empty if the rider never pinged or has been silent too long. */
    public Optional<Position> find(Long riderId, Instant now) {
        return Optional.ofNullable(positions.get(riderId)).filter(p -> online(p, now));
    }

    public List<Nearby> nearest(double lat, double lng, double radiusKm, Instant now) {
        CellKey centre = cell(lat, lng);
        int dy = (int) Math.ceil(radiusKm / 1.11);
        int dx = (int) Math.ceil(radiusKm / (1.11 * Math.max(0.1, Math.cos(Math.toRadians(lat)))));
        List<Nearby> found = new ArrayList<>();
        for (int x = centre.x() - dx; x <= centre.x() + dx; x++) {
            for (int y = centre.y() - dy; y <= centre.y() + dy; y++) {
                for (Long id : cells.getOrDefault(new CellKey(x, y), Set.of())) {
                    find(id, now).ifPresent(p -> {
                        double d = Geo.km(lat, lng, p.lat(), p.lng());
                        if (d <= radiusKm) found.add(new Nearby(id, d));
                    });
                }
            }
        }
        found.sort(Comparator.comparingDouble(Nearby::distanceKm));
        return found;
    }

    public void removeStale(Instant now) {
        for (Long id : positions.keySet()) {
            positions.computeIfPresent(id, (k, p) -> {
                if (online(p, now)) return p;
                removeFromCell(p);
                return null;
            });
        }
    }

    private boolean online(Position p, Instant now) {
        return Duration.between(p.seenAt(), now).compareTo(OFFLINE_AFTER) < 0;
    }

    private void removeFromCell(Position p) {
        cells.computeIfPresent(cell(p.lat(), p.lng()), (k, set) -> {
            set.remove(p.riderId());
            return set.isEmpty() ? null : set;
        });
    }

    private static CellKey cell(double lat, double lng) {
        return new CellKey((int) Math.floor(lng / CELL), (int) Math.floor(lat / CELL));
    }
}
