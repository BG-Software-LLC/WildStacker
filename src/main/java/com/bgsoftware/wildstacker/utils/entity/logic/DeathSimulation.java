package com.bgsoftware.wildstacker.utils.entity.logic;

import com.bgsoftware.common.reflection.ReflectField;
import com.bgsoftware.wildstacker.WildStackerPlugin;
import com.bgsoftware.wildstacker.api.enums.EntityFlag;
import com.bgsoftware.wildstacker.api.enums.SpawnCause;
import com.bgsoftware.wildstacker.api.enums.StackSplit;
import com.bgsoftware.wildstacker.api.enums.UnstackResult;
import com.bgsoftware.wildstacker.api.objects.StackedEntity;
import com.bgsoftware.wildstacker.hooks.listeners.IEntityDeathListener;
import com.bgsoftware.wildstacker.nms.entity.IEntityWrapper;
import com.bgsoftware.wildstacker.objects.WStackedEntity;
import com.bgsoftware.wildstacker.utils.GeneralUtils;
import com.bgsoftware.wildstacker.utils.ServerVersion;
import com.bgsoftware.wildstacker.utils.entity.EntityDamageData;
import com.bgsoftware.wildstacker.utils.entity.EntityUtils;
import com.bgsoftware.wildstacker.utils.events.HandlerListWrapper;
import com.bgsoftware.wildstacker.utils.items.ItemUtils;
import com.bgsoftware.wildstacker.utils.legacy.EntityTypes;
import com.bgsoftware.wildstacker.utils.legacy.Materials;
import com.bgsoftware.wildstacker.utils.pair.Pair;
import com.bgsoftware.wildstacker.utils.statistics.StatisticsUtils;
import com.bgsoftware.wildstacker.utils.threads.Executor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Slime;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Zombie;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

public final class DeathSimulation {

    private static final ReflectField<HandlerList> EVENT_DAMAGE_HANDLER_LIST = initializeEntityDamageHandlerListField();

    private static final WildStackerPlugin plugin = WildStackerPlugin.getPlugin();

    @Nullable
    private static final PotionEffectType BAD_OMEN = PotionEffectType.getByName("BAD_OMEN");
    @Nullable
    private static final PotionEffectType OOZING = PotionEffectType.getByName("OOZING");
    @Nullable
    private static final EntityType WITHER_SKULL_TYPE = EntityUtils.getEntityTypeSafe("WITHER_SKULL");

    // Effects other than Oozing are triggered for each death separately, as their outcome cannot be stacked.
    // Stacks can be much larger than what vanilla can kill at once in one spot, therefore we limit the amount
    // of deaths these effects are triggered for. 24 is the default max entity cramming of vanilla.
    private static final int MAX_DEATH_EFFECTS_AMOUNT = 24;
    // Oozing spawns 2 slimes of size 2 for each death.
    private static final int OOZING_SLIMES_PER_DEATH = 2;
    private static final int OOZING_SLIME_SIZE = 2;

    private static boolean sweepingEdgeHandled = false;

    private DeathSimulation() {
    }

    public static void injectEntityDamageHandlerList() {
        // Changes HandlerList of EntityDamageEvent to only include WildStacker's listener.
        HandlerList original = EntityDamageEvent.getHandlerList();
        HandlerListWrapper newHandlerList = new HandlerListWrapper(original);
        EVENT_DAMAGE_HANDLER_LIST.set(null, newHandlerList);
    }

