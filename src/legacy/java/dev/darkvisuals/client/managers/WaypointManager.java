package dev.darkvisuals.client.managers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.world.phys.Vec3;

public final class WaypointManager {

    public static final class Waypoint {
        public final String name;
        public final Vec3 pos;
        public Waypoint(String name, Vec3 pos) {
            this.name = name;
            this.pos = pos;
        }
    }

    private static final List<Waypoint> WAYPOINTS = new ArrayList<>();

    public static synchronized void add(String name, Vec3 pos) {
        WAYPOINTS.add(new Waypoint(name, pos));
    }

    public static synchronized boolean remove(String name) {
        return WAYPOINTS.removeIf(w -> w.name.equalsIgnoreCase(name));
    }

    public static synchronized void clear() {
        WAYPOINTS.clear();
    }

    public static synchronized List<Waypoint> list() {
        return Collections.unmodifiableList(new ArrayList<>(WAYPOINTS));
    }
}
