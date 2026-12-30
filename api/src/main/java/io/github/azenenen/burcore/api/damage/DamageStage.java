package io.github.azenenen.burcore.api.damage;

/** When a contributor has its turn in a calculation. The stages run in the order they are written here. */
public enum DamageStage {

    /** Weapons and other items, for example from Akashic. */
    WEAPON,

    /** Enchantments, for example from BurEnchant. */
    ENCHANTMENT,

    /** What a player is or has learned, for example a Path of BurPath. Also what protects the player who is hit. */
    PLAYER,

    /** Resistance and vulnerability of special creatures, for example bosses. */
    TARGET
}