    public static EntityDamageData simulateDeath(StackedEntity stackedEntity, EntityDamageEvent damageEvent,
                                                 @Nullable Entity directKiller, @Nullable Entity sourceKiller,
                                                 boolean fromDeathEvent) {
        if (!plugin.getSettings().entitiesStackingEnabled && stackedEntity.getStackAmount() <= 1)
            return new EntityDamageData(false, Collections.emptyMap());

        // We change WITHER_SKULL to the actual WITHER that shoot the skull
        if (directKiller != null && directKiller.getType() == WITHER_SKULL_TYPE)
            directKiller = sourceKiller;

        boolean isSourceKillerPlayer = sourceKiller instanceof Player;

        LivingEntity livingEntity = stackedEntity.getLivingEntity();

        if (damageEvent.getCause() != EntityDamageEvent.DamageCause.VOID &&
                plugin.getNMSEntities().handleTotemOfUndying(livingEntity)) {
            return new EntityDamageData(true, Collections.emptyMap());
        }

        if (stackedEntity.hasFlag(EntityFlag.ATTACKED_ENTITY))
            return new EntityDamageData(true, Collections.emptyMap());

        Pair<Integer, Double> spreadDamageResult = checkForSpreadDamage(stackedEntity,
                stackedEntity.isInstantKill(damageEvent.getCause()), damageEvent.getFinalDamage());

        int entitiesToKill = spreadDamageResult.getKey();
        double damageToNextStack = spreadDamageResult.getValue();

        EntityDamageData result = new EntityDamageData(false, 0);

        //Villager was killed by a zombie - should be turned into a zombie villager.
        if (checkForZombieVillager(stackedEntity, directKiller))
            return result;

        if (isSourceKillerPlayer && handleFastKill(livingEntity, (Player) sourceKiller))
            result.setCancelled(true);

        int originalAmount = stackedEntity.getStackAmount();
        boolean spawnCorpse = ((WStackedEntity) stackedEntity).isSpawnCorpse();

        if (stackedEntity.runUnstack(entitiesToKill, isSourceKillerPlayer ? sourceKiller : directKiller) != UnstackResult.SUCCESS)
            return result;

        int unstackAmount = originalAmount - stackedEntity.getStackAmount();

        stackedEntity.setFlag(EntityFlag.ATTACKED_ENTITY, true);

        handleDeathEffects(stackedEntity, unstackAmount, spawnCorpse);

        int fireTicks;
        int lootBonusLevel;

        if (!isSourceKillerPlayer) {
            fireTicks = livingEntity.getFireTicks();
            lootBonusLevel = 0;
        } else {
            ItemStack killerTool = ((Player) sourceKiller).getItemInHand();
            boolean isKillerToolEmpty = killerTool == null || killerTool.getType() == Material.AIR;

            if (isKillerToolEmpty) {
                fireTicks = livingEntity.getFireTicks();
                lootBonusLevel = 0;
            } else {
                int fireAspectLevel = killerTool.getEnchantmentLevel(Enchantment.FIRE_ASPECT);
                fireTicks = fireAspectLevel > 0 ? fireAspectLevel * 4 : livingEntity.getFireTicks();

                lootBonusLevel = killerTool.getEnchantmentLevel(Enchantment.LOOT_BONUS_MOBS);

                // Handle sweeping edge enchantment
                if (!sweepingEdgeHandled && result.isCancelled()) {
                    try {
                        sweepingEdgeHandled = true;
                        plugin.getNMSEntities().handleSweepingEdge((Player) sourceKiller,
                                killerTool, stackedEntity.getLivingEntity(), damageEvent.getDamage());
                    } finally {
                        sweepingEdgeHandled = false;
                    }
                }

                //Decrease durability when next-stack-knockback is false
                if (result.isCancelled() && ((Player) sourceKiller).getGameMode() != GameMode.CREATIVE &&
                        !plugin.getNMSAdapter().isUnbreakable(killerTool))
                    reduceKillerToolDurability(killerTool, (Player) sourceKiller);
            }

            EntityUtils.setKiller(livingEntity, (Player) sourceKiller);

            giveStatisticsToKiller(directKiller, (Player) sourceKiller, unstackAmount, stackedEntity);
        }

        if (plugin.getSettings().keepFireEnabled && livingEntity.getFireTicks() > 0)
            livingEntity.setFireTicks(160);

        // We want to cache the killer of the entity.
        // The source killer is resolved here on the main thread and cached as well, so the async
        // drop calculation doesn't have to re-derive it (which triggers NMS lookups such as
        // Projectile#getShooter that are illegal off the main thread).
        if (sourceKiller != null) {
            stackedEntity.setFlag(EntityFlag.CACHED_KILLER, directKiller);
            stackedEntity.setFlag(EntityFlag.CACHED_SOURCE_KILLER, sourceKiller);
        }

        Location dropLocation = livingEntity.getLocation().add(0, 0.5, 0);

        int unstackAmountExp = plugin.getSettings().multiplyExp ? unstackAmount : 1;

        // Checked before the drops are calculated, as the captain's banner is cleared with them.
        boolean isRaidCaptain = EntityTypes.fromEntity(livingEntity).isRaider() && plugin.getNMSEntities().isRaidCaptain(livingEntity);

        Executor.async(() -> {
            livingEntity.setFireTicks(fireTicks);

            List<ItemStack> drops = stackedEntity.getDrops(lootBonusLevel, plugin.getSettings().multiplyDrops ? unstackAmount : 1);
            int asyncXpResult = stackedEntity.getExp(unstackAmountExp, 0);

            Executor.sync(() -> {
                // We want to remove the cache of the killer
                stackedEntity.removeFlag(EntityFlag.CACHED_KILLER);
                stackedEntity.removeFlag(EntityFlag.CACHED_SOURCE_KILLER);

                IEntityWrapper nmsEntity = plugin.getNMSEntities().wrapEntity(livingEntity);

                ((WStackedEntity) stackedEntity).setDeadFlag(true);

                // Setting the stack amount of the entity to the unstack amount.
                int realStackAmount = stackedEntity.getStackAmount();
                stackedEntity.setStackAmount(unstackAmount, false);

                plugin.getProviders().notifyEntityDeathListeners(stackedEntity,
                        IEntityDeathListener.Type.BEFORE_DEATH_EVENT);

                int droppedExp = asyncXpResult >= 0 ? asyncXpResult : stackedEntity.getExp(unstackAmountExp, 0);

                // We fire the entity_die game event
                plugin.getNMSEntities().sendEntityDieEvent(livingEntity, unstackAmountExp);

                List<ItemStack> finalDrops;
                int finalExp;

                if (!fromDeathEvent) {
                    EntityDeathEvent entityDeathEvent = plugin.getNMSEntities().createDeathEvent(
                            livingEntity, new LinkedList<>(drops), droppedExp, damageEvent);

                    try {
                        nmsEntity.setHealth(0f, true);
                        Bukkit.getPluginManager().callEvent(entityDeathEvent);
                    } finally {
                        nmsEntity.setHealth(1f, true);
                    }

                    finalDrops = entityDeathEvent.getDrops();
                    finalExp = entityDeathEvent.getDroppedExp();
                } else {
                    finalDrops = drops;
                    Integer expToDropFlag = stackedEntity.getAndRemoveFlag(EntityFlag.EXP_TO_DROP);
                    finalExp = expToDropFlag == null ? 0 : expToDropFlag;
                }

                // Restore all values
                nmsEntity.setRemoved(false);
                nmsEntity.setDead(false);

                // Restore health.
                if (realStackAmount > 0) {
                    nmsEntity.setHealth((float) (livingEntity.getMaxHealth() - damageToNextStack), false);
                } else {
                    // We want to set the health to 0 but update it.
                    nmsEntity.setHealth(0f, false);
                }

                // If setting this to ender dragons, the death animation doesn't happen for an unknown reason.
                // Cannot revert to original death event neither. This fixes death animations for all versions.
                if (livingEntity.getType() != EntityType.ENDER_DRAGON)
                    livingEntity.setLastDamageCause(null);

                plugin.getProviders().notifyEntityDeathListeners(stackedEntity,
                        IEntityDeathListener.Type.AFTER_DEATH_EVENT);

                finalDrops.removeIf(itemStack -> itemStack == null || itemStack.getType() == Material.AIR);

                // Multiply items that weren't added in the first place
                // We should call this only when the event was called - aka finalDrops != drops.
                if (plugin.getSettings().multiplyDrops && finalDrops != drops) {
                    subtract(drops, finalDrops).forEach(itemStack -> itemStack.setAmount(itemStack.getAmount() * unstackAmount));
                }

                finalDrops.forEach(itemStack -> ItemUtils.dropItem(itemStack, dropLocation));

                // The drops of a death that was not simulated were captured from the server, which clears the
                // equipment it dropped only when the entity itself dies. The entity survives, so the equipment
                // that was dropped with the captured drops is cleared (see EntityUtils#removeKeptEquipment).
                if (fromDeathEvent && realStackAmount > 0)
                    EntityUtils.clearEquipment(livingEntity);

                if (finalExp > 0) {
                    if (GeneralUtils.contains(plugin.getSettings().entitiesAutoExpPickup, stackedEntity) && livingEntity.getKiller() != null) {
                        EntityUtils.giveExp(livingEntity.getKiller(), finalExp);
                        if (plugin.getSettings().entitiesExpPickupSound != null)
                            livingEntity.getKiller().playSound(livingEntity.getLocation(),
                                    plugin.getSettings().entitiesExpPickupSound, 0.1F, 0.1F);
                    } else {
                        EntityUtils.spawnExp(livingEntity.getLocation(), finalExp);
                    }
                }

                if (isSourceKillerPlayer)
                    attemptJoinRaid((Player) sourceKiller, livingEntity, isRaidCaptain);

                // The captain was killed, the rest of the stack are not captains. Otherwise, the entity becomes
                // a captain again when it picks up its dropped banner.
                if (isRaidCaptain && realStackAmount > 0)
                    ((org.bukkit.entity.Raider) livingEntity).setPatrolLeader(false);

                ((WStackedEntity) stackedEntity).setDeadFlag(false);

                stackedEntity.removeFlag(EntityFlag.ATTACKED_ENTITY);

                // Restore stacked entity amount
                stackedEntity.setStackAmount(realStackAmount, false);
            });
        });

        return result;
    }

