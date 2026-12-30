package io.github.azenenen.burcore.example.hook;

import io.github.azenenen.burcore.api.BurCoreApi;
import io.github.azenenen.burcore.api.BurKeys;
import io.github.azenenen.burcore.api.damage.DamageContext;
import io.github.azenenen.burcore.api.damage.DamageContributor;
import io.github.azenenen.burcore.api.damage.DamageModifier;
import io.github.azenenen.burcore.api.damage.DamageOperation;
import io.github.azenenen.burcore.api.damage.DamageScene;
import io.github.azenenen.burcore.api.damage.DamageStage;
import io.github.azenenen.burcore.api.damage.DamageTags;
import io.github.azenenen.burcore.api.version.ApiVersion;
import io.github.azenenen.burcore.example.api.ExampleApi;
import java.util.Collection;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Everything that needs BurCore. Only load this class while BurCore runs. */
public final class BurCoreHook implements DamageContributor {

    /** Never changes, so it is created once instead of for every hit. */
    private static final List<DamageModifier> FOCUS = List.of(
            DamageModifier.of(BurKeys.of("burcoreexample", "focus"), DamageOperation.MULTIPLY_TOTAL, 0.5)
                    .onlyWith(DamageTags.SWING).because("sneaking"));

    private final ExampleApi api;

    private BurCoreHook(ExampleApi api) {
        this.api = api;
    }

    /** @return {@code false} if BurCore does not offer a version of its API that fits */
    public static boolean connect(Plugin plugin, ExampleApi api) {
        BurCoreApi core = plugin.getServer().getServicesManager().load(BurCoreApi.class);
        ApiVersion builtAgainst = ApiVersion.parse(BurCoreApi.API_VERSION);
        if (core == null || !core.version().supports(builtAgainst)) {
            return false;
        }
        core.integrations().announce(plugin, ExampleApi.class, ApiVersion.parse("1.0.0"), builtAgainst);
        core.damage().register(plugin, new BurCoreHook(api));
        return true;
    }

    @Override
    public DamageStage stage() {
        return DamageStage.PLAYER;
    }

    @Override
    public Collection<DamageModifier> modifiers(DamageScene scene, DamageContext context) {
        return scene.attacker().orElse(null) instanceof Player player && api.isFocused(player) ? FOCUS : List.of();
    }
}
