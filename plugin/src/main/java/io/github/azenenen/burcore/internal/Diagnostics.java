package io.github.azenenen.burcore.internal;

import io.github.azenenen.burcore.api.integration.IntegrationState;
import io.github.azenenen.burcore.api.integration.IntegrationStatus;
import io.github.azenenen.burcore.api.version.ApiVersion;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;

/** Describes the state of BurCore for the log and the command. */
final class Diagnostics {

    /** The Minecraft version BurCore is made for. */
    static final String MINECRAFT = "1.21.11";

    enum Kind { TITLE, GOOD, NEUTRAL, PROBLEM }

    record Line(Kind kind, String text) {
    }

    private final Server server;
    private final String pluginVersion;
    private final ApiVersion apiVersion;
    private final IntegrationRegistry integrations;
    private final DamagePipeline damage;
    private final ApiCopies copies;

    Diagnostics(Server server, String pluginVersion, ApiVersion apiVersion, IntegrationRegistry integrations,
                DamagePipeline damage, ApiCopies copies) {
        this.server = server;
        this.pluginVersion = pluginVersion;
        this.apiVersion = apiVersion;
        this.integrations = integrations;
        this.damage = damage;
        this.copies = copies;
    }

    List<Line> report() {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(Kind.TITLE, "BurCore " + pluginVersion + ", API " + apiVersion + ", on " + server.getName()
                + " " + server.getMinecraftVersion()));
        for (IntegrationStatus status : integrations.all()) {
            lines.add(new Line(switch (status.state()) {
                case AVAILABLE -> Kind.GOOD;
                case API_INCOMPATIBLE -> Kind.PROBLEM;
                default -> Kind.NEUTRAL;
            }, describe(status) + services(status)));
        }
        List<String> contributors = damage.contributors();
        lines.add(new Line(Kind.NEUTRAL, "Damage: "
                + (contributors.isEmpty() ? "no plugin contributes" : String.join(", ", contributors))));
        if (!server.getMinecraftVersion().equals(MINECRAFT)) {
            lines.add(new Line(Kind.PROBLEM, "BurCore is made for Minecraft " + MINECRAFT
                    + " and has not been tested with this version."));
        }
        copies.found().forEach(name -> lines.add(new Line(Kind.PROBLEM,
                name + " contains a copy of the BurCore API and can therefore not use BurCore.")));
        damage.problems().forEach((name, count) -> lines.add(new Line(Kind.PROBLEM,
                name + " made " + count + (count == 1 ? " mistake" : " mistakes")
                        + " while contributing to damage. See the log.")));
        return lines;
    }

    static String describe(IntegrationStatus status) {
        return status.plugin() + status.pluginVersion().map(version -> " " + version).orElse("")
                + status.apiVersion().map(version -> ", API " + version).orElse("")
                + ": " + status.state() + " - " + status.reason();
    }

    /** What a plugin offers without having told BurCore. Shows that it has an API that only lacks the last step. */
    private String services(IntegrationStatus status) {
        if (status.state() != IntegrationState.SERVICE_MISSING) {
            return "";
        }
        for (Plugin plugin : server.getPluginManager().getPlugins()) {
            if (plugin.getName().equals(status.plugin())) {
                String names = server.getServicesManager().getRegistrations(plugin).stream()
                        .map(service -> service.getService().getSimpleName()).sorted()
                        .collect(Collectors.joining(", "));
                return names.isEmpty() ? "" : " (registered services: " + names + ")";
            }
        }
        return "";
    }
}