    private static Pair<Integer, Double> checkForSpreadDamage(StackedEntity stackedEntity,
                                                              boolean instantKill, double finalDamage) {
        int entitiesToKill;
        double damageToNextStack;

        if (plugin.getSettings().spreadDamage && !instantKill) {
            double entityHealth = stackedEntity.getHealth();
            double entityMaxHealth = stackedEntity.getLivingEntity().getMaxHealth();

            double leftDamage = Math.max(0, finalDamage - entityHealth);

            entitiesToKill = Math.min(stackedEntity.getStackAmount(), 1 + (int) (leftDamage / entityMaxHealth));
            damageToNextStack = leftDamage % entityMaxHealth;
        } else {
            entitiesToKill = Math.min(stackedEntity.getStackAmount(),
                    instantKill ? stackedEntity.getStackAmount() : stackedEntity.getDefaultUnstack());
            damageToNextStack = 0;
        }

        return new Pair<>(entitiesToKill, damageToNextStack);
    }

    private static void handleDeathEffects(StackedEntity stackedEntity, int unstackAmount, boolean spawnCorpse) {
        // Effects such as Oozing are triggered by the server only when an entity is actually killed.
        // This happens once at most for each death: for the corpse, or for the entity itself when the entire
        // stack was killed. We trigger the effects for the rest of the entities that were unstacked.
        boolean isStackKilled = stackedEntity.getStackAmount() <= 0;
        boolean hasCorpse = spawnCorpse && !isStackKilled && plugin.getSettings().spawnCorpses;
        boolean hasKilledEntity = hasCorpse || (spawnCorpse && isStackKilled);

        int deathsAmount = hasKilledEntity ? unstackAmount - 1 : unstackAmount;

        if (deathsAmount <= 0)
            return;

        LivingEntity livingEntity = stackedEntity.getLivingEntity();
        Location deathLocation = livingEntity.getLocation();
        boolean hasOozing = OOZING != null && livingEntity.hasPotionEffect(OOZING);

        Executor.sync(() -> {
            // We do not spawn anything into a chunk that was unloaded in the meantime.
            if (!deathLocation.getWorld().isChunkLoaded(deathLocation.getBlockX() >> 4, deathLocation.getBlockZ() >> 4))
                return;

            if (hasOozing) {
                spawnOozingSlimes(deathLocation, (int) Math.min(Integer.MAX_VALUE,
                        (long) deathsAmount * OOZING_SLIMES_PER_DEATH));
            }

            plugin.getNMSEntities().handleDeathEffects(livingEntity, Math.min(deathsAmount, MAX_DEATH_EFFECTS_AMOUNT));
        }, 20L);
    }

