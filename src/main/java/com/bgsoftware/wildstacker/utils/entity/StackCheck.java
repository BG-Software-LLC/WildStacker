package com.bgsoftware.wildstacker.utils.entity;

import com.bgsoftware.wildstacker.utils.legacy.EntityTypes;

public enum StackCheck {

    /**
     * Custom stack checks.
     */
    SPAWN_REASON(),
    NERFED(),
    NAME_TAG(),
    UPGRADE(),

    /**
     * Vanilla stack checks.
     */
    AGE(),
    ANIMAL_OWNER(),
    AXOLOTL_TYPE(EntityTypes.AXOLOTL),
    AXOLOTL_PLAYING_DEAD(EntityTypes.AXOLOTL),
    BAT_AWAKE(EntityTypes.BAT),
    CAN_BREED(),
    CAT_COLLAR_COLOR(EntityTypes.CAT),
    CAT_TYPE(EntityTypes.CAT),
    CHICKEN_TYPE(EntityTypes.CHICKEN),
    COW_TYPE(EntityTypes.COW),
    COPPER_GOLEM_WEATHER_STATE(EntityTypes.COPPER_GOLEM),
    CREAKING_HEART(EntityTypes.CREAKING),
    CREEPER_CHARGED(EntityTypes.CREEPER),
    ENDERMAN_CARRIED_BLOCK(EntityTypes.ENDERMAN),
    EXACT_AGE(),
    FROG_TOUNGE_TARGET(EntityTypes.FROG),
    FROG_TYPE(EntityTypes.FROG),
    GLOW_SQUID_DARK_TICKS(EntityTypes.GLOW_SQUID),
    GOAT_SCREAMING(EntityTypes.GOAT),
    GUARDIAN_ELDER(EntityTypes.ELDER_GUARDIAN),
    HAPPY_GHAST_SADDLE(EntityTypes.HAPPY_GHAST),
    HORSE_CARRYING_CHEST(EntityTypes.HORSE, EntityTypes.SKELETON_HORSE, EntityTypes.ZOMBIE_HORSE, EntityTypes.DONKEY, EntityTypes.MULE),
    HORSE_COLOR(EntityTypes.HORSE, EntityTypes.SKELETON_HORSE, EntityTypes.ZOMBIE_HORSE, EntityTypes.DONKEY, EntityTypes.MULE),
    HORSE_JUMP(EntityTypes.HORSE, EntityTypes.SKELETON_HORSE, EntityTypes.ZOMBIE_HORSE, EntityTypes.DONKEY, EntityTypes.MULE),
    HORSE_MAX_TAME_PROGRESS(EntityTypes.HORSE, EntityTypes.SKELETON_HORSE, EntityTypes.ZOMBIE_HORSE, EntityTypes.DONKEY, EntityTypes.MULE),
    HORSE_STYLE(EntityTypes.HORSE, EntityTypes.SKELETON_HORSE, EntityTypes.ZOMBIE_HORSE, EntityTypes.DONKEY, EntityTypes.MULE),
    HORSE_TAME_PROGRESS(EntityTypes.HORSE, EntityTypes.SKELETON_HORSE, EntityTypes.ZOMBIE_HORSE, EntityTypes.DONKEY, EntityTypes.MULE),
    HORSE_TYPE(EntityTypes.HORSE, EntityTypes.SKELETON_HORSE, EntityTypes.ZOMBIE_HORSE, EntityTypes.DONKEY, EntityTypes.MULE),
    IS_IN_LOVE(),
    IS_TAMED(),
    LLAMA_COLOR(EntityTypes.LLAMA),
    LLAMA_STRENGTH(EntityTypes.LLAMA),
    MOOSHROOM_TYPE(EntityTypes.MOOSHROOM),
    OCELOT_TYPE(EntityTypes.OCELOT),
    PARROT_TYPE(EntityTypes.PARROT),
    PHANTOM_SIZE(EntityTypes.PHANTOM),
    PIG_SADDLE(EntityTypes.PIG),
    PIG_TYPE(EntityTypes.PIG),
    PUFFERFISH_STATE(EntityTypes.PUFFERFISH),
    RABBIT_TYPE(EntityTypes.RABBIT),
    SALMON_SIZE(EntityTypes.SALMON),
    SHEEP_COLOR(EntityTypes.SHEEP),
    SHEEP_SHEARED(EntityTypes.SHEEP),
    SKELETON_TYPE(EntityTypes.SKELETON, EntityTypes.WITHER_SKELETON),
    SLIME_SIZE(EntityTypes.SLIME, EntityTypes.MAGMA_CUBE),
    SULFUR_CUBE_BLOCK(EntityTypes.SULFUR_CUBE),
    TROPICALFISH_BODY_COLOR(EntityTypes.TROPICAL_FISH),
    TROPICALFISH_TYPE(EntityTypes.TROPICAL_FISH),
    TROPICALFISH_TYPE_COLOR(EntityTypes.TROPICAL_FISH),
    VILLAGER_PROFESSION(EntityTypes.VILLAGER, EntityTypes.ZOMBIE_VILLAGER),
    WOLF_ANGRY(EntityTypes.WOLF),
    WOLF_COLLAR_COLOR(EntityTypes.WOLF),
    WOLF_TYPE(EntityTypes.WOLF),
    ZOMBIE_BABY(EntityTypes.ZOMBIE, EntityTypes.ZOMBIE_VILLAGER),
    ZOMBIE_PIGMAN_ANGRY(EntityTypes.ZOMBIE_PIGMAN),
    ZOMBIE_NAUTILUS_TYPE(EntityTypes.ZOMBIE_NAUTILUS);

    private final boolean[] allowedTypes = new boolean[EntityTypes.values().length];
    private boolean enabled;

    StackCheck(EntityTypes... allowedTypes) {
        this.enabled = false;
        for (EntityTypes allowedType : allowedTypes)
            this.allowedTypes[allowedType.ordinal()] = true;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isTypeAllowed(EntityTypes entityType) {
        return allowedTypes[entityType.ordinal()];
    }

}
