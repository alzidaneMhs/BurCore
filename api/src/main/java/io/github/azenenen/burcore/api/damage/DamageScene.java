package io.github.azenenen.burcore.api.damage;

import java.util.Optional;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus;

/**
 * The creatures and items of a hit. They belong to the running server: main thread only, do not change them, and do
 * not keep them after the method returns.
 */
@ApiStatus.NonExtendable
public interface DamageScene {

    /** Who caused the damage, also with a projectile. Empty if nobody did. */
    Optional<Entity> attacker();

    LivingEntity victim();

    DamageSource source();

    /**
     * What the attacker hit with: the item in the main hand for blows, sweeps and hits by creatures, and the item that
     * shot it for arrows. Empty for bare hands and all other damage, also if a plugin deals melee damage in the name of a
     * player, because what they hold at that moment did not hit anybody.
     */
    Optional<ItemStack> weapon();
}