    private static void spawnOozingSlimes(Location deathLocation, int slimesAmount) {
        // Instead of spawning a slime for each death, the slimes are spawned as a stacked slime.
        // It is spawned the same way vanilla does: half a block above where the entities died, facing a random direction.
        Location location = deathLocation.clone().add(0, 0.5, 0);
        location.setYaw(ThreadLocalRandom.current().nextFloat() * 360F);
        location.setPitch(0F);

        // The size is set after the slime is spawned, as spawning it randomizes its size.
        Slime slime = plugin.getSystemManager().spawnEntityWithoutStacking(location, Slime.class,
                SpawnCause.POTION_EFFECT, null, entity -> ((Slime) entity).setSize(OOZING_SLIME_SIZE));

        // The spawn of the slime was cancelled.
        if (slime == null || !slime.isValid())
            return;

        StackedEntity stackedSlime = WStackedEntity.of(slime);

        // Slimes that cannot be stacked are spawned one by one.
        int stackLimit = stackedSlime.isCached() ? stackedSlime.getStackLimit() : 1;

        int slimesLeft = slimesAmount;
        while (slimesLeft > stackLimit) {
            stackedSlime.spawnDuplicate(stackLimit, SpawnCause.POTION_EFFECT);
            slimesLeft -= stackLimit;
        }

        stackedSlime.setStackAmount(slimesLeft, true);
        stackedSlime.updateNerfed();
        Executor.sync(() -> stackedSlime.runStackAsync(null), 1L);
    }

