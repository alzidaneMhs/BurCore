package io.github.azenenen.burcore.internal;

import io.github.azenenen.burcore.api.damage.DamageContributor;
import io.github.azenenen.burcore.api.damage.DamageModifier;
import io.github.azenenen.burcore.api.damage.DamageModifiers;
import io.github.azenenen.burcore.api.damage.DamageOperation;
import io.github.azenenen.burcore.api.damage.DamageStage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;

/** Asks the contributors about every hit and writes the result into Bukkit's event. */
final class DamagePipeline implements DamageModifiers, Listener {

    private static final long LOG_PAUSE_NANOS = 60_000_000_000L;

    private static final class Registration {
        private final Plugin owner;
        private final String namespace;
        private final DamageContributor contributor;
        private final DamageStage stage;
        private boolean logged;
        private long loggedAt;

        private Registration(Plugin owner, DamageContributor contributor) {
            this.owner = owner;
            this.namespace = IntegrationRegistry.id(owner.getName());
            this.contributor = contributor;
            this.stage = Objects.requireNonNull(contributor.stage(), "stage");
        }
    }

    private final Server server;
    private final Swings swings;
    private final Logger logger;
    private final boolean debug;
    private final LongSupplier nanos;
    private final Map<String, Integer> problems = new TreeMap<>();
    /** Never changed, only replaced, because a contributor may register another one while it is asked. */
    private List<Registration> registrations = List.of();
    private long lastId;
    private boolean calculating;
    private boolean closed;

    DamagePipeline(Server server, Swings swings, Logger logger, boolean debug, LongSupplier nanos) {
        this.server = server;
        this.swings = swings;
        this.logger = logger;
        this.debug = debug;
        this.nanos = nanos;
    }

    @Override
    public void register(Plugin owner, DamageContributor contributor) {
        Objects.requireNonNull(contributor, "contributor");
        IntegrationRegistry.checkUsable(server, closed);
        if (!owner.isEnabled()) {
            throw new IllegalArgumentException(owner.getName() + " is not enabled. Register contributors in onEnable");
        }
        if (registrations.stream().anyMatch(known -> known.contributor == contributor)) {
            throw new IllegalArgumentException("This contributor of " + owner.getName() + " is already registered");
        }
        List<Registration> changed = new ArrayList<>(registrations);
        changed.add(new Registration(owner, contributor));
        changed.sort(Comparator.comparing((Registration one) -> one.stage).thenComparing(one -> one.namespace));
        registrations = List.copyOf(changed);
    }

    @Override
    public void unregister(DamageContributor contributor) {
        IntegrationRegistry.checkUsable(server, false);
        remove(known -> known.contributor == contributor);
    }

    void close() {
        closed = true;
        registrations = List.of();
    }

    /** For example {@code BurPath (PLAYER)}. */
    List<String> contributors() {
        return registrations.stream().map(known -> known.owner.getName() + " (" + known.stage + ")").toList();
    }

    /** How often plugins did something wrong, by name. */
    Map<String, Integer> problems() {
        return Map.copyOf(problems);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDisable(PluginDisableEvent event) {
        remove(known -> known.owner.equals(event.getPlugin()));
    }

    /**
     * At this priority other plugins have made their changes. Those that check here whether the damage is deadly
     * come later, because BurCore starts before them.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (registrations.isEmpty() || calculating || !(event.getEntity() instanceof LivingEntity victim)
                || victim instanceof ArmorStand || event.getCause() == DamageCause.KILL
                || event.getCause() == DamageCause.SUICIDE) {
            return;
        }
        double base = event.getDamage();
        if (!Double.isFinite(base) || base < 0) {
            return;
        }
        calculating = true;
        try {
            double result = calculate(new HitScene(victim, event.getDamageSource(), event.getCause(),
                    swings.isSwing(event)), base);
            if (result != base) {
                event.setDamage(result);
            }
        } finally {
            calculating = false;
        }
    }

    private double calculate(HitScene scene, double base) {
        List<Registration> asked = registrations;
        HitDetails details = new HitDetails(++lastId, scene, base);
        Set<Registration> failed = new HashSet<>();
        for (Registration one : asked) {
            try {
                one.contributor.describe(scene, details);
            } catch (Exception | LinkageError problem) {
                failed.add(one);
                report(one, "failed to describe a hit", problem);
            }
        }
        HitDetails.Context context = details.finish();

        List<DamageCalculator.Step> steps = new ArrayList<>();
        Set<NamespacedKey> used = new HashSet<>();
        for (Registration one : asked) {
            if (failed.contains(one)) {
                continue;
            }
            try {
                Collection<DamageModifier> modifiers = one.contributor.modifiers(scene, context);
                for (DamageModifier modifier : List.copyOf(modifiers)) {
                    if (isAllowed(one, modifier) && context.tags().containsAll(modifier.requiredTags())
                            && used.add(modifier.id())) {
                        steps.add(new DamageCalculator.Step(one.stage, modifier));
                    }
                }
            } catch (Exception | LinkageError problem) {
                report(one, "failed to give its modifiers", problem);
            }
        }
        if (!debug) {
            return steps.isEmpty() ? base : DamageCalculator.calculate(base, steps, null);
        }
        logger.info("Damage " + context.id() + ": " + context.cause() + " " + context.tags() + " on "
                + context.victim() + ", base " + base);
        double result = DamageCalculator.calculate(base, steps, logger::info);
        logger.info("Damage " + context.id() + ": result " + result);
        return result;
    }

    private boolean isAllowed(Registration from, DamageModifier modifier) {
        if (!modifier.id().namespace().equals(from.namespace)) {
            report(from, "gave the modifier " + modifier.id() + ", which has to start with " + from.namespace + ":",
                    null);
            return false;
        }
        if (modifier.operation() == DamageOperation.SET_BASE && from.stage != DamageStage.WEAPON) {
            report(from, "gave the modifier " + modifier.id() + ", but only the stage WEAPON may use SET_BASE", null);
            return false;
        }
        return true;
    }

    /** A mistake usually happens again with every hit, so the log only gets one a minute. */
    private void report(Registration from, String what, Throwable problem) {
        problems.merge(from.owner.getName(), 1, Integer::sum);
        long now = nanos.getAsLong();
        if (from.logged && now - from.loggedAt < LOG_PAUSE_NANOS) {
            return;
        }
        from.logged = true;
        from.loggedAt = now;
        logger.log(Level.WARNING, from.owner.getName() + " " + what
                + ". The hit is calculated without it. Further mistakes are not logged for a minute.", problem);
    }

    private void remove(Predicate<Registration> which) {
        registrations = registrations.stream().filter(which.negate()).toList();
    }
}
