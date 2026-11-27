package com.bgsoftware.wildstacker.nms;

import com.bgsoftware.wildstacker.api.enums.SpawnCause;
import com.bgsoftware.wildstacker.api.enums.StackCheckResult;
import com.bgsoftware.wildstacker.api.objects.StackedItem;
import com.bgsoftware.wildstacker.nms.entity.IEntityWrapper;
import com.bgsoftware.wildstacker.utils.legacy.EntityTypes;
import org.bukkit.Location;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.MushroomCow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vehicle;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

public interface NMSEntities {

    @Nullable
    <T extends Entity> T createEntity(Location location, Class<T> type, SpawnCause spawnCause,
                                      Predicate<Entity> beforeSpawnConsumer, Consumer<Entity> afterSpawnConsumer);

    StackedItem createItem(Location location, ItemStack itemStack, SpawnCause spawnCause, Consumer<StackedItem> itemConsumer);

    ExperienceOrb spawnExpOrb(Location location, SpawnCause spawnCause, int value);

    Zombie spawnZombieVillager(Villager villager);

    void setInLove(Animals entity, Player breeder, boolean inLove);

    boolean isInLove(Animals entity);

    boolean isAnimalFood(Animals animal, ItemStack itemStack);

    int getEntityExp(LivingEntity livingEntity);

    boolean canDropExp(LivingEntity livingEntity);

    void updateLastDamageTime(LivingEntity livingEntity);

    void setHealthDirectly(LivingEntity livingEntity, double health, boolean preventUpdate);

    int getEggLayTime(Chicken chicken);

    void setNerfedEntity(LivingEntity livingEntity, boolean nerfed);

    void setKiller(LivingEntity livingEntity, Player killer);

    String getEndermanCarried(Enderman enderman);

    byte getMooshroomType(MushroomCow mushroomCow);

    boolean doesStriderHaveSaddle(Entity strider);

    void removeStriderSaddle(Entity strider);

    default Optional<ItemStack> getBodyItem(Entity entity) {
        // Implemented only in 1.21.6+ for Happy Ghasts
        return Optional.empty();
    }

    default void setBodyItem(Entity entity, @Nullable ItemStack itemStack) {
        // Implemented only in 1.21.6+ for Happy Ghasts
    }

    // Whether the raider is a captain the way vanilla checks it: a patrol leader that wears the ominous banner.
    default boolean isRaidCaptain(LivingEntity raider) {
        // Implemented only in versions that have raiders
        return ((org.bukkit.entity.Raider) raider).isPatrolLeader();
    }

    void setTurtleEgg(Entity turtle);

    Location getTurtleHome(Entity turtle);

    boolean handleTotemOfUndying(LivingEntity livingEntity);

    void sendEntityDieEvent(LivingEntity livingEntity, int unstackAmount);

    default void handleDeathEffects(LivingEntity livingEntity, int deathsAmount) {
        // Implemented only in 1.20.5+, where effects that are triggered by the death of entities were added
    }

    boolean callEntityBreedEvent(LivingEntity child, LivingEntity mother, LivingEntity father,
                                 @Nullable LivingEntity breeder, @Nullable ItemStack bredWith, int experience);

    StackCheckResult areSimilar(EntityTypes entityType, LivingEntity en1, LivingEntity en2);

    default boolean isHeartBoundCreaking(LivingEntity livingEntity) {
        // Implemented only in 1.21.4+, where creakings are bound to creaking hearts
        return false;
    }

    default void unlinkCreakingHeart(LivingEntity livingEntity) {
        // Implemented only in 1.21.4+, where creakings are bound to creaking hearts
    }

    boolean checkEntityAttributes(Entity entity, Map<String, Object> attributes);

    void awardKillScore(Player damangerPlayer, Entity bukkitDamaged, Entity damagerEntity);

    void awardKilledByArrow(Player damagerPlayer, Entity bukkitDamaged, Entity damagerEntity);

    void playDeathSound(LivingEntity entity);

    void playSpawnEffect(LivingEntity livingEntity);

    boolean handleItemPickup(LivingEntity livingEntity, StackedItem stackedItem, int remaining);

    void handleSweepingEdge(Player attacker, ItemStack usedItem, LivingEntity target, double damage);

    void giveExp(Player player, int amount);

    void enterVehicle(Entity vehicle, Entity entity);

    int getPassengersCount(Vehicle vehicle);

    String getCustomName(Entity entity);

    default String getCustomName(Entity entity, boolean withColors) {
        return getCustomName(entity);
    }

    void setCustomName(Entity entity, String name);

    boolean isCustomNameVisible(Entity entity);

    void setCustomNameVisible(Entity entity, boolean visible);

    boolean isDroppedItem(Item item);

    IEntityWrapper wrapEntity(LivingEntity livingEntity);

    @Nullable
    default SpawnCause getEntitySpawnCause(LivingEntity livingEntity) {
        return null;
    }

    default EntityDeathEvent createDeathEvent(LivingEntity livingEntity, List<ItemStack> drops, int droppedExp,
                                              EntityDamageEvent lastDamage) {
        return new EntityDeathEvent(livingEntity, drops, droppedExp);
    }

}