    private static boolean handleFastKill(LivingEntity livingEntity, Player damager) {
        if (plugin.getSettings().entitiesFastKill) {

            if (damager != null) {
                // We make sure the entity has no damage ticks, so it can always be hit.
                livingEntity.setMaximumNoDamageTicks(0);
            }

            // We make sure the entity doesn't get any knockback by setting the velocity to 0.
            Executor.sync(() -> livingEntity.setVelocity(new Vector()), 1L);

            return true;
        }

        return false;
    }

    private static boolean checkForZombieVillager(StackedEntity stackedEntity, Entity entityDamager) {
        LivingEntity livingEntity = stackedEntity.getLivingEntity();

        if (livingEntity.getType() != EntityType.VILLAGER || !(entityDamager instanceof Zombie))
            return false;

        double infectionChance = plugin.getNMSWorld().getVillagerInfectionChance(livingEntity.getWorld());

        if (infectionChance == -1.0D) {
            switch (livingEntity.getWorld().getDifficulty()) {
                case NORMAL:
                    infectionChance = 50.0D;
                    break;
                case HARD:
                    infectionChance = 100.0D;
                    break;
                default:
                    return false;
            }
        }

        if (!(ThreadLocalRandom.current().nextDouble() * 100.0D < infectionChance))
            return false;

        Zombie zombieVillager = plugin.getNMSEntities().spawnZombieVillager((Villager) livingEntity);

        if (zombieVillager == null)
            return false;

        Optional.ofNullable(livingEntity.getVehicle()).ifPresent(vehicle ->
                plugin.getNMSEntities().enterVehicle(vehicle, zombieVillager));

        StackedEntity stackedZombie = WStackedEntity.of(zombieVillager);

        stackedEntity.setSpawnCorpse(false);
        if (StackSplit.VILLAGER_INFECTION.isEnabled()) {
            if (stackedEntity.runUnstack(1, entityDamager) == UnstackResult.SUCCESS) {
                IEntityWrapper nmsEntity = plugin.getNMSEntities().wrapEntity(livingEntity);
                nmsEntity.setHealth((float) livingEntity.getMaxHealth(), false);
                stackedEntity.updateName();
            }
        } else {
            stackedZombie.setStackAmount(stackedEntity.getStackAmount(), true);
            stackedEntity.remove();
        }

        if (!stackedEntity.hasNameTag())
            stackedZombie.removeFlag(EntityFlag.NAME_TAG);

        stackedZombie.updateName();
        stackedZombie.runStackAsync(null);

        return true;
    }

