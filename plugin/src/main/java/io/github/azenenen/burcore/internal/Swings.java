package io.github.azenenen.burcore.internal;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.UUID;
import org.bukkit.Server;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

/**
 * Tells blows that players really strike from damage that plugins deal in their name. Bukkit's event is the same for both,
 * but only a real blow is announced by {@link PrePlayerAttackEntityEvent} right before.
 */
final class Swings implements Listener {

    private record Announced(UUID player, UUID victim, int tick) {
    }

    private final Server server;
    private Announced announced;
    private EntityDamageEvent swing;

    Swings(Server server) {
        this.server = server;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        // If there will be no attack, Paper has already cancelled the event.
        announced = new Announced(event.getPlayer().getUniqueId(), event.getAttacked().getUniqueId(),
                server.getCurrentTick());
    }

    /**
     * Before every other plugin, because what they do about the blow can hurt the same victim again before BurCore
     * calculates the blow itself.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (announced != null && event.getCause() == DamageCause.ENTITY_ATTACK
                && announced.equals(new Announced(event.getDamager().getUniqueId(), event.getEntity().getUniqueId(),
                        server.getCurrentTick()))) {
            announced = null;
            swing = event;
        }
    }

    boolean isSwing(EntityDamageEvent event) {
        // Spears are not announced, but plugins do not use their type of damage by accident.
        return event == swing || event.getDamageSource().getDamageType() == DamageType.SPEAR
                && event.getDamageSource().getDirectEntity() instanceof Player;
    }
}
