package com.bgsoftware.wildstacker.loot;

import com.bgsoftware.wildstacker.api.loot.LootEntityAttributes;
import com.bgsoftware.wildstacker.loot.entity.LivingLootEntityAttributes;
import com.bgsoftware.wildstacker.utils.Random;
import com.bgsoftware.wildstacker.utils.threads.Executor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.function.Predicate;

public class LootPair extends FilteredLoot {

    private final List<LootItem> lootItems = new LinkedList<>();
    private final List<LootCommand> lootCommands = new LinkedList<>();
    private final double chance, lootingChance;
    private final boolean captainOnly;

    public LootPair(List<LootItem> lootItems, List<LootCommand> lootCommands, double chance,
                    double lootingChance, boolean captainOnly, List<Predicate<LootEntityAttributes>> entityFilters,
                    List<Predicate<LootEntityAttributes>> killerFilters,
                    List<Predicate<LootEntityAttributes>> vehicleFilters) {
        super(entityFilters, killerFilters, vehicleFilters);
        this.lootItems.addAll(lootItems);
        this.lootCommands.addAll(lootCommands);
        this.chance = chance;
        this.lootingChance = lootingChance;
        this.captainOnly = captainOnly;
    }

    public List<ItemStack> getItems(LootEntityAttributes lootEntityAttributes, int amountOfPairs, int lootBonusLevel) {
        List<ItemStack> items = new LinkedList<>();

        LootEntityAttributes directKillerEntityData = lootEntityAttributes.getKiller();
        LootEntityAttributes sourceKillerEntityData = LivingLootEntityAttributes.getSourceKiller(lootEntityAttributes);

        for (LootItem lootItem : lootItems) {
            if ((!lootItem.checkKiller(directKillerEntityData) && !lootItem.checkKiller(sourceKillerEntityData)) ||
                    !lootItem.checkEntity(lootEntityAttributes))
                continue;

            double itemChance = lootItem.getChance(lootBonusLevel, lootingChance);
            int amountOfItems = itemChance >= 100 ? (int) (itemChance * amountOfPairs / 100) :
                    Random.nextChance(itemChance, amountOfPairs);

            ItemStack itemStack = lootItem.getItemStack(lootEntityAttributes, amountOfItems, lootBonusLevel);

            if (itemStack != null)
                items.add(itemStack);
        }

        return items;
    }

    public void executeCommands(Player player, int amountOfPairs, int lootBonusLevel) {
        List<String> commands = new ArrayList<>();

        for (LootCommand lootCommand : lootCommands) {
            if (!lootCommand.getRequiredPermission().isEmpty() && !player.hasPermission(lootCommand.getRequiredPermission()))
                continue;

            double commandChance = lootCommand.getChance(lootBonusLevel, lootingChance);
            int amountOfCommands = commandChance >= 100 ? (int) (commandChance * amountOfPairs / 100) :
                    Random.nextChance(commandChance, amountOfPairs);

            commands.addAll(lootCommand.getCommands(player, amountOfCommands));
        }

        Executor.sync(() -> commands.forEach(command -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command)));
    }

    public double getChance() {
        return chance;
    }

    // Pairs of raid captains. Only the entity itself can be the captain, not the rest of its stack.
    public boolean isCaptainOnly() {
        return captainOnly;
    }

    @Override
    public String toString() {
        return "LootPair{items=" + lootItems + "}";
    }

}