    private static void giveStatisticsToKiller(Entity directKiller, Player sourceKiller, int unstackAmount, StackedEntity stackedEntity) {
        EntityType victimType = stackedEntity.getType();

        try {
            StatisticsUtils.incrementStatistic(sourceKiller, Statistic.MOB_KILLS, unstackAmount);
            StatisticsUtils.incrementStatistic(sourceKiller, Statistic.KILL_ENTITY, victimType, unstackAmount);
        } catch (IllegalArgumentException ignored) {
        }

        plugin.getNMSEntities().awardKillScore(sourceKiller, stackedEntity.getLivingEntity(), directKiller);
        plugin.getNMSEntities().awardKilledByArrow(sourceKiller, stackedEntity.getLivingEntity(), directKiller);
    }

    private static void reduceKillerToolDurability(ItemStack damagerTool, Player killer) {
        int damage = Materials.isSword(damagerTool.getType()) ? 1 : Materials.isTool(damagerTool.getType()) ? 2 : 0;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (damage > 0) {
            int unbreakingLevel = damagerTool.getEnchantmentLevel(Enchantment.DURABILITY);
            int damageDecrease = 0;

            for (int i = 0; unbreakingLevel > 0 && i < damage; i++) {
                if (random.nextInt(unbreakingLevel + 1) > 0)
                    damageDecrease++;
            }

            damage -= damageDecrease;

            if (damage > 0) {
                if (damagerTool.getDurability() + damage > damagerTool.getType().getMaxDurability())
                    killer.setItemInHand(new ItemStack(Material.AIR));
                else
                    damagerTool.setDurability((short) (damagerTool.getDurability() + damage));
            }
        }
    }

    private static void attemptJoinRaid(Player killer, LivingEntity livingEntity, boolean isRaidCaptain) {
        if (killer == null || !EntityTypes.fromEntity(livingEntity).isRaider())
            return;

        org.bukkit.entity.Raider raider = (org.bukkit.entity.Raider) livingEntity;

        if (isRaidCaptain && ServerVersion.isLessThan(ServerVersion.v1_21)) {
            killer.addPotionEffect(new PotionEffect(
                    BAD_OMEN,
                    120000,
                    EntityUtils.getBadOmenAmplifier(killer),
                    false
            ));
        }

        plugin.getNMSWorld().attemptJoinRaid(killer, raider);
    }

    private static List<ItemStack> subtract(List<ItemStack> list1, List<ItemStack> list2) {
        List<ItemStack> toReturn = new ArrayList<>(list2);
        toReturn.removeAll(list1);
        return toReturn;
    }

    private static ReflectField<HandlerList> initializeEntityDamageHandlerListField() {
        ReflectField<HandlerList> field = new ReflectField<>(
                EntityDamageEvent.class, HandlerList.class, "handlers");

        if (!field.isValid()) {
            field = new ReflectField<>(
                    EntityDamageEvent.class, HandlerList.class, "HANDLER_LIST");
        }

        return field.removeFinal();
    }

}
