package com.bgsoftware.wildstacker.nms.v1_7_R4;

import com.bgsoftware.wildstacker.WildStackerPlugin;
import com.bgsoftware.wildstacker.api.objects.StackedSpawner;
import com.bgsoftware.wildstacker.api.spawning.SpawnCondition;
import com.bgsoftware.wildstacker.api.upgrades.SpawnerUpgrade;
import com.bgsoftware.wildstacker.nms.NMSSpawners;
import com.bgsoftware.wildstacker.nms.v1_7_R4.spawner.StackedMobSpawner;
import com.bgsoftware.wildstacker.nms.v1_7_R4.spawner.SyncedCreatureSpawnerImpl;
import com.bgsoftware.wildstacker.nms.v1_7_R4.spawner.TileEntityMobSpawnerWatcher;
import com.bgsoftware.wildstacker.nms.v1_7_R4.world.BlockPosition;
import com.bgsoftware.wildstacker.objects.WStackedSpawner;
import com.bgsoftware.wildstacker.utils.entity.EntityUtils;
import com.bgsoftware.wildstacker.utils.spawners.SpawnerCachedData;
import com.bgsoftware.wildstacker.utils.spawners.SyncedCreatureSpawner;
import net.minecraft.server.v1_7_R4.BiomeBase;
import net.minecraft.server.v1_7_R4.Block;
import net.minecraft.server.v1_7_R4.Blocks;
import net.minecraft.server.v1_7_R4.Chunk;
import net.minecraft.server.v1_7_R4.EnumDifficulty;
import net.minecraft.server.v1_7_R4.EnumSkyBlock;
import net.minecraft.server.v1_7_R4.Material;
import net.minecraft.server.v1_7_R4.MobSpawnerAbstract;
import net.minecraft.server.v1_7_R4.NBTTagCompound;
import net.minecraft.server.v1_7_R4.TileEntity;
import net.minecraft.server.v1_7_R4.TileEntityMobSpawner;
import net.minecraft.server.v1_7_R4.World;
import net.minecraft.server.v1_7_R4.WorldServer;
import org.bukkit.Location;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.craftbukkit.v1_7_R4.CraftChunk;
import org.bukkit.craftbukkit.v1_7_R4.CraftWorld;
import org.bukkit.entity.EntityType;

import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;
import java.util.function.BiPredicate;

@SuppressWarnings("unused")
public final class NMSSpawnersImpl implements NMSSpawners {

    private static final WildStackerPlugin plugin = WildStackerPlugin.getPlugin();

    private static void createCondition(String id, BiPredicate<World, BlockPosition> predicate, EntityType... entityTypes) {
        SpawnCondition spawnCondition = SpawnCondition.register(new SpawnCondition(id, EntityUtils.format(id)) {
            @Override
            public boolean test(Location location) {
                return predicate.test(((CraftWorld) location.getWorld()).getHandle(),
                        new BlockPosition(location.getX(), location.getY(), location.getZ()));
            }
        });
        plugin.getSystemManager().addSpawnCondition(spawnCondition, entityTypes);
    }

    private static boolean isChunkContainsSpawners(Chunk chunk) {
        for (TileEntity tileEntity : (Collection<TileEntity>) chunk.tileEntities.values()) {
            if (tileEntity instanceof TileEntityMobSpawner)
                return true;
        }

        return false;
    }

    @Override
    public void updateStackedSpawners(org.bukkit.Chunk bukkitChunk) {
        org.bukkit.World bukkitWorld = bukkitChunk.getWorld();
        Chunk chunk = ((CraftChunk) bukkitChunk).getHandle();

        if (!isChunkContainsSpawners(chunk))
            return;

        WorldServer worldServer = (WorldServer) chunk.world;

        List<TileEntity> watchersToAdd = new LinkedList<>();

        for (TileEntity tileEntity : (Collection<TileEntity>) chunk.tileEntities.values()) {
            if (tileEntity instanceof TileEntityMobSpawner && !(tileEntity instanceof TileEntityMobSpawnerWatcher)) {
                StackedSpawner stackedSpawner = WStackedSpawner.of(bukkitWorld.getBlockAt(
                        tileEntity.x, tileEntity.y, tileEntity.z));

                TileEntityMobSpawnerWatcher tileEntityMobSpawnerWatcher = new TileEntityMobSpawnerWatcher(
                        stackedSpawner, (TileEntityMobSpawner) tileEntity);

                watchersToAdd.add(tileEntityMobSpawnerWatcher);
            }
        }

        for (TileEntity tileEntity : watchersToAdd) {
            worldServer.p(tileEntity.x, tileEntity.y, tileEntity.z);
            worldServer.setTileEntity(tileEntity.x, tileEntity.y, tileEntity.z, tileEntity);
        }
    }

