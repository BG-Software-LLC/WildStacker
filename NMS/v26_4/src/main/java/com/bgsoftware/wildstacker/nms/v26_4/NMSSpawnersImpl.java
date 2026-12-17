package com.bgsoftware.wildstacker.nms.v26_4;

import com.bgsoftware.common.reflection.ClassInfo;
import com.bgsoftware.common.reflection.ReflectField;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import org.bukkit.entity.EntityType;

public class NMSSpawnersImpl extends com.bgsoftware.wildstacker.nms.v26_4.AbstractNMSSpawners {

    private static final boolean HAS_PAPER_CONFIG = new ReflectField<>(Level.class, Object.class, "paperConfig").isValid();
    private static final ClassInfo SPIGOT_WORLD_CONFIG_CLASS = new ClassInfo(
            "org.spigotmc.SpigotWorldConfig", ClassInfo.PackageType.UNKNOWN);
    private static final ReflectField<Object> SPIGOT_CONFIG = new ReflectField<>(
            Level.class, SPIGOT_WORLD_CONFIG_CLASS.findClass(), "spigotConfig");
    private static final ReflectField<Integer> SPIGOT_SLIME_SEED = new ReflectField<>(
            SPIGOT_WORLD_CONFIG_CLASS, int.class, "slimeSeed");

