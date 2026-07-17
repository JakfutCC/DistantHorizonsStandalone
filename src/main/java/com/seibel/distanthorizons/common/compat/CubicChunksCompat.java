/*
 * This file is part of the Distant Horizons mod
 * licensed under the GNU LGPL v3 License.
 */
package com.seibel.distanthorizons.common.compat;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.MinecraftForge;

import com.cardinalstar.cubicchunks.api.IColumn;
import com.cardinalstar.cubicchunks.api.ICubicWorldServer;
import com.cardinalstar.cubicchunks.util.CubePos;
import com.cardinalstar.cubicchunks.world.ICubicWorld;
import com.cardinalstar.cubicchunks.world.api.ICubeProviderServer;
import com.cardinalstar.cubicchunks.world.cube.Cube;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;

public final class CubicChunksCompat {

    private static final int MAX_DH_HEIGHT = 4096;

    private CubicChunksCompat() {}

    public static boolean isLoaded() {
        return Loader.isModLoaded("cubicchunks");
    }

    public static void registerEvents() {
        if (isLoaded()) {
            CubicChunksEventHandler handler = new CubicChunksEventHandler();
            MinecraftForge.EVENT_BUS.register(handler);
            FMLCommonHandler.instance()
                .bus()
                .register(handler);
        }
    }

    public static boolean isCubicChunk(Chunk chunk) {
        return isLoaded() && chunk instanceof IColumn;
    }

    public static int getMinHeight(World world) {
        if (!isLoaded() || !(world instanceof ICubicWorld)) {
            return 0;
        }
        return ((ICubicWorld) world).getMinGenerationHeight();
    }

    public static int getMaxHeight(World world) {
        if (!isLoaded() || !(world instanceof ICubicWorld)) {
            return world.getHeight();
        }

        ICubicWorld cubicWorld = (ICubicWorld) world;
        int minHeight = cubicWorld.getMinGenerationHeight();
        int maxHeight = cubicWorld.getMaxGenerationHeight();
        return Math.min(maxHeight, minHeight + MAX_DH_HEIGHT);
    }

    public static int[] getNonEmptyHeightRange(Chunk chunk, int minHeight, int maxHeight) {
        int minCubeY = Integer.MAX_VALUE;
        int maxCubeY = Integer.MIN_VALUE;

        for (Cube cube : ((IColumn) chunk).getLoadedCubes()) {
            int cubeMinY = cube.getY() << 4;
            if (!cube.isEmpty() && cubeMinY + 15 >= minHeight && cubeMinY < maxHeight) {
                minCubeY = Math.min(minCubeY, cube.getY());
                maxCubeY = Math.max(maxCubeY, cube.getY());
            }
        }

        if (minCubeY == Integer.MAX_VALUE) {
            return new int[] { minHeight, minHeight };
        }

        return new int[] { Math.max(minHeight, minCubeY << 4), Math.min(maxHeight - 1, (maxCubeY << 4) + 15) };
    }

    public static boolean isGenerationColumnReady(Chunk chunk) {
        if (!isCubicChunk(chunk)) {
            return chunk.isTerrainPopulated && chunk.isLightPopulated;
        }

        IColumn column = (IColumn) chunk;
        int minCubeY = getMinHeight(chunk.worldObj) >> 4;
        int maxCubeY = (getMaxHeight(chunk.worldObj) - 1) >> 4;
        for (int cubeY = minCubeY; cubeY <= maxCubeY; cubeY++) {
            Cube cube = column.getLoadedCube(cubeY);
            if (cube == null || !cube.isFullyPopulated() || !cube.isInitialLightingDone()) {
                return false;
            }
        }
        return true;
    }

    public static boolean forceGenerationColumn(WorldServer world, ForgeChunkManager.Ticket ticket, int chunkX,
        int chunkZ) {
        if (!(world instanceof ICubicWorldServer)) {
            return false;
        }

        ICubicWorldServer cubicWorld = (ICubicWorldServer) world;
        int minCubeY = getMinHeight(world) >> 4;
        int maxCubeY = (getMaxHeight(world) - 1) >> 4;
        for (int cubeY = minCubeY; cubeY <= maxCubeY; cubeY++) {
            CubePos pos = new CubePos(chunkX, cubeY, chunkZ);
            cubicWorld.forceChunk(ticket, pos);
            cubicWorld.getCubeCache()
                .getCube(chunkX, cubeY, chunkZ, ICubeProviderServer.Requirement.LIGHT);
        }
        return true;
    }

    public static boolean unforceGenerationColumn(WorldServer world, ForgeChunkManager.Ticket ticket, int chunkX,
        int chunkZ) {
        if (!(world instanceof ICubicWorldServer)) {
            return false;
        }

        ICubicWorldServer cubicWorld = (ICubicWorldServer) world;
        int minCubeY = getMinHeight(world) >> 4;
        int maxCubeY = (getMaxHeight(world) - 1) >> 4;
        for (int cubeY = minCubeY; cubeY <= maxCubeY; cubeY++) {
            cubicWorld.unforceChunk(ticket, new CubePos(chunkX, cubeY, chunkZ));
        }
        return true;
    }
}
