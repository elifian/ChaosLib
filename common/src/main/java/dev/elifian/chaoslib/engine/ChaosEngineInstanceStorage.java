package dev.elifian.chaoslib.engine;

import dev.elifian.chaoslib.platform.ClientOnly;

/**
 * The part of a retained instance table that {@link ChaosEngineRetainedScene} needs regardless of what an
 * instance record actually contains.
 *
 * <p>Blocks ({@code ChaosEngineBlockTable}) and entities ({@code ChaosEngineEntityTable}) bake completely
 * different fields into their 64/112-byte records - a block has no previous tick, an entity carries
 * interpolated yaw and root pitch instead of yaw-step snapping - so record layout and the
 * {@code write}/{@code tick} methods that populate it stay on the concrete table. Everything the shared
 * scene machinery touches (buffer identity, scan bounds, slot lifecycle, upload) is identical either way
 * and lives here.
 */
@ClientOnly
public interface ChaosEngineInstanceStorage extends AutoCloseable {
    /** Returns the shader storage buffer holding the instance records. */
    int getBufferId();

    /** Returns the number of record slots the culling pass must scan. */
    int getScanCount();

    /** Reserves a stable slot. The record is inactive until the concrete table's {@code write} is called. */
    int allocate();

    /** Releases a slot, deactivating its record so the culling pass rejects it. */
    void free(int slot);

    /** Updates only the lightmap of a live record, used when the section/entity around it relights. */
    void writePackedLight(int slot, int packedLight);

    /** Uploads the coalesced dirty span. Returns {@code true} when an upload happened. */
    boolean flush();

    /** Drops every allocation without releasing GPU storage. */
    void clear();

    @Override
    void close();
}