    @Override
    public void updateStackedSpawner(StackedSpawner stackedSpawner) {
        Location location = stackedSpawner.getLocation();

        WorldServer worldServer = ((CraftWorld) location.getWorld()).getHandle();

        int blockX = location.getBlockX();
        int blockY = location.getBlockY();
        int blockZ = location.getBlockZ();

        Chunk chunk = worldServer.getChunkAt(blockX >> 4, blockZ >> 4);

        TileEntity watcherToAdd = null;

        for (TileEntity tileEntity : (Collection<TileEntity>) chunk.tileEntities.values()) {
            if (tileEntity instanceof TileEntityMobSpawner && !(tileEntity instanceof TileEntityMobSpawnerWatcher)) {
                if (tileEntity.x == blockX && tileEntity.y == blockY && tileEntity.z == blockZ) {
                    watcherToAdd = new TileEntityMobSpawnerWatcher(
                            stackedSpawner, (TileEntityMobSpawner) tileEntity);
                    break;
                }
            }
        }

        if (watcherToAdd != null) {
            worldServer.p(watcherToAdd.x, watcherToAdd.y, watcherToAdd.z);
            worldServer.setTileEntity(watcherToAdd.x, watcherToAdd.y, watcherToAdd.z, watcherToAdd);
        }
    }

    @Override
    public void registerSpawnConditions() {
        createCondition("ABOVE_SEA_LEVEL",
                (world, position) -> position.y >= 63,
                EntityType.OCELOT
        );

        createCondition("ANIMAL_LIGHT",
                (world, position) -> world.j(position.x, position.y, position.z) > 8,
                EntityType.CHICKEN, EntityType.COW, EntityType.HORSE, EntityType.MUSHROOM_COW, EntityType.PIG,
                EntityType.SHEEP, EntityType.WOLF
        );

        createCondition("IN_SLIME_CHUNK_OR_SWAMP", (world, position) -> {
            if (world.getBiome(position.x, position.z) == BiomeBase.SWAMPLAND)
                return true;

            return position.y < 40 && isSlimeChunk(world, position.x >> 4, position.z >> 4);
        }, EntityType.SLIME);

        createCondition("MONSTER_LIGHT", (world, position) -> {
                    if (world.b(EnumSkyBlock.SKY, position.x, position.y, position.z) > world.random.nextInt(32)) {
                        return false;
                    } else {
                        int lightLevel = world.getLightLevel(position.x, position.y, position.z);

                        if (world.P()) {
                            int j = world.j;
                            world.c(10);
                            lightLevel = world.getLightLevel(position.x, position.y, position.z);
                            world.c(j);
                        }

                        return lightLevel <= world.random.nextInt(8);
                    }
                }, EntityType.CAVE_SPIDER, EntityType.CREEPER, EntityType.ENDERMAN, EntityType.GIANT, EntityType.SKELETON,
                EntityType.SPIDER, EntityType.WITCH, EntityType.WITHER, EntityType.ZOMBIE
        );

        createCondition("NOT_PEACEFUL",
                (world, position) -> world.difficulty != EnumDifficulty.PEACEFUL,
                EntityType.BLAZE, EntityType.CAVE_SPIDER, EntityType.CREEPER, EntityType.ENDERMAN, EntityType.GHAST,
                EntityType.GIANT, EntityType.MAGMA_CUBE, EntityType.SILVERFISH, EntityType.SKELETON, EntityType.SLIME,
                EntityType.SPIDER, EntityType.WITCH, EntityType.WITHER, EntityType.ZOMBIE, EntityType.PIG_ZOMBIE
        );

        createCondition("ON_GRASS",
                (world, position) -> world.getType(position.x, position.y - 1, position.z) == Blocks.GRASS,
                EntityType.CHICKEN, EntityType.COW, EntityType.HORSE, EntityType.PIG, EntityType.SHEEP, EntityType.WOLF
        );

        createCondition("ON_GRASS_OR_LEAVES", (world, position) -> {
            Block block = world.getType(position.x, position.y - 1, position.z);
            return block == Blocks.GRASS || block.getMaterial() == Material.LEAVES;
        }, EntityType.OCELOT);

        createCondition("ON_MYCELIUM",
                (world, position) -> world.getType(position.x, position.y - 1, position.z) == Blocks.MYCEL,
                EntityType.MUSHROOM_COW
        );
    }

    @Override
    public SyncedCreatureSpawner createSyncedSpawner(CreatureSpawner creatureSpawner) {
        return new SyncedCreatureSpawnerImpl(creatureSpawner.getBlock());
    }

