package com.bgsoftware.wildstacker.listeners;

import com.bgsoftware.wildstacker.WildStackerPlugin;
import com.bgsoftware.wildstacker.api.enums.EntityFlag;
import com.bgsoftware.wildstacker.api.enums.SpawnCause;
import com.bgsoftware.wildstacker.api.enums.StackSplit;
import com.bgsoftware.wildstacker.api.objects.StackedEntity;
import com.bgsoftware.wildstacker.api.objects.StackedItem;
import com.bgsoftware.wildstacker.objects.WStackedEntity;
import com.bgsoftware.wildstacker.utils.Random;
import com.bgsoftware.wildstacker.utils.ServerVersion;
import com.bgsoftware.wildstacker.utils.entity.EntitiesGetter;
import com.bgsoftware.wildstacker.utils.entity.EntityStorage;
import com.bgsoftware.wildstacker.utils.entity.EntityUtils;
import com.bgsoftware.wildstacker.utils.entity.FutureEntityTracker;
import com.bgsoftware.wildstacker.utils.items.ItemUtils;
import com.bgsoftware.wildstacker.utils.legacy.EntityTypes;
import com.bgsoftware.wildstacker.utils.legacy.Materials;
import com.bgsoftware.wildstacker.utils.threads.Executor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.DyeColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Beehive;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Creature;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Fish;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.MushroomCow;
import org.bukkit.entity.Pig;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockShearEntityEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityEnterBlockEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.SheepDyeWoolEvent;
import org.bukkit.event.entity.SheepRegrowWoolEvent;
import org.bukkit.event.entity.SlimeSplitEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.vehicle.VehicleExitEvent;
import org.bukkit.event.weather.LightningStrikeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@SuppressWarnings("unused")
public final class EntitiesListener implements Listener {

    private final static Map<Location, Integer[]> beesAmount = new HashMap<>();
    private final static Map<Location, Integer> turtleEggsAmounts = new HashMap<>();
    private final static Map<Location, Integer> copperGolemStateAmounts = new HashMap<>();
    private final static Material TURTLE_EGG = Materials.getMaterialOrNull("TURTLE_EGG");
    @Nullable
    private final static Material COD_BUCKET = Materials.getMaterialOrNull("COD_BUCKET");
    @Nullable
    private final static Material PUFFERFISH_BUCKET = Materials.getMaterialOrNull("PUFFERFISH_BUCKET");
    @Nullable
    private final static Material SALMON_BUCKET = Materials.getMaterialOrNull("SALMON_BUCKET");
    @Nullable
    private final static Material TROPICAL_FISH_BUCKET = Materials.getMaterialOrNull("TROPICAL_FISH_BUCKET");
    @Nullable
    private final static Material SULFUR_CUBE_BUCKET = Materials.getMaterialOrNull("SULFUR_CUBE_BUCKET");
    @Nullable
    private final static EntityType COPPER_GOLEM = EntityUtils.getEntityTypeSafe("COPPER_GOLEM");
    @Nullable
    private final static EntityType SULFUR_CUBE = EntityUtils.getEntityTypeSafe("SULFUR_CUBE");

    public static EntitiesListener IMP;

    private final FutureEntityTracker<Integer> slimeSplitTracker = new FutureEntityTracker<>();
    private final FutureEntityTracker<Integer> mushroomTracker = new FutureEntityTracker<>();
    private final FutureEntityTracker<SpawnEggTrackedData> spawnEggTracker = new FutureEntityTracker<>();
    private final FutureEntityTracker<BucketTrackedData> bucketEntityTracker = new FutureEntityTracker<>();
    private final WildStackerPlugin plugin;

    private boolean duplicateCow = false;

    public EntitiesListener(WildStackerPlugin plugin) {
        this.plugin = plugin;
        EntitiesListener.IMP = this;

        plugin.getServer().getPluginManager().registerEvents(new EntityDeathListener(plugin), plugin);
        new PickupItemListener(plugin);

        if (ServerVersion.isAtLeast(ServerVersion.v1_13))
            plugin.getServer().getPluginManager().registerEvents(new TransformListener(), plugin);
        if (ServerVersion.isAtLeast(ServerVersion.v1_14))
            plugin.getServer().getPluginManager().registerEvents(new TurtleListener(), plugin);
        if (ServerVersion.isAtLeast(ServerVersion.v1_15))
            plugin.getServer().getPluginManager().registerEvents(new BeeListener(), plugin);
        if (ServerVersion.isAtLeast(ServerVersion.v1_20))
            plugin.getServer().getPluginManager().registerEvents(new SnifferListener(plugin), plugin);
        if (COPPER_GOLEM != null)
            plugin.getServer().getPluginManager().registerEvents(new CopperGolemListener(), plugin);

        try {
            Class.forName("org.bukkit.event.block.BlockShearEntityEvent");
            plugin.getServer().getPluginManager().registerEvents(new BlockShearEntityListener(), plugin);
        } catch (Exception ignored) {
        }
    }

