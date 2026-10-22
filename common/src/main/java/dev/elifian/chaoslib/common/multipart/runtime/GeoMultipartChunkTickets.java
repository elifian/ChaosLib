package dev.elifian.chaoslib.common.multipart.runtime;

//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.ChaosLib;
//#endif
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.platform.Services;
//#endif
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
//#if MC < 26.3
import java.util.UUID;
//#endif
import java.util.WeakHashMap;
//#if MC >= 26.3
//$$ import java.util.function.Supplier;
//#endif

public final class GeoMultipartChunkTickets {
    private static final int LIFESPAN_TICKS = 60;
    private static final int REFRESH_TICKS = 20;
    private static final double LOOKAHEAD_TICKS = 20.0d;
    private static final double MAX_LOOKAHEAD_BLOCKS = 20.0d;
    private static final double MARGIN_BLOCKS = 1.0d;
    private static final int MAX_CHUNK_SPAN = 4;
//#if MC >= 26.3
    //$$ private static Supplier<TicketType> ticket;
//#else
    private static final TicketType<UUID> TICKET = TicketType.create("chaoslib_multipart", UUID::compareTo, LIFESPAN_TICKS);
//#endif
    private static final Map<Entity, State> STATES = new WeakHashMap<>();

    private GeoMultipartChunkTickets() {
    }
//#if MC >= 26.3
//$$
    //$$ public static void bootstrap() {
        //$$ ticket = Services.REGISTRATION.registerTicketType(ChaosLib.id("multipart"), new TicketType(LIFESPAN_TICKS, TicketType.FLAG_LOADING));
    //$$ }
//#endif

    public static void tick(Entity entity, GeoMultipartEntity multipart) {
        if (!(entity.level() instanceof ServerLevel level) || entity.isRemoved() || !multipart.keepsMultipartChunksLoaded()) {
            STATES.remove(entity);
            return;
        }
        AABB bounds = entity.getBoundingBox().minmax(multipart.getMultipartBroadPhaseBoundingBox());
        Vec3 velocity = entity.getDeltaMovement().scale(LOOKAHEAD_TICKS);
        bounds = bounds.expandTowards(Mth.clamp(velocity.x, -MAX_LOOKAHEAD_BLOCKS, MAX_LOOKAHEAD_BLOCKS), Mth.clamp(velocity.y, -MAX_LOOKAHEAD_BLOCKS, MAX_LOOKAHEAD_BLOCKS), Mth.clamp(velocity.z, -MAX_LOOKAHEAD_BLOCKS, MAX_LOOKAHEAD_BLOCKS)).inflate(MARGIN_BLOCKS);
        int centreX = SectionPos.posToSectionCoord(entity.getX());
        int centreZ = SectionPos.posToSectionCoord(entity.getZ());
        int minX = Math.max(SectionPos.posToSectionCoord(bounds.minX), centreX - MAX_CHUNK_SPAN);
        int maxX = Math.min(SectionPos.posToSectionCoord(bounds.maxX), centreX + MAX_CHUNK_SPAN);
        int minZ = Math.max(SectionPos.posToSectionCoord(bounds.minZ), centreZ - MAX_CHUNK_SPAN);
        int maxZ = Math.min(SectionPos.posToSectionCoord(bounds.maxZ), centreZ + MAX_CHUNK_SPAN);

        State state = STATES.computeIfAbsent(entity, ignored -> new State());
        long now = ChaosTicks.server();
        boolean refresh = now - state.refreshedTick >= REFRESH_TICKS;
        if (refresh) {
            state.refreshedTick = now;
            state.chunks.clear();
        }
        ServerChunkCache chunks = level.getChunkSource();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) requestTicket(entity, chunks, state, x, z);
        }
    }

    private static void requestTicket(Entity entity, ServerChunkCache chunks, State state, int x, int z) {
        if (!state.chunks.add(ChunkPos.asLong(x, z))) return;
//#if MC >= 26.3
        //$$ chunks.addTicketWithRadius(ticket.get(), new ChunkPos(x, z), 0);
//#else
        chunks.addRegionTicket(TICKET, new ChunkPos(x, z), 0, entity.getUUID());
//#endif
    }

    private static final class State {
        private final LongOpenHashSet chunks = new LongOpenHashSet();
        private long refreshedTick = Long.MIN_VALUE / 2;
    }
}