    @Override
    public void updateSpawner(CreatureSpawner creatureSpawner, SpawnerUpgrade spawnerUpgrade) {
        TileEntityMobSpawner tileEntityMobSpawner = (TileEntityMobSpawner) ((CraftWorld) creatureSpawner.getWorld())
                .getTileEntityAt(creatureSpawner.getX(), creatureSpawner.getY(), creatureSpawner.getZ());
        MobSpawnerAbstract mobSpawnerAbstract = tileEntityMobSpawner.getSpawner();
        if (mobSpawnerAbstract instanceof StackedMobSpawner) {
            ((StackedMobSpawner) mobSpawnerAbstract).minSpawnDelay = spawnerUpgrade.getMinSpawnDelay();
            ((StackedMobSpawner) mobSpawnerAbstract).maxSpawnDelay = spawnerUpgrade.getMaxSpawnDelay();
            ((StackedMobSpawner) mobSpawnerAbstract).spawnCount = spawnerUpgrade.getSpawnCount();
            ((StackedMobSpawner) mobSpawnerAbstract).maxNearbyEntities = spawnerUpgrade.getMaxNearbyEntities();
            ((StackedMobSpawner) mobSpawnerAbstract).requiredPlayerRange = spawnerUpgrade.getRequiredPlayerRange();
            ((StackedMobSpawner) mobSpawnerAbstract).spawnRange = spawnerUpgrade.getSpawnRange();
            ((StackedMobSpawner) mobSpawnerAbstract).updateUpgrade(spawnerUpgrade.getId());
        } else {
            NBTTagCompound nbtTagCompound = new NBTTagCompound();
            mobSpawnerAbstract.b(nbtTagCompound);

            nbtTagCompound.setShort("MinSpawnDelay", (short) spawnerUpgrade.getMinSpawnDelay());
            nbtTagCompound.setShort("MaxSpawnDelay", (short) spawnerUpgrade.getMaxSpawnDelay());
            nbtTagCompound.setShort("SpawnCount", (short) spawnerUpgrade.getSpawnCount());
            nbtTagCompound.setShort("MaxNearbyEntities", (short) spawnerUpgrade.getMaxNearbyEntities());
            nbtTagCompound.setShort("RequiredPlayerRange", (short) spawnerUpgrade.getRequiredPlayerRange());
            nbtTagCompound.setShort("SpawnRange", (short) spawnerUpgrade.getSpawnRange());

            mobSpawnerAbstract.a(nbtTagCompound);
        }
    }

    @Override
    public SpawnerCachedData readData(CreatureSpawner creatureSpawner) {
        TileEntityMobSpawner tileEntityMobSpawner = (TileEntityMobSpawner) ((CraftWorld) creatureSpawner.getWorld())
                .getTileEntityAt(creatureSpawner.getX(), creatureSpawner.getY(), creatureSpawner.getZ());
        MobSpawnerAbstract mobSpawnerAbstract = tileEntityMobSpawner.getSpawner();
        if (mobSpawnerAbstract instanceof StackedMobSpawner) {
            StackedMobSpawner stackedMobSpawner = (StackedMobSpawner) mobSpawnerAbstract;
            return new SpawnerCachedData(
                    stackedMobSpawner.minSpawnDelay,
                    stackedMobSpawner.maxSpawnDelay,
                    stackedMobSpawner.spawnCount,
                    stackedMobSpawner.maxNearbyEntities,
                    stackedMobSpawner.requiredPlayerRange,
                    stackedMobSpawner.spawnRange,
                    stackedMobSpawner.spawnDelay / 20,
                    stackedMobSpawner.failureReason
            );
        } else {
            NBTTagCompound nbtTagCompound = new NBTTagCompound();
            mobSpawnerAbstract.b(nbtTagCompound);
            return new SpawnerCachedData(
                    nbtTagCompound.getShort("MinSpawnDelay"),
                    nbtTagCompound.getShort("MaxSpawnDelay"),
                    nbtTagCompound.getShort("SpawnCount"),
                    nbtTagCompound.getShort("MaxNearbyEntities"),
                    nbtTagCompound.getShort("RequiredPlayerRange"),
                    nbtTagCompound.getShort("SpawnRange"),
                    nbtTagCompound.getShort("Delay") / 20
            );
        }
    }

    private static boolean isSlimeChunk(World world, int chunkX, int chunkZ) {
        // Copied from Chunk#a(long) with the seed used by EntitySlime#canSpawn.
        // The int multiplications overflow before widening, as in vanilla.
        long chunkSeed = world.getSeed() +
                (long) (chunkX * chunkX * 4987142) +
                (long) (chunkX * 5947611) +
                (long) (chunkZ * chunkZ) * 4392871L +
                (long) (chunkZ * 389711);
        Random seedRandom = new Random(chunkSeed ^ 987234911L);
        return seedRandom.nextInt(10) == 0;
    }

}
