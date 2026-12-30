package io.github.azenenen.burcore.internal;

import io.github.azenenen.burcore.api.BurCoreApi;
import io.github.azenenen.burcore.api.damage.DamageModifiers;
import io.github.azenenen.burcore.api.integration.Integrations;
import io.github.azenenen.burcore.api.version.ApiVersion;
import java.util.Objects;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** Starts and stops BurCore. */
public final class BurCorePlugin extends JavaPlugin implements Listener {

    private Settings settings;
    private IntegrationRegistry integrations;
    private DamagePipeline damage;
    private Diagnostics diagnostics;

    @Override
    public void onEnable() {
        ApiVersion version = ApiVersion.parse(BurCoreApi.API_VERSION);
        saveDefaultConfig();
        settings = Settings.read(getConfig(), getLogger());
        integrations = new IntegrationRegistry(getServer(), getLogger(), version, settings.discoveryLog());
        Swings swings = new Swings(getServer());
        damage = new DamagePipeline(getServer(), swings, getLogger(), settings.debug(), System::nanoTime);
        ApiCopies copies = new ApiCopies(getServer(), getLogger());
        diagnostics = new Diagnostics(getServer(), getPluginMeta().getVersion(), version, integrations, damage, copies);

        integrations.start();
        copies.start();
        // The damage listener has to exist from the start, even without contributors: listeners of the same priority
        // run in the order in which they were registered, and this one has to be before those of other plugins.
        for (Listener listener : new Listener[] {this, integrations, swings, damage, copies}) {
            getServer().getPluginManager().registerEvents(listener, this);
        }
        PluginCommand command = Objects.requireNonNull(getCommand("burcore"), "burcore command in plugin.yml");
        BurCoreCommand executor = new BurCoreCommand(diagnostics);
        command.setExecutor(executor);
        command.setTabCompleter(executor);
        getServer().getServicesManager().register(BurCoreApi.class, new Api(version, integrations, damage), this,
                ServicePriority.Normal);
    }

    /** Bukkit removes listeners and the service itself. This is for plugins that kept something of the API. */
    @Override
    public void onDisable() {
        if (integrations != null) {
            integrations.close();
            damage.close();
        }
    }

    /** All plugins have started by now, so what is missing is really missing. */
    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        integrations.startupFinished();
        if (settings.discoveryLog()) {
            diagnostics.report().forEach(line -> getLogger().info(line.text()));
        }
    }

    private record Api(ApiVersion version, Integrations integrations, DamageModifiers damage) implements BurCoreApi {
    }
}
