package io.github.azenenen.burcore.example;

import io.github.azenenen.burcore.example.api.ExampleApi;
import io.github.azenenen.burcore.example.hook.BurCoreHook;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** A plugin that works with and without BurCore. This class must not mention any class of the BurCore API. */
public final class ExamplePlugin extends JavaPlugin {

    private boolean connected;

    @Override
    public void onEnable() {
        ExampleApi api = player -> player.isSneaking();
        getServer().getServicesManager().register(ExampleApi.class, api, this, ServicePriority.Normal);

        // Java loads BurCoreHook only when this line runs, so without BurCore nothing is missing.
        if (getServer().getPluginManager().isPluginEnabled("BurCore")) {
            connected = BurCoreHook.connect(this, api);
        }
        getLogger().info(connected ? "Connected to BurCore." : "Running without BurCore.");
    }

    public boolean isConnected() {
        return connected;
    }
}
