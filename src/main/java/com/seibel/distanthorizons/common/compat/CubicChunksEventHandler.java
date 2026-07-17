/*
 * This file is part of the Distant Horizons mod
 * licensed under the GNU LGPL v3 License.
 */
package com.seibel.distanthorizons.common.compat;

import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import com.cardinalstar.cubicchunks.api.event.CubeEvent;
import com.seibel.distanthorizons.common.util.ProxyUtil;
import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper;
import com.seibel.distanthorizons.core.api.internal.SharedApi;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;

public final class CubicChunksEventHandler {

    private static final int QUIET_TICKS_BEFORE_UPDATE = 2;
    private final Map<World, Long2IntOpenHashMap> pendingColumns = new IdentityHashMap<>();

    @SubscribeEvent
    public void onCubeLoad(CubeEvent.Load event) {
        synchronized (this.pendingColumns) {
            Long2IntOpenHashMap pending = this.pendingColumns
                .computeIfAbsent(event.world, ignored -> new Long2IntOpenHashMap());
            pending.put(ChunkCoordIntPair.chunkXZ2Int(event.pos.getX(), event.pos.getZ()), QUIET_TICKS_BEFORE_UPDATE);
        }
    }

    @SubscribeEvent
    public void onWorldUnload(net.minecraftforge.event.world.WorldEvent.Unload event) {
        synchronized (this.pendingColumns) {
            this.pendingColumns.remove(event.world);
        }
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Long2IntOpenHashMap pending;
        synchronized (this.pendingColumns) {
            pending = this.pendingColumns.get(event.world);
        }
        if (pending == null || pending.isEmpty()) {
            return;
        }

        for (Long2IntMap.Entry entry : pending.long2IntEntrySet()) {
            if (entry.getIntValue() > 0) {
                entry.setValue(entry.getIntValue() - 1);
                continue;
            }

            int chunkX = (int) entry.getLongKey();
            int chunkZ = (int) (entry.getLongKey() >>> 32);
            if (!event.world.getChunkProvider()
                .chunkExists(chunkX, chunkZ)) {
                entry.setValue(Integer.MIN_VALUE);
                continue;
            }
            Chunk chunk = event.world.getChunkFromChunkCoords(chunkX, chunkZ);
            if (!CubicChunksCompat.isGenerationColumnReady(chunk)) {
                entry.setValue(Integer.MIN_VALUE);
                continue;
            }
            ILevelWrapper level = ProxyUtil.getLevelWrapper(event.world);
            ChunkWrapper wrapper = new ChunkWrapper(chunk, level);
            if (wrapper.isChunkReady()
                && !SharedApi.isChunkAtBlockPosAlreadyUpdating(level, chunkX << 4, chunkZ << 4)) {
                SharedApi.INSTANCE.applyChunkUpdate(wrapper, level, true);
                entry.setValue(Integer.MIN_VALUE);
            } else {
                entry.setValue(1);
            }
        }
        pending.long2IntEntrySet()
            .removeIf(entry -> entry.getIntValue() == Integer.MIN_VALUE);
    }
}
