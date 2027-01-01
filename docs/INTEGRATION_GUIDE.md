# Integration guide

The module `example` is a complete plugin that does everything described here. The tests run its jar with and without
BurCore.

## Set up

Copy `burcore-api-1.0.0.jar` into `libs/`:

```groovy
dependencies {
    compileOnly files('libs/burcore-api-1.0.0.jar')
}
```

Or run `./gradlew publishToMavenLocal` in BurCore and use `compileOnly 'io.github.azenenen:burcore-api:1.0.0'` with
`mavenLocal()`.

**Always `compileOnly`, never `implementation` with shading.** A copy in your jar is a different class for Java, and your
plugin would never find BurCore. BurCore warns about such plugins.

```yaml
softdepend: [BurCore]
```

A plugin with a `paper-plugin.yml`, like BurFinal, writes this instead. Paper ignores `softdepend` there, and without
`join-classpath` the plugin cannot see the classes of BurCore:

```yaml
dependencies:
  server:
    BurCore:
      load: BEFORE
      required: false
      join-classpath: true
```

## Keep it optional

Mention classes of BurCore only in a class of your own that is loaded when BurCore is there:

```java
// In onEnable of the main class, which imports nothing from BurCore:
if (getServer().getPluginManager().isPluginEnabled("BurCore")) {
    BurCoreHook.connect(this, api);
}
```

```java
public final class BurCoreHook {

    public static boolean connect(Plugin plugin, MyApi api) {
        BurCoreApi core = plugin.getServer().getServicesManager().load(BurCoreApi.class);
        ApiVersion builtAgainst = ApiVersion.parse(BurCoreApi.API_VERSION);
        if (core == null || !core.version().supports(builtAgainst)) {
            return false;
        }
        // ...
        return true;
    }
}
```

## Offer an API

Register the service as usual, and tell BurCore about it:

```java
getServer().getServicesManager().register(MyApi.class, api, this, ServicePriority.Normal);
core.integrations().announce(plugin, MyApi.class, ApiVersion.parse("1.0.0"), builtAgainst);
```

The version is the one of your API, not of your plugin. Both end on their own when your plugin is disabled.

## Use the API of another plugin

```java
ServiceHandle<MyApi> handle = core.integrations().handle("MyPlugin", MyApi.class, ApiVersion.parse("1.0.0"));

// Whenever you need it:
handle.get().ifPresent(api -> ...);
```

Keep the handle, never the service. `handle.state()` and `handle.reason()` tell why there is nothing:

| State | Meaning |
|---|---|
| `NOT_INSTALLED` | The plugin is not on the server |
| `NOT_ENABLED` | It has not started yet |
| `SERVICE_MISSING` | It runs, but has not announced an API, or does not offer the service |
| `API_INCOMPATIBLE` | The versions do not fit |
| `AVAILABLE` | It can be used |
| `DISABLED` | It ran and was turned off |

`MyApi` belongs to the other plugin, so the class that mentions it needs the same care as `BurCoreHook`.
`IntegrationChangeEvent` tells about changes, if you have to react to them.

## Change damage

See [Damage](DAMAGE_PIPELINE.md) and `BurCoreHook` in the example.

## What the Bur plugins do

Each has a class `BurCoreHook` that announces its API and describes hits. **Only BurFinal changes damage through
BurCore:** what protects a boss is a modifier, and BurFinal then leaves it out of its own calculation. The others do everything in
their own listeners, as they do without BurCore.

| Plugin | Announces | Describes | Stage |
|---|---|---|---|
| Akashic | `AkashicApi` 1.0.0 | The weapon that hit | `WEAPON` |
| BurEnchant | `BurEnchantApi` 1.0.0 | Its enchantments on that weapon that are turned on, if a player hits | `ENCHANTMENT` |
| BurPath | `BurPathApi` 1.0.0 | Path and Tier of attacker and victim. Not in disabled worlds and without `burpath.use` | `PLAYER` |
| BurFinal | `BurFinalApi` 1.0.0 | The boss that hits or is hit, and the kind of its skill | `TARGET` |

Good to know:

- The API versions are those of the packages `api` of each plugin, not of the plugins. Whoever adds something there raises
  `API_VERSION` in `BurCoreHook`.
- Damage of abilities and lasting effects names neither weapon nor enchantment, only the Paths. Nobody knows for sure what the
  player held when it began.
- Enchantments on the armor of the victim are not named.

## Moving effects into BurCore later

This is only needed when the order of the stages should apply to them.

- The melee bonus of BurPath and the boosts of Akashic belong to blows: `onlyWith(DamageTags.SWING)`. BurPath also gives its bonus
  to the causes in `additional-causes`, which are not swings, and scales it with how far the blow was charged. BurCore does not know
  that, so BurPath still has to keep it.
- Whatever moves into a contributor has to leave the plugin's own listener, or it counts twice.

What the specification expects and these APIs do not have: a Path by UUID instead of by player, details about progress, and details
about weapons and their abilities. Whether that is needed is up to each plugin.