    @Override
    public void registerSpawnConditions() {
        createCondition("ANIMAL_LIGHT",
                (world, position) -> world.getRawBrightness(position, 0) > 8,
                EntityType.CHICKEN, EntityType.COW, EntityType.DONKEY, EntityType.GOAT, EntityType.HORSE,
                EntityType.LLAMA, EntityType.MOOSHROOM, EntityType.MULE, EntityType.PARROT, EntityType.PIG,
                EntityType.RABBIT, EntityType.SHEEP, EntityType.SKELETON_HORSE, EntityType.TURTLE, EntityType.WOLF,
                EntityType.ZOMBIE_HORSE, EntityType.CAT, EntityType.FOX, EntityType.PANDA, EntityType.TRADER_LLAMA
        );

        createCondition("ANIMAL_LIGHT_AND_COLD", (world, position) -> {
            Holder<Biome> biome = world.getBiome(position);
            boolean coldBiome = biome.is(Biomes.FROZEN_OCEAN) || biome.is(Biomes.DEEP_FROZEN_OCEAN);
            BlockState blockState = getBlockBelow(world, position);
            return world.getRawBrightness(position, 0) > 8 &&
                    (coldBiome ? blockState.getBlock() == Blocks.GRASS_BLOCK : blockState.getBlock() == Blocks.ICE);
        }, EntityType.POLAR_BEAR);

        createCondition("ON_AXOLOTL_SPAWNABLE",
                (world, position) -> getBlockBelow(world, position).is(BlockTags.AXOLOTLS_SPAWNABLE_ON),
                EntityType.AXOLOTL
        );

        createCondition("ON_FOX_SPAWNABLE",
                (world, position) -> getBlockBelow(world, position).is(BlockTags.FOXES_SPAWNABLE_ON),
                EntityType.FOX
        );

        createCondition("ON_GOAT_SPAWNABLE",
                (world, position) -> getBlockBelow(world, position).is(BlockTags.GOATS_SPAWNABLE_ON),
                EntityType.GOAT
        );

        createCondition("ON_RABBITS_SPAWNABLE",
                (world, position) -> getBlockBelow(world, position).is(BlockTags.RABBITS_SPAWNABLE_ON),
                EntityType.RABBIT
        );

        createCondition("BELOW_SEA_LEVEL",
                (world, position) -> position.getY() < world.getSeaLevel(),
                EntityType.DOLPHIN
        );

        createCondition("DARK_BLOCK_LIGHT",
                (world, position) -> world.getBrightness(LightLayer.SKY, position) <= 8,
                EntityType.PILLAGER
        );

        createCondition("IN_LAVA_AND_AIR_ABOVE", (world, position) -> {
            BlockPos.MutableBlockPos mutableBlockPos = position.mutable();

            do {
                mutableBlockPos.move(Direction.UP);
            } while (world.getFluidState(mutableBlockPos).is(FluidTags.LAVA));

            return world.getBlockState(mutableBlockPos).isAir();
        }, EntityType.STRIDER);

        createCondition("IN_SEA_SURFACE",
                (world, position) -> position.getY() < world.getSeaLevel() + 4,
                EntityType.TURTLE
        );

        createCondition("IN_SLIME_CHUNK_OR_SWAMP", (world, position) -> {
            Holder<Biome> biome = world.getBiome(position);

            if (biome.is(Biomes.SWAMP))
                return true;

            return position.getY() < 40 && isSlimeChunk(world,
                    SectionPos.blockToSectionCoord(position.getX()),
                    SectionPos.blockToSectionCoord(position.getZ()));
        }, EntityType.SLIME);

        createCondition("IN_FISH_WATER",
                (world, position) -> world.getFluidState(position.below()).is(FluidTags.WATER) &&
                        world.getBlockState(position.above()).getBlock() == Blocks.WATER &&
                        position.getY() >= world.getSeaLevel() - 13 && position.getY() <= world.getSeaLevel(),
                EntityType.COD, EntityType.PUFFERFISH, EntityType.SALMON, EntityType.DOLPHIN
        );

        createCondition("IN_FISH_WATER_OR_LUSH_CAVES",
                (world, position) -> world.getFluidState(position.below()).is(FluidTags.WATER) &&
                        (world.getBiome(position).is(Biomes.LUSH_CAVES) ||
                                (world.getBlockState(position.above()).getBlock() == Blocks.WATER &&
                                        position.getY() >= world.getSeaLevel() - 13 && position.getY() <= world.getSeaLevel())),
                EntityType.TROPICAL_FISH
        );

        createCondition("COMPLETE_DARKNESS",
                (world, position) -> (world.isRaining() ? world.getMaxLocalRawBrightness(position, 10) :
                        world.getMaxLocalRawBrightness(position)) == 0,
                EntityType.AXOLOTL, EntityType.DROWNED, EntityType.CAVE_SPIDER, EntityType.CREEPER,
                EntityType.ENDERMAN, EntityType.GIANT, EntityType.HUSK, EntityType.SKELETON, EntityType.SPIDER,
                EntityType.STRAY, EntityType.WITCH, EntityType.WITHER, EntityType.WITHER_SKELETON, EntityType.ZOMBIE,
                EntityType.ZOMBIE_VILLAGER, EntityType.EVOKER, EntityType.ILLUSIONER, EntityType.RAVAGER, EntityType.VEX,
                EntityType.VINDICATOR, EntityType.FROSTBITE
        );

        createCondition("NOT_IN_OCEAN", (world, position) -> {
            Holder<Biome> biome = world.getBiome(position);
            return !biome.is(Biomes.OCEAN) && !biome.is(Biomes.DEEP_OCEAN);
        }, EntityType.DOLPHIN);

        createCondition("IN_RIVER", (world, position) -> {
            Holder<Biome> biome = world.getBiome(position);
            return !biome.is(Biomes.RIVER) && !biome.is(Biomes.FROZEN_RIVER);
        }, EntityType.DOLPHIN);

        createCondition("NOT_IN_OCEAN_DEEP",
                (world, position) -> position.getY() > 45,
                EntityType.DOLPHIN
        );

        createCondition("IN_OCEAN_DEEP",
                (world, position) -> world.getBlockState(position).getBlock() == Blocks.WATER && position.getY() <= 30,
                EntityType.GLOW_SQUID
        );

        createCondition("NOT_ON_NETHER_WART_BLOCK",
                (world, position) -> getBlockBelow(world, position).getBlock() != Blocks.NETHER_WART_BLOCK,
                EntityType.ZOMBIFIED_PIGLIN
        );

        createCondition("NOT_PEACEFUL",
                (world, position) -> world.getDifficulty() != Difficulty.PEACEFUL,
                EntityType.DROWNED, EntityType.GUARDIAN, EntityType.BLAZE, EntityType.CAVE_SPIDER, EntityType.CREEPER,
                EntityType.ENDERMAN, EntityType.ENDERMITE, EntityType.GHAST, EntityType.GIANT, EntityType.HUSK,
                EntityType.MAGMA_CUBE, EntityType.PILLAGER, EntityType.SILVERFISH, EntityType.SKELETON, EntityType.SLIME,
                EntityType.SPIDER, EntityType.STRAY, EntityType.WITCH, EntityType.WITHER, EntityType.WITHER_SKELETON,
                EntityType.ZOMBIE, EntityType.ZOMBIFIED_PIGLIN, EntityType.ZOMBIE_VILLAGER, EntityType.EVOKER,
                EntityType.ILLUSIONER, EntityType.RAVAGER, EntityType.VEX, EntityType.VINDICATOR, EntityType.ELDER_GUARDIAN,
                EntityType.FROSTBITE
        );

        createCondition("ON_GRASS",
                (world, position) -> getBlockBelow(world, position).getBlock() == Blocks.GRASS_BLOCK,
                EntityType.CHICKEN, EntityType.COW, EntityType.DONKEY, EntityType.GOAT, EntityType.HORSE,
                EntityType.LLAMA, EntityType.MULE, EntityType.PIG, EntityType.SHEEP, EntityType.SKELETON_HORSE,
                EntityType.WOLF, EntityType.ZOMBIE_HORSE, EntityType.CAT, EntityType.PANDA, EntityType.TRADER_LLAMA
        );

        createCondition("ON_MYCELIUM",
                (world, position) -> getBlockBelow(world, position).getBlock() == Blocks.MYCELIUM,
                EntityType.MOOSHROOM
        );

        createCondition("ON_NETHER_WART_BLOCK",
                (world, position) -> getBlockBelow(world, position).getBlock() == Blocks.NETHER_WART_BLOCK,
                EntityType.HOGLIN, EntityType.PIGLIN
        );

        createCondition("ON_SAND",
                (world, position) -> getBlockBelow(world, position).getBlock() == Blocks.SAND,
                EntityType.TURTLE
        );

        createCondition("ON_TREE_OR_AIR", (world, position) -> {
            BlockState blockState = getBlockBelow(world, position);
            return blockState.is(BlockTags.LEAVES) || blockState.getBlock() == Blocks.GRASS_BLOCK ||
                    blockState.is(BlockTags.LOGS) || blockState.getBlock() == Blocks.AIR;
        }, EntityType.PARROT);
    }

    private static boolean isSlimeChunk(ServerLevel serverLevel, int chunkX, int chunkZ) {
        long slimeSeed;

        if (HAS_PAPER_CONFIG) {
            if (serverLevel.paperConfig().entities.spawning.allChunksAreSlimeChunks)
                return true;

            slimeSeed = serverLevel.paperConfig().entities.spawning.slimeChunkSeed.or(987234911L);
        } else {
            // Paper 26.4 removed Level#spigotConfig, so Spigot's config can only be read by reflection.
            Object spigotConfig = SPIGOT_CONFIG.get(serverLevel);
            slimeSeed = spigotConfig == null ? 987234911L : SPIGOT_SLIME_SEED.get(spigotConfig, 987234911);
        }

        return WorldgenRandom.seedSlimeChunk(chunkX, chunkZ, serverLevel.getSeed(), slimeSeed).nextInt(10) == 0;
    }

}
