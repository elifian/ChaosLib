package dev.elifian.chaoslib.common.multipart.runtime;

import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

public final class GeoMultipartSpatialIndex {
    private final Level level;
    private final Long2ObjectOpenHashMap<ArrayList<GeoMultipartPartManager<?>>> sections = new Long2ObjectOpenHashMap<>();
    private final ArrayList<GeoMultipartPartManager<?>> managers = new ArrayList<>();
    private final ArrayList<GeoMultipartPartManager<?>> unknownReach = new ArrayList<>();
    private final ThreadLocal<NearbyLists> nearbyLists = ThreadLocal.withInitial(NearbyLists::new);
    private double maxReach;
    private List<GeoMultipartEntity> entities = List.of();
    private boolean entitiesDirty;

    GeoMultipartSpatialIndex(Level level) {
        this.level = level;
    }

    Level level() {
        return this.level;
    }

    synchronized boolean isEmpty() {
        return this.managers.isEmpty();
    }

    synchronized void add(GeoMultipartPartManager<?> manager) {
        Entity owner = manager.getOwner();
        long section = sectionOf(owner.getX(), owner.getY(), owner.getZ());
        manager.attachSpatialIndex(this, section);
        this.managers.add(manager);
        this.sections.computeIfAbsent(section, ignored -> new ArrayList<>()).add(manager);
        double reach = manager.broadPhaseReachBound();
        if (reach < 0.0d) this.unknownReach.add(manager);
        else this.maxReach = Math.max(this.maxReach, reach);
        this.entitiesDirty = true;
    }

    synchronized void remove(GeoMultipartPartManager<?> manager) {
        this.managers.remove(manager);
        this.unknownReach.remove(manager);
        removeFromSection(manager, manager.spatialSection());
        manager.detachSpatialIndex();
        if (this.managers.isEmpty()) this.maxReach = 0.0d;
        this.entitiesDirty = true;
    }

    synchronized void move(GeoMultipartPartManager<?> manager, double x, double y, double z) {
        long section = sectionOf(x, y, z);
        long previous = manager.spatialSection();
        if (section == previous) return;
        removeFromSection(manager, previous);
        this.sections.computeIfAbsent(section, ignored -> new ArrayList<>()).add(manager);
        manager.attachSpatialIndex(this, section);
    }

    synchronized void reachChanged(GeoMultipartPartManager<?> manager, double reach) {
        if (reach < 0.0d) return;
        if (!this.unknownReach.isEmpty()) this.unknownReach.remove(manager);
        this.maxReach = Math.max(this.maxReach, reach);
    }

    public synchronized List<GeoMultipartEntity> entities() {
        if (this.entitiesDirty) {
            ArrayList<GeoMultipartEntity> owners = new ArrayList<>(this.managers.size());
            for (GeoMultipartPartManager<?> manager : this.managers) owners.add(manager.getOwner());
            this.entities = List.copyOf(owners);
            this.entitiesDirty = false;
        }
        return this.entities;
    }

    public ArrayList<GeoMultipartEntity> acquireNearby(AABB searchBox) {
        NearbyLists lists = this.nearbyLists.get();
        if (lists.depth == lists.lists.size()) lists.lists.add(new ArrayList<>());
        ArrayList<GeoMultipartEntity> nearby = lists.lists.get(lists.depth++);
        nearby.clear();
        this.collectNearby(searchBox, nearby);
        return nearby;
    }

    private synchronized void collectNearby(AABB searchBox, ArrayList<GeoMultipartEntity> nearby) {
        for (GeoMultipartPartManager<?> manager : this.unknownReach) nearby.add(manager.getOwner());

        double reach = this.maxReach;
        int minX = SectionPos.blockToSectionCoord(Mth.floor(searchBox.minX - reach));
        int minY = SectionPos.blockToSectionCoord(Mth.floor(searchBox.minY - reach));
        int minZ = SectionPos.blockToSectionCoord(Mth.floor(searchBox.minZ - reach));
        int maxX = SectionPos.blockToSectionCoord(Mth.floor(searchBox.maxX + reach));
        int maxY = SectionPos.blockToSectionCoord(Mth.floor(searchBox.maxY + reach));
        int maxZ = SectionPos.blockToSectionCoord(Mth.floor(searchBox.maxZ + reach));
        long cellCount = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (cellCount > this.sections.size()) {
            for (Long2ObjectMap.Entry<ArrayList<GeoMultipartPartManager<?>>> entry : Long2ObjectMaps.fastIterable(this.sections)) {
                long section = entry.getLongKey();
                int x = SectionPos.x(section);
                int y = SectionPos.y(section);
                int z = SectionPos.z(section);
                if (x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ) {
                    addKnownReach(entry.getValue(), nearby);
                }
            }
            return;
        }

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    ArrayList<GeoMultipartPartManager<?>> cell = this.sections.get(SectionPos.asLong(x, y, z));
                    if (cell != null) addKnownReach(cell, nearby);
                }
            }
        }
    }

    public void releaseNearby() {
        this.nearbyLists.get().depth--;
    }

    private static void addKnownReach(ArrayList<GeoMultipartPartManager<?>> cell, ArrayList<GeoMultipartEntity> nearby) {
        for (int i = 0; i < cell.size(); i++) {
            GeoMultipartPartManager<?> manager = cell.get(i);
            if (manager.broadPhaseReachBound() >= 0.0d) nearby.add(manager.getOwner());
        }
    }

    private void removeFromSection(GeoMultipartPartManager<?> manager, long section) {
        ArrayList<GeoMultipartPartManager<?>> cell = this.sections.get(section);
        if (cell != null && cell.remove(manager) && cell.isEmpty()) this.sections.remove(section);
    }

    static long sectionOf(double x, double y, double z) {
        return SectionPos.asLong(SectionPos.blockToSectionCoord(Mth.floor(x)), SectionPos.blockToSectionCoord(Mth.floor(y)), SectionPos.blockToSectionCoord(Mth.floor(z)));
    }

    private static final class NearbyLists {
        private final ArrayList<ArrayList<GeoMultipartEntity>> lists = new ArrayList<>();
        private int depth;
    }
}
