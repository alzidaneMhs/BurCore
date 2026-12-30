package io.github.azenenen.burcore.internal;

import io.github.azenenen.burcore.api.damage.DamageScene;
import java.util.Optional;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;

/** A hit while it happens. */
record HitScene(LivingEntity victim, DamageSource source, DamageCause cause, boolean swing)
        implements DamageScene {

    @Override
    public Optional<Entity> attacker() {
        return Optional.ofNullable(source.getCausingEntity());
    }

    @Override
    public Optional<ItemStack> weapon() {
        return Optional.ofNullable(item()).filter(item -> !item.isEmpty());
    }

    private ItemStack item() {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Trident trident) {
            return trident.getItemStack();
        }
        if (direct instanceof AbstractArrow arrow) {
            return arrow.getWeapon();
        }
        boolean byHand = cause == DamageCause.ENTITY_SWEEP_ATTACK
                || cause == DamageCause.ENTITY_ATTACK && (swing || !(direct instanceof Player));
        if (byHand && direct instanceof LivingEntity attacker) {
            EntityEquipment equipment = attacker.getEquipment();
            return equipment == null ? null : equipment.getItemInMainHand();
        }
        return null;
    }
}