    /*
     *  Event handlers
     */

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityDeathMonitor(EntityDeathEvent e) {
        if (EntityStorage.hasMetadata(e.getEntity(), EntityFlag.CORPSE) &&
                !EntityStorage.hasMetadata(e.getEntity(), EntityFlag.DEAD_ENTITY)) {
            try {
                e.getDrops().clear();
                e.setDroppedExp(0);
            } catch (Throwable ex) {
                WildStackerPlugin.log("Seems like the array of EntityDeathEvent is not an ArrayList, but a " + e.getDrops().getClass());
                ex.printStackTrace();
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDeadEntityDamage(EntityDamageEvent e) {
        if (EntityUtils.isStackable(e.getEntity()) && WStackedEntity.of(e.getEntity()).hasFlag(EntityFlag.DEAD_ENTITY)) {
            e.setDamage(0);
        }
        if (EntityStorage.hasMetadata(e.getEntity(), EntityFlag.CORPSE)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityNerfDamage(EntityDamageByEntityEvent e) {
        if (!plugin.getSettings().entitiesStackingEnabled)
            return;

        if (!EntityUtils.isStackable(e.getDamager()))
            return;

        StackedEntity stackedEntity = WStackedEntity.of(e.getDamager());

        if (!stackedEntity.isCached())
            return;

        if (stackedEntity.isNerfed()) {
            e.setCancelled(true);
            e.setDamage(0);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityNerfTeleport(EntityTeleportEvent e) {
        if (!plugin.getSettings().entitiesStackingEnabled)
            return;

        if (!plugin.getSettings().nerfedEntitiesTeleport && EntityUtils.isStackable(e.getEntity())) {
            StackedEntity stackedEntity = WStackedEntity.of(e.getEntity());
            if (stackedEntity.isCached() && stackedEntity.isNerfed())
                e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityTeleport(EntityTeleportEvent e) {
        if (EntityUtils.isStackable(e.getEntity()) && WStackedEntity.of(e.getEntity()).hasFlag(EntityFlag.DEAD_ENTITY))
            e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSlimeSplit(SlimeSplitEvent event) {
        if (!EntityUtils.isStackable(event.getEntity()) ||
                !EntityStorage.hasMetadata(event.getEntity(), EntityFlag.ORIGINAL_AMOUNT))
            return;

        int stackAmount = EntityStorage.removeMetadata(event.getEntity(), EntityFlag.ORIGINAL_AMOUNT, -1);

        if (stackAmount > 1 && event.getCount() > 0) {
            this.slimeSplitTracker.startTracking(stackAmount, event.getCount());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntitySpawn(EntitySpawnEvent e) {
        if (e.getEntityType() != COPPER_GOLEM)
            return;

        handleEntitySpawn((LivingEntity) e.getEntity(), SpawnCause.REANIMATE);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntitySpawn(CreatureSpawnEvent e) {
        if (duplicateCow && e.getEntityType() == EntityType.COW) {
            duplicateCow = false;
            e.setCancelled(true);
            e.getEntity().getWorld().spawnEntity(e.getLocation(), EntityType.COW);
            return;
        }

        handleEntitySpawn(e.getEntity(), SpawnCause.valueOf(e.getSpawnReason()));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemBasedEntityInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK ||
                !plugin.getSettings().entitiesStackingEnabled || e.getItem() == null)
            return;

        handleSulfurCubeBucketInteract(e.getItem());
        handleSpawnEggInteractionInternal(e.getItem(), e.getClickedBlock(), e.getBlockFace(), e);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntitySpawnFromEgg(CreatureSpawnEvent e) {
        if (!EntityUtils.isStackable(e.getEntity()))
            return;

        Optional<SpawnEggTrackedData> spawnEggDataOptional = spawnEggTracker.getTrackedData();

        if (!spawnEggDataOptional.isPresent() || e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.SPAWNER_EGG)
            return;

        SpawnEggTrackedData spawnEggData = spawnEggDataOptional.get();

        if (spawnEggData.entityType != null && EntityTypes.fromEntity(e.getEntity()) != spawnEggData.entityType)
            return;

        OptionalInt stackAmount = spawnEggData.stackAmount;

        EntityStorage.setMetadata(e.getEntity(), EntityFlag.SPAWN_CAUSE, SpawnCause.valueOf(e.getSpawnReason()));
        StackedEntity stackedEntity = WStackedEntity.of(e.getEntity());
        if (stackAmount.isPresent()) {
            stackedEntity.setStackAmount(stackAmount.getAsInt(), false);
            // Remove the name tag from the custom name of the egg
            e.getEntity().setCustomName(null);
            Executor.sync(stackedEntity::updateName, 1L);
        }

        if (spawnEggData.upgradeId != 0)
            ((WStackedEntity) stackedEntity).setUpgradeId(spawnEggData.upgradeId);

        spawnEggTracker.resetTracker();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntitySpawnFromBucket(CreatureSpawnEvent e) {
        SpawnCause spawnCause = SpawnCause.valueOf(e.getSpawnReason());

        if (spawnCause != SpawnCause.BUCKET || !EntityUtils.isStackable(e.getEntity()))
            return;

        Optional<BucketTrackedData> bucketDataOptional = bucketEntityTracker.getTrackedData();
        if (!bucketDataOptional.isPresent())
            return;

        BucketTrackedData bucketData = bucketDataOptional.get();

        // Make sure the entity was spawned from the bucket that was tracked.
        if (bucketData.bucketType != getBucketType(e.getEntity()))
            return;

        EntityStorage.setMetadata(e.getEntity(), EntityFlag.SPAWN_CAUSE, spawnCause);
        StackedEntity stackedEntity = WStackedEntity.of(e.getEntity());
        stackedEntity.setStackAmount(bucketData.stackAmount, false);
        Executor.sync(stackedEntity::updateName, 1L);

        bucketEntityTracker.resetTracker();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketEntityPlace(PlayerBucketEmptyEvent e) {
        Material bucketType = e.getBucket();

        if (!plugin.getSettings().entitiesStackingEnabled ||
                (bucketType != SULFUR_CUBE_BUCKET && !Materials.isFishBucket(bucketType)))
            return;

        // The entity is spawned right after this event, so the bucket's stack amount is tracked here.
        PlayerInventory playerInventory = e.getPlayer().getInventory();
        ItemStack usedItem = ItemUtils.getItemFromHand(playerInventory, ItemUtils.getHand(e));
        // PlayerBucketEvent#getHand does not exist in older versions, therefore the off-hand is checked as well.
        if (usedItem == null || usedItem.getType() != bucketType)
            usedItem = ItemUtils.getItemInOffhand(playerInventory);

        if (usedItem == null || usedItem.getType() != bucketType) {
            bucketEntityTracker.resetTracker();
            return;
        }

        trackBucketEntity(usedItem);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerCatchFishWithBucket(PlayerInteractEntityEvent e) {
        ItemStack inHand = e.getPlayer().getItemInHand();

        //noinspection deprecation
        if (!(e.getRightClicked() instanceof Fish) || ServerVersion.isLegacy() || inHand == null || inHand.getType() != Material.WATER_BUCKET)
            return;

        StackedEntity stackedEntity = WStackedEntity.of(e.getRightClicked());

        if (stackedEntity.getStackAmount() <= 1)
            return;

        Material fishBucketType = getBucketType((LivingEntity) e.getRightClicked());

        if (fishBucketType == null)
            return;

        e.setCancelled(true);

        ItemStack fishBucketItem = ItemUtils.setSpawnerItemAmount(new ItemStack(fishBucketType), stackedEntity.getStackAmount());

        stackedEntity.remove();

        EquipmentSlot usedHand = ItemUtils.getHand(e);
        ItemUtils.removeItemFromHand(e.getPlayer(), 1, usedHand);

        ItemUtils.addItem(fishBucketItem, e.getPlayer().getInventory(), e.getRightClicked().getLocation());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerCatchSulfurCubeWithBucket(PlayerInteractEntityEvent e) {
        if (SULFUR_CUBE_BUCKET == null || SULFUR_CUBE == null)
            return;

        ItemStack inHand = e.getPlayer().getItemInHand();
        if (inHand == null || inHand.getType() != Material.BUCKET || e.getRightClicked().getType() != SULFUR_CUBE ||
                !((Ageable) e.getRightClicked()).isAdult())
            return;

        StackedEntity stackedEntity = WStackedEntity.of(e.getRightClicked());
        if (stackedEntity.getStackAmount() <= 1)
            return;

        e.setCancelled(true);

        ItemStack sulfurBucketItem = ItemUtils.setSpawnerItemAmount(
                plugin.getNMSAdapter().createSulfurCubeBucketItem(e.getRightClicked()),
                stackedEntity.getStackAmount());

        stackedEntity.remove();

        // Do not remove bucket from Creative players
        if (e.getPlayer().getGameMode() != GameMode.CREATIVE) {
            EquipmentSlot usedHand = ItemUtils.getHand(e);
            ItemUtils.removeItemFromHand(e.getPlayer(), 1, usedHand);
        }

        // Adding the item back at the end of the tick as sometimes the right-click was triggered
        // with the given bucket, causing an extra Sulfur Cube to spawn
        Executor.runAtEndOfTick(() ->
                ItemUtils.addItem(sulfurBucketItem, e.getPlayer().getInventory(), e.getRightClicked().getLocation()));
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSlimeSplitAsyncCatch(SlimeSplitEvent e) {
        //Fixes a async catch exception with auto-clear task
        if (!Bukkit.isPrimaryThread())
            e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSheepDye(SheepDyeWoolEvent e) {
        if (!plugin.getSettings().entitiesStackingEnabled || !StackSplit.SHEEP_DYE.isEnabled())
            return;

        StackedEntity stackedEntity = WStackedEntity.of(e.getEntity());

        DyeColor originalColor = e.getEntity().getColor();

        Executor.sync(() -> {
            if (stackedEntity.getStackAmount() > 1) {
                e.getEntity().setColor(originalColor);
                stackedEntity.decreaseStackAmount(1, true);
                StackedEntity duplicate = stackedEntity.spawnDuplicate(1);
                ((Sheep) duplicate.getLivingEntity()).setColor(e.getColor());
                duplicate.runStackAsync(null);
            } else {
                stackedEntity.runStackAsync(null);
            }
        }, 1L);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerShearEntity(PlayerShearEntityEvent e) {
        handleEntityShear(e, e.getEntity());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onWoolRegrow(SheepRegrowWoolEvent e) {
        if (!plugin.getSettings().entitiesStackingEnabled)
            return;

        StackedEntity stackedEntity = WStackedEntity.of(e.getEntity());

        if (!e.getEntity().isSheared())
            return;

        Executor.sync(() -> {
            if (stackedEntity.getStackAmount() > 1) {
                e.getEntity().setSheared(true);
                stackedEntity.decreaseStackAmount(1, true);
                StackedEntity duplicated = stackedEntity.spawnDuplicate(1);
                ((Sheep) duplicated.getLivingEntity()).setSheared(false);
                duplicated.runStackAsync(null);
            } else {
                stackedEntity.runStackAsync(null);
            }
        }, 1L);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityNameTag(PlayerInteractEntityEvent e) {
        EquipmentSlot usedHand = ItemUtils.getHand(e);
        ItemStack inHand = ItemUtils.getItemFromHand(e.getPlayer().getInventory(), usedHand);

        if (inHand == null || inHand.getType() != Material.NAME_TAG || !inHand.hasItemMeta() || !inHand.getItemMeta().hasDisplayName()
                || e.getRightClicked() instanceof EnderDragon || !EntityUtils.isStackable(e.getRightClicked()))
            return;

        String displayName = inHand.getItemMeta().getDisplayName();
        StackedEntity stackedEntity = WStackedEntity.of(e.getRightClicked());

        boolean shouldSplit = plugin.getSettings().entitiesStackingEnabled && StackSplit.NAME_TAG.isEnabled();
        if (!shouldSplit || stackedEntity.getStackAmount() <= 1) {
            ((WStackedEntity) stackedEntity).setNameTag();
            if (shouldSplit)
                stackedEntity.runStackAsync(null);
            return;
        }

        Executor.sync(() -> {
            if (stackedEntity.getStackAmount() <= 1) {
                ((WStackedEntity) stackedEntity).setNameTag();
                stackedEntity.runStackAsync(null);
                return;
            }

            stackedEntity.setCustomName("");
            stackedEntity.decreaseStackAmount(1, true);
            StackedEntity duplicated = stackedEntity.spawnDuplicate(1);
            duplicated.setCustomName(displayName);
            ((WStackedEntity) duplicated).setNameTag();
        }, 2L);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityFeed(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Animals))
            return;

        EquipmentSlot usedHand = ItemUtils.getHand(e);
        ItemStack inHand = ItemUtils.getItemFromHand(e.getPlayer().getInventory(), usedHand);

        if (inHand == null || !plugin.getNMSEntities().isAnimalFood((Animals) e.getRightClicked(), inHand))
            return;

        if (!EntityUtils.canBeBred((Animals) e.getRightClicked()))
            return;

        StackedEntity stackedEntity = WStackedEntity.of(e.getRightClicked());
        int inventoryItemsAmount = plugin.getSettings().smartBreedingConsumeEntireInventory ?
                ItemUtils.countItem(e.getPlayer().getInventory(), inHand) : inHand.getAmount();

        if (stackedEntity.getStackAmount() > 1) {
            int itemsAmountToRemove;

            if (plugin.getSettings().smartBreedingEnabled) {
                int breedableAmount = e.getPlayer().getGameMode() == GameMode.CREATIVE ?
                        stackedEntity.getStackAmount() :
                        Math.min(stackedEntity.getStackAmount(), inventoryItemsAmount);

                if (breedableAmount % 2 != 0)
                    breedableAmount--;

                if (breedableAmount < 2)
                    return;

                // Setting the entity to be in love-mode.
                plugin.getNMSEntities().setInLove((Animals) e.getRightClicked(), e.getPlayer(), true);

                itemsAmountToRemove = breedableAmount;

                ItemStack inHandCopy = inHand.clone();

                Executor.sync(() -> {
                    // Spawning the baby after 2.5 seconds
                    int babiesAmount = itemsAmountToRemove / 2;

                    // Making sure the entities are not in a love-mode anymore.
                    plugin.getNMSEntities().setInLove((Animals) e.getRightClicked(), e.getPlayer(), false);

                    // Resetting the breeding of the entity to 5 minutes
                    ((Animals) e.getRightClicked()).setAge(6000);

                    // Calculate exp to drop
                    int expToDrop = Random.nextInt(1, 7, babiesAmount);

                    LivingEntity childEntity;

                    if (EntityTypes.fromEntity(stackedEntity.getLivingEntity()) == EntityTypes.TURTLE) {
                        // Turtles should lay an egg instead of spawning a baby.
                        plugin.getNMSEntities().setTurtleEgg(stackedEntity.getLivingEntity());
                        stackedEntity.setFlag(EntityFlag.BREEDABLE_AMOUNT, babiesAmount);
                        childEntity = null;
                    } else {
                        StackedEntity duplicated = ((WStackedEntity) stackedEntity).spawnDuplicate(babiesAmount, SpawnCause.BREEDING, _childEntity -> {
                            return plugin.getNMSEntities().callEntityBreedEvent((LivingEntity) _childEntity, (LivingEntity) e.getRightClicked(),
                                    (LivingEntity) e.getRightClicked(), e.getPlayer(), inHandCopy, expToDrop);
                        });
                        childEntity = duplicated == null ? null : duplicated.getLivingEntity();
                    }

                    if (childEntity != null) {
                        ((Animals) childEntity).setBaby();
                        EntityUtils.spawnExp(stackedEntity.getLocation(), expToDrop);
                    }
                }, 50L);
            } else if (StackSplit.ENTITY_BREED.isEnabled()) {
                stackedEntity.decreaseStackAmount(1, true);
                StackedEntity duplicated = stackedEntity.spawnDuplicate(1);
                plugin.getNMSEntities().setInLove((Animals) duplicated.getLivingEntity(), e.getPlayer(), true);
                itemsAmountToRemove = 1;
            } else {
                return;
            }

            e.setCancelled(true);

            if (e.getPlayer().getGameMode() != GameMode.CREATIVE) {
                int inHandItemsAmount = inHand.getAmount();

                if (itemsAmountToRemove >= inHandItemsAmount) {
                    ItemUtils.setItemInHand(e.getPlayer().getInventory(), usedHand, null);
                    if (itemsAmountToRemove > inHandItemsAmount)
                        ItemUtils.removeItemFromHand(e.getPlayer().getInventory(), inHand, itemsAmountToRemove - inHandItemsAmount);
                } else {
                    ItemStack newItem = inHand.clone();
                    newItem.setAmount(inHandItemsAmount - itemsAmountToRemove);
                    ItemUtils.setItemInHand(e.getPlayer().getInventory(), usedHand, newItem);
                }

            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityBreed(CreatureSpawnEvent e) {
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.BREEDING && plugin.getSettings().stackAfterBreed) {
            EntitiesGetter.getNearbyEntities(e.getEntity().getLocation(), 5, entity -> EntityUtils.isStackable(entity) &&
                            (!(entity instanceof Animals) || !plugin.getNMSEntities().isInLove((Animals) entity)))
                    .forEach(entity -> WStackedEntity.of(entity).runStackAsync(null));
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onMobAgro(EntityTargetLivingEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity) || !(e.getTarget() instanceof Player))
            return;

        EntityTypes entityType = EntityTypes.fromEntity((LivingEntity) e.getEntity());

        switch (entityType) {
            case BEE:
                if (!StackSplit.BEE_AGRO.isEnabled())
                    return;
                break;
            case IRON_GOLEM:
                if (!StackSplit.IRON_GOLEM_AGRO.isEnabled())
                    return;
                break;
            case WOLF:
                if (!StackSplit.WOLF_AGRO.isEnabled())
                    return;
                break;
            case PIGLIN:
            case ZOMBIE_PIGMAN:
                if (!StackSplit.PIGMAN_AGRO.isEnabled())
                    return;
                break;
            default:
                return;
        }

        Creature creature = (Creature) e.getEntity();
        StackedEntity stackedEntity = WStackedEntity.of(creature);

        if (stackedEntity.getStackAmount() > 1) {
            for (int i = 0; i < stackedEntity.getStackAmount() - 1; i++) {
                Executor.sync(() -> {
                    if (creature.getTarget() != null) {
                        StackedEntity duplicate = stackedEntity.spawnDuplicate(1);
                        ((Creature) duplicate.getLivingEntity()).setTarget(creature.getTarget());
                        ((WStackedEntity) duplicate).setStackFlag(entity -> ((Creature) entity).getTarget() == null);
                        stackedEntity.setStackAmount(stackedEntity.getStackAmount() - 1, true);
                    }
                }, i * 20);
            }
        }

    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVehicleEnter(VehicleEnterEvent e) {
        if (!EntityUtils.isStackable(e.getEntered()))
            return;

        StackedEntity stackedEntity = WStackedEntity.of(e.getEntered());

        if (stackedEntity.getStackAmount() <= 1 || !StackSplit.ENTER_VEHICLE.isEnabled() ||
                stackedEntity.hasFlag(EntityFlag.ADD_TO_VEHICLE))
            return;

        e.setCancelled(true);

        if (!plugin.getSettings().entitiesFillVehicles &&
                plugin.getNMSEntities().getPassengersCount(e.getVehicle()) >= 1 && stackedEntity.getStackAmount() > 1)
            return;

        stackedEntity.decreaseStackAmount(1, true);
        StackedEntity duplicated = stackedEntity.spawnDuplicate(1);

        try {
            stackedEntity.setFlag(EntityFlag.ADD_TO_VEHICLE, true);
            plugin.getNMSEntities().enterVehicle(e.getVehicle(), duplicated.getLivingEntity());
        } finally {
            stackedEntity.removeFlag(EntityFlag.ADD_TO_VEHICLE);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVehicleExit(VehicleExitEvent e) {
        if (!EntityUtils.isStackable(e.getExited()))
            return;

        StackedEntity stackedEntity = WStackedEntity.of(e.getExited());
        stackedEntity.runStackAsync(null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCreatureSpawnMonitor(CreatureSpawnEvent event) {
        if (event.isCancelled())
            handleEntityCacheClear(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSpawnerSpawnMonitor(SpawnerSpawnEvent event) {
        if (event.isCancelled() && event.getEntity() instanceof LivingEntity)
            handleEntityCacheClear((LivingEntity) event.getEntity());
    }

    // When a lightning hits pigs, the EntityTransformEvent is not called for no reason.
    // This trick should do the job.
    // For reference, https://github.com/BG-Software-LLC/WildStacker/issues/481
    @EventHandler(priority = EventPriority.MONITOR)
    public void onLightningStrike(LightningStrikeEvent event) {
        if (event.getLightning().isEffect())
            return;

        List<Integer> nearbyEntitiesAmounts = event.getWorld().getNearbyEntities(event.getLightning().getLocation(), 2, 2, 2)
                .stream().filter(entity -> entity instanceof Pig).map(entity -> WStackedEntity.of(entity).getStackAmount())
                .collect(Collectors.toList());

        if (!nearbyEntitiesAmounts.isEmpty()) {
            Executor.sync(() -> {
                for (Entity entity : event.getWorld().getNearbyEntities(event.getLightning().getLocation(), 2, 2, 2)) {
                    if (entity instanceof PigZombie) {
                        this.handleEntityTransform(entity, "LIGHTNING", nearbyEntitiesAmounts.remove(0), SpawnCause.LIGHTNING, false);
                    }
                }
            }, 2L);
        }
    }

    /*
     *  General methods
     */

    @Nullable
    private static Material getBucketType(LivingEntity livingEntity) {
        switch (EntityTypes.fromEntity(livingEntity)) {
            case COD:
                return COD_BUCKET;
            case PUFFERFISH:
                return PUFFERFISH_BUCKET;
            case SALMON:
                return SALMON_BUCKET;
            case TROPICAL_FISH:
                return TROPICAL_FISH_BUCKET;
            case SULFUR_CUBE:
                return SULFUR_CUBE_BUCKET;
            default:
                return null;
        }
    }

    private void handleSulfurCubeBucketInteract(ItemStack usedItem) {
        // PlayerBucketEmptyEvent is not called for sulfur cube buckets in Spigot and Paper before 26.3,
        // therefore they are also tracked when interacting with them.
        if (SULFUR_CUBE_BUCKET != null && usedItem.getType() == SULFUR_CUBE_BUCKET)
            trackBucketEntity(usedItem);
    }

    private void trackBucketEntity(ItemStack usedItem) {
        int stackAmount = ItemUtils.getSpawnerItemAmount(usedItem);
        if (stackAmount <= 1) {
            bucketEntityTracker.resetTracker();
            return;
        }

        bucketEntityTracker.startTracking(new BucketTrackedData(stackAmount, usedItem.getType()), 1);
        // Clear the tracker in case no entity was spawned from the bucket.
        Executor.sync(bucketEntityTracker::resetTracker, 1L);
    }

    public boolean handleSpawnEggInteraction(@Nullable ItemStack usedItem, Block clickedBlock, BlockFace blockFace, PlayerInteractEvent event) {
        return plugin.getSettings().entitiesStackingEnabled && usedItem != null &&
                handleSpawnEggInteractionInternal(usedItem, clickedBlock, blockFace, event);
    }

    private boolean handleSpawnEggInteractionInternal(ItemStack usedItem, Block clickedBlock, BlockFace blockFace, PlayerInteractEvent event) {
        if (plugin.getSettings().blacklistedEntities.contains(SpawnCause.SPAWNER_EGG) ||
                !Materials.isValidAndSpawnEgg(usedItem))
            return false;

        SpawnEggTrackedData trackedData = new SpawnEggTrackedData();
        trackedData.stackAmount = ItemUtils.getSpawnerItemAmountOptional(usedItem);
        trackedData.upgradeId = ItemUtils.getSpawnerUpgrade(usedItem);

        if (Materials.isValidAndSpawnEgg(usedItem)) {
            trackedData.entityType = ItemUtils.getEntityType(usedItem);

            if (trackedData.entityType == null) {
                this.spawnEggTracker.resetTracker();
                return false;
            }

            EntityType nmsEntityType = ItemUtils.getNMSEntityType(usedItem);
            if (nmsEntityType != null) {
                event.setCancelled(true);
                trackedData.entityType = EntityTypes.fromName(nmsEntityType.name());
                Location toSpawn = clickedBlock.getRelative(blockFace).getLocation().add(0.5, 0, 0.5);
                if (toSpawn.getBlock().getType() != Material.AIR)
                    toSpawn = toSpawn.add(0, 1, 0);
                // The entity is spawned right away, therefore the tracker must be started before spawning it.
                trackSpawnEgg(trackedData);
                plugin.getSystemManager().spawnEntityWithoutStacking(toSpawn, nmsEntityType.getEntityClass(), SpawnCause.SPAWNER_EGG);
                return true;
            }
        }

        trackSpawnEgg(trackedData);

        return true;
    }

    private void trackSpawnEgg(SpawnEggTrackedData trackedData) {
        this.spawnEggTracker.startTracking(trackedData, 1);
        // Clear the tracker in case no entity was spawned from the egg.
        Executor.sync(this.spawnEggTracker::resetTracker, 1L);
    }

    // Handle entity removed from world.
    public void handleEntityRemove(Entity entity) {
        if (EntityUtils.isStackable(entity)) {
            StackedEntity stackedEntity = plugin.getDataHandler().stackedEntityStore.remove(entity.getEntityId());
            if (stackedEntity != null)
                plugin.getSystemManager().saveEntity(stackedEntity);
        } else if (entity instanceof Item) {
            StackedItem stackedItem = plugin.getDataHandler().stackedItemStore.remove(entity.getEntityId());
            if (stackedItem != null)
                plugin.getSystemManager().saveItem(stackedItem);
        }
        EntityStorage.clearMetadata(entity, 100L);
    }

    private void handleEntitySpawn(LivingEntity entity, SpawnCause spawnCause) {
        if (!plugin.getSettings().entitiesStackingEnabled)
            return;

        if (!EntityUtils.isStackable(entity) || EntityStorage.hasMetadata(entity, EntityFlag.CORPSE))
            return;

        EntitiesGetter.handleEntitySpawn(entity);

        EntityStorage.setMetadata(entity, EntityFlag.SPAWN_CAUSE, spawnCause);
        StackedEntity stackedEntity = WStackedEntity.of(entity);

        EntityTypes entityType = EntityTypes.fromEntity(entity);

        // In case the entity with a name already, we want to treat is as he was nametagged
        // The exception to this is copper golem that born from statue
        if (entity.getCustomName() != null && entityType != EntityTypes.COPPER_GOLEM &&
                spawnCause != SpawnCause.REANIMATE) {
            if ((stackedEntity.getStackAmount() <= 1 && stackedEntity.isDefaultUpgrade()) ||
                    !entity.getCustomName().equals(EntityUtils.getEntityName(stackedEntity)))
                ((WStackedEntity) stackedEntity).setNameTag();
        }

        if (entityType == EntityTypes.COW) {
            mushroomTracker.getTrackedData().ifPresent(mushroomCount -> {
                stackedEntity.setStackAmount(mushroomCount, true);
                mushroomTracker.decreaseTrackCount();
            });
        } else if (spawnCause == SpawnCause.SLIME_SPLIT) {
            this.slimeSplitTracker.getTrackedData().ifPresent(originalStackAmount -> {
                stackedEntity.setStackAmount(originalStackAmount, true);
                this.slimeSplitTracker.decreaseTrackCount();
            });
        } else if (spawnCause == SpawnCause.BEEHIVE && entityType == EntityTypes.BEE) {
            org.bukkit.entity.Bee bee = (org.bukkit.entity.Bee) entity;
            Integer[] beesAmount = EntitiesListener.beesAmount.get(bee.getHive());
            if (beesAmount != null) {
                for (int i = beesAmount.length - 1; i >= 0; i--) {
                    if (beesAmount[i] != -1) {
                        stackedEntity.setStackAmount(beesAmount[i], true);
                        beesAmount[i] = -1;
                        break;
                    }
                    if (i == 0)
                        EntitiesListener.beesAmount.remove(bee.getHive());
                }
            }
        } else if (spawnCause == SpawnCause.EGG && entityType == EntityTypes.TURTLE) {
            Location homeLocation = plugin.getNMSEntities().getTurtleHome(entity);
            Integer cachedEggs = homeLocation == null ? null : turtleEggsAmounts.remove(homeLocation);
            if (cachedEggs != null && cachedEggs > 1) {
                int newBabiesAmount = Random.nextInt(1, 4, cachedEggs);
                int stackLimit = stackedEntity.getStackLimit();

                if (newBabiesAmount > stackLimit) {
                    int amountOfNewEntities = newBabiesAmount / stackLimit;
                    for (int i = 0; i < amountOfNewEntities; ++i) {
                        stackedEntity.spawnDuplicate(stackLimit, SpawnCause.EGG);
                    }
                    newBabiesAmount -= (stackLimit * amountOfNewEntities);
                }

                if (newBabiesAmount > 0)
                    WStackedEntity.of(entity).setStackAmount(newBabiesAmount, true);
            }
        } else if (spawnCause == SpawnCause.REANIMATE && entityType == EntityTypes.COPPER_GOLEM) {
            Location entityLocation = entity.getLocation();
            Location statueLocation = new Location(entityLocation.getWorld(), entityLocation.getBlockX(),
                    entityLocation.getBlockY(), entityLocation.getBlockZ());
            Integer cachedStatueCount = copperGolemStateAmounts.remove(statueLocation);
            if (cachedStatueCount != null && cachedStatueCount > 1) {
                // Update in the next tick as the name of the copper golem is updated by NMS.
                Executor.runAtEndOfTick(() -> {
                    stackedEntity.setSpawnCause(spawnCause);
                    stackedEntity.setStackAmount(cachedStatueCount, true);
                });
            }
        }

        if (!stackedEntity.isCached())
            return;

        Location entityLocation = entity.getLocation();

        //Chunk Limit
        Executor.sync(() -> {
            if (entityLocation.getWorld().isChunkLoaded(entityLocation.getBlockX() >> 4, entityLocation.getBlockZ() >> 4) &&
                    isChunkLimit(entityLocation.getChunk()))
                stackedEntity.remove();
        }, 5L);

        if (stackedEntity.getAndRemoveFlag(EntityFlag.BYPASS_STACKING) != null) {
            return;
        }

        //EpicSpawners has it's own event
        if (stackedEntity.getSpawnCause() == SpawnCause.EPIC_SPAWNERS)
            return;

        if (!plugin.getSettings().spawnersStackingEnabled && plugin.getProviders().handleEntityStackingInsideEvent() &&
                spawnCause == SpawnCause.SPAWNER)
            return;

        Consumer<Optional<LivingEntity>> entityConsumer = entityOptional -> {
            if (!entityOptional.isPresent())
                stackedEntity.updateNerfed();
        };

        boolean stackWithDelay = Optional.ofNullable((Boolean)
                        EntityStorage.removeMetadata(entity, EntityFlag.DELAY_STACK))
                .orElse(false);

        //Need to add a delay so eggs will get removed from inventory
        // Creakings are bound to their creaking heart only after the spawn event
        if (stackWithDelay || plugin.getProviders().handleEntityStackingWithDelay() ||
                spawnCause == SpawnCause.SPAWNER_EGG || spawnCause == SpawnCause.CUSTOM ||
                spawnCause == SpawnCause.COMMAND || spawnCause == SpawnCause.EGG ||
                entityType == EntityTypes.WITHER || entityType == EntityTypes.IRON_GOLEM ||
                entityType == EntityTypes.SNOW_GOLEM || entityType == EntityTypes.CREAKING ||
                entityType.isSlime() || !entity.isValid())
            Executor.sync(() -> stackedEntity.runStackAsync(entityConsumer), 1L);
        else
            stackedEntity.runStackAsync(entityConsumer);
    }

    private void handleEntityCacheClear(LivingEntity livingEntity) {
        // Removing the entity from cache.
        plugin.getDataHandler().stackedEntityStore.remove(livingEntity.getEntityId());
        EntityStorage.clearMetadata(livingEntity);
    }

    private void handleEntityShear(Cancellable cancellable, Entity entity) {
        if (!plugin.getSettings().entitiesStackingEnabled || !EntityUtils.isStackable(entity))
            return;

        StackedEntity stackedEntity = WStackedEntity.of(entity);

        if (entity instanceof MushroomCow) {
            if (StackSplit.MUSHROOM_SHEAR.isEnabled()) {
                /* When mushroom cows are sheared, they are removed from the world and a new cow is spawned.
                Therefore, we need to do two things. First, spawn a duplicate of the mushroom cow so it doesn't disappear.
                Secondly, we want to spawn a new cow. This is because the original cow is considered invalid when the
                spawn event is called. The mushroomSpawn is used to determine when the cow is spawned and to spawn another. */
                if (stackedEntity.getStackAmount() > 1) {
                    stackedEntity.spawnDuplicate(stackedEntity.getStackAmount() - 1, SpawnCause.SHEARED);
                }
                duplicateCow = true;
            } else {
                int mushroomAmount = 5 * (stackedEntity.getStackAmount() - 1);
                ItemStack mushroomItem = new ItemStack(Material.RED_MUSHROOM, mushroomAmount);
                ItemUtils.dropItem(mushroomItem, entity.getLocation());
                mushroomTracker.startTracking(stackedEntity.getStackAmount(), 1);
            }
        } else if (entity instanceof Sheep) {
            int stackAmount = stackedEntity.getStackAmount();
            if (StackSplit.SHEEP_SHEAR.isEnabled()) {
                Executor.sync(() -> {
                    if (stackAmount > 1) {
                        ((Sheep) entity).setSheared(false);
                        stackedEntity.setStackAmount(stackAmount - 1, true);
                        StackedEntity duplicate = stackedEntity.spawnDuplicate(1, SpawnCause.SHEARED);
                        ((Sheep) duplicate.getLivingEntity()).setSheared(true);
                        duplicate.runStackAsync(null);
                    } else {
                        stackedEntity.runStackAsync(null);
                    }
                }, 0L);
            } else if (stackAmount > 1) {
                int woolAmount = ThreadLocalRandom.current().nextInt(2 * (stackAmount - 1)) + stackAmount - 1;
                ItemStack woolItem = Materials.getWool((((Sheep) entity).getColor()));
                woolItem.setAmount(woolAmount);
                ItemUtils.dropItem(woolItem, entity.getLocation());
            }
        }
    }

    private void handleEntityTransform(Entity entityBukkit, Entity transformedEntityBukkit, String reason) {
        StackedEntity stackedEntity = WStackedEntity.of(entityBukkit);

        if (stackedEntity.getStackAmount() > 1) {
            // The transformed entity inherits the custom name of the original entity, which is the stack name
            // unless the original entity was name-tagged or stack names are disabled.
            boolean clearStackName = !stackedEntity.hasNameTag() && !plugin.getSettings().entitiesCustomName.isEmpty();
            if (this.handleEntityTransform(transformedEntityBukkit, reason, stackedEntity.getStackAmount(),
                    stackedEntity.getSpawnCause(), clearStackName))
                stackedEntity.remove();
        }
    }

    private boolean handleEntityTransform(Entity transformedEntityBukkit, String reason, int originalStackAmount,
                                          SpawnCause defaultCause, boolean clearStackName) {
        if (!plugin.getSettings().entitiesFilteredTransforms.contains(reason))
            return false;

        StackedEntity transformedEntity = WStackedEntity.of(transformedEntityBukkit);
        boolean multipleEntities = !transformedEntity.isCached();

        SpawnCause spawnCause;

        try {
            spawnCause = SpawnCause.valueOf(reason);
        } catch (IllegalArgumentException ex) {
            spawnCause = defaultCause;
        }

        if (multipleEntities) {
            if (clearStackName) {
                transformedEntity.setCustomName(null);
                transformedEntity.setCustomNameVisible(false);
            }

            int duplicatesAmount = originalStackAmount - 1;
            if (duplicatesAmount > 0) {
                SpawnCause duplicatesSpawnCause = spawnCause;
                Location location = transformedEntityBukkit.getLocation();
                // In some versions, the data of the transformed entity is set only after the event is called
                // (for example, the villager data of cured zombie villagers), so it is duplicated a tick later.
                Executor.sync(() -> {
                    boolean transformedEntityValid = transformedEntity.getLivingEntity().isValid();
                    for (int i = 0; i < duplicatesAmount; i++) {
                        if (transformedEntityValid) {
                            transformedEntity.spawnDuplicate(1, duplicatesSpawnCause);
                        } else {
                            plugin.getSystemManager().spawnEntityWithoutStacking(location,
                                    transformedEntityBukkit.getType().getEntityClass(), duplicatesSpawnCause);
                        }
                    }
                }, 1L);
            }
        } else {
            StackedEntity transformed = WStackedEntity.of(transformedEntityBukkit);
            transformed.setStackAmount(originalStackAmount, true);
            transformed.setSpawnCause(spawnCause);
            transformed.updateNerfed();
            Executor.sync(() -> transformed.runStackAsync(null), 1L);
        }

        return true;
    }

    private boolean isChunkLimit(Chunk chunk) {
        int chunkLimit = plugin.getSettings().entitiesChunkLimit;

        if (chunkLimit <= 0)
            return false;

        return (int) Arrays.stream(chunk.getEntities()).filter(EntityUtils::isStackable).count() > chunkLimit;
    }

    private class TransformListener implements Listener {

        @EventHandler
        public void onEntityTransform(org.bukkit.event.entity.EntityTransformEvent e) {
            handleEntityTransform(e.getEntity(), e.getTransformedEntity(), e.getTransformReason().name());
        }

    }

    private class BeeListener implements Listener {

        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onBee(EntityEnterBlockEvent e) {
            if (e.getBlock().getState() instanceof Beehive && EntityUtils.isStackable(e.getEntity())) {
                Beehive beehive = (Beehive) e.getBlock().getState();
                StackedEntity stackedEntity = WStackedEntity.of(e.getEntity());

                if (!stackedEntity.isCached())
                    return;

                Integer[] arr = beesAmount.computeIfAbsent(e.getBlock().getLocation(), l -> {
                    Integer[] newArr = new Integer[beehive.getEntityCount()];
                    Arrays.fill(newArr, -1);
                    return newArr;
                });

                for (int i = 0; i < arr.length; i++) {
                    if (arr[i] == -1) {
                        arr[i] = stackedEntity.getStackAmount();
                        break;
                    }
                }

                plugin.getSystemManager().removeStackObject(stackedEntity);
            }
        }

    }

    private class TurtleListener implements Listener {

        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onTurtleEggLay(EntityChangeBlockEvent e) {
            if (!plugin.getSettings().smartBreedingEnabled)
                return;

            if (!(e.getEntity() instanceof org.bukkit.entity.Turtle) || e.getTo() != TURTLE_EGG)
                return;

            StackedEntity stackedEntity = WStackedEntity.of(e.getEntity());

            Integer breedableAmount = stackedEntity.getAndRemoveFlag(EntityFlag.BREEDABLE_AMOUNT);
            if (breedableAmount == null || breedableAmount <= 1)
                return;

            Executor.sync(() -> plugin.getNMSWorld().setTurtleEggsAmount(e.getBlock(), 1), 1L);
            turtleEggsAmounts.put(e.getBlock().getLocation(), breedableAmount);
        }

    }

    private static class CopperGolemListener implements Listener {

        @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
        public void onCopperGolemStatue(EntityChangeBlockEvent e) {
            if (e.getEntityType() != COPPER_GOLEM)
                return;

            StackedEntity stackedEntity = WStackedEntity.of(e.getEntity());

            int stackAmount = stackedEntity.getStackAmount();
            if (stackAmount <= 1)
                return;

            copperGolemStateAmounts.put(e.getBlock().getLocation(), stackedEntity.getStackAmount());
        }

    }

    private class BlockShearEntityListener implements Listener {

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onBlockShearEntity(BlockShearEntityEvent e) {
            handleEntityShear(e, e.getEntity());
        }

    }

    private static class SnifferListener implements Listener {

        private static final Material[] SNIFFER_DIGGABLE_ITEMS = new Material[]{
                Materials.getMaterialOrNull("TORCHFLOWER_SEEDS"),
                Materials.getMaterialOrNull("PITCHER_POD")
        };

        private final WildStackerPlugin plugin;

        SnifferListener(WildStackerPlugin plugin) {
            this.plugin = plugin;
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onBlockShearEntity(org.bukkit.event.entity.EntityDropItemEvent e) {
            if (!plugin.getSettings().entitiesStackingEnabled || !plugin.getSettings().multiplySnifferSeeds ||
                    !EntityUtils.isStackable(e.getEntity()))
                return;

            // Only listen to sniffers
            if (EntityTypes.fromEntity((LivingEntity) e.getEntity()) != EntityTypes.SNIFFER)
                return;

            StackedEntity stackedEntity = WStackedEntity.of(e.getEntity());

            int extraItemsCount = stackedEntity.getStackAmount();

            // Do not multiply drops of single stack mobs
            if (extraItemsCount <= 1)
                return;

            e.setCancelled(true);

            Location entityLocation = e.getEntity().getLocation();

            generateItemsTable(extraItemsCount, (itemType, count) -> {
                ItemStack itemStack = new ItemStack(itemType);
                plugin.getSystemManager().spawnItemWithAmount(entityLocation, itemStack, count);
            });
        }

        private void generateItemsTable(int itemsTableSize, ItemsTableCallback callback) {
            int i;
            for (i = 0; i < SNIFFER_DIGGABLE_ITEMS.length - 1; ++i) {
                int count = Random.nextInt(0, itemsTableSize, 1);
                if (count > 0) {
                    itemsTableSize -= count;
                    callback.apply(SNIFFER_DIGGABLE_ITEMS[i], count);
                }
            }

            if (itemsTableSize > 0) {
                callback.apply(SNIFFER_DIGGABLE_ITEMS[i], itemsTableSize);
            }
        }

        private interface ItemsTableCallback {

            void apply(Material itemType, int count);

        }

    }

    private static class BucketTrackedData {

        private final int stackAmount;
        private final Material bucketType;

        BucketTrackedData(int stackAmount, Material bucketType) {
            this.stackAmount = stackAmount;
            this.bucketType = bucketType;
        }

    }

    private static class SpawnEggTrackedData {

        private OptionalInt stackAmount;
        private int upgradeId;
        private EntityTypes entityType;

        public SpawnEggTrackedData() {

        }

    }

}
