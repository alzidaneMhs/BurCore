# Decisions

Where BurCore differs from its specification or where that left something open, and why.

## Different from the specification

- **The package is `io.github.azenenen.burcore`** instead of `com.burplugins.burcore`. The other plugins use the same group. The
  owner decided this.
- **Three Gradle modules:** `api`, `plugin` and `example`. The compiler makes sure that the API needs nothing internal, and other
  plugins get a jar without internals. The server still gets one jar.
- **The setting `api.major-version` does not exist.** The version of the API is a fact, not a choice. **`diagnostics.enabled`**
  does not exist either, because it would be a second name for `debug`.
- **No events for Paths, enchantments, items and bosses.** The specification says that the plugin that owns something owns its
  events. BurPath, BurEnchant and Akashic already have them, for example `TierAdvanceEvent`. The only event here is
  `IntegrationChangeEvent`.
- **No event for every calculation of damage.** It would run for every hit. `debug` explains calculations instead.
- **The ID of a calculation is a number,** not a UUID. It is unique until the restart and costs nothing.

## Left open, decided here

- **Fractions mean "more by", as in Bukkit:** `0.2` is 20% more. The specification only named the operations.
- **`SET_BASE` is only allowed in the stage `WEAPON`.** The specification asks for a trusted stage without naming one.
- **BurCore calculates at `HIGHEST` and starts before the current plugins.** They change the event themselves at `LOW`,
  `NORMAL` and `HIGH`, in another order than the specification wants. BurCore cannot change that without changing them. Their
  result is the base. This order becomes exact once they use contributors.
- **Announcing is a step of its own.** All three plugins offer a service already, but none says which version its API has.
  Calling that `AVAILABLE` would treat an unknown version as a compatible one.
- **`DISABLED` or `NOT_ENABLED`:** the first one ran before, the second one has not started yet.
- **Identifiers are Paper's `NamespacedKey`.** Paper's own parser turns `sun` into `minecraft:sun`, so `BurKeys` refuses text
  without a namespace.
- **A plugin can only announce itself.** The ID is its name, so nobody can pretend to be another plugin.

- **BurPath, BurEnchant and Akashic only describe hits.** Moving their bonuses into BurCore would change the order in which they are
  calculated, and with it the balance. The adapters are in those plugins, so BurCore needs none of them. See the
  [integration guide](INTEGRATION_GUIDE.md#what-the-bur-plugins-do).
- **The tag `swing`.** Found when the new enchantments of BurEnchant were checked: damage over time in the name of a player looks
  like a blow, so modifiers for blows applied to every pulse. BurPath and Akashic each have their own way to tell them apart, which
  only works for the plugins they know. BurCore can tell without knowing any plugin.
- **The Path of the victim** is part of the damage, because effects of BurPath depend on the Paths of both sides.
- **`SONIC_BOOM` and `THORNS` are `magic`,** as Minecraft itself treats them (what witches resist). Abilities of BurPath use them.

## Left out of version 1

- **Snapshots of bosses and encounters, and the ID of an encounter in the damage.** Nobody knows yet what an encounter of BurFinal
  is. The ID of a boss is there, because the specification defines how it looks. The rest can be added in a minor version.
- **Weapon, enchantment and Path APIs in BurCore.** The plugins have their own. A second one would have to be kept the same.
- **A command that reloads.** Two settings are not worth it.

## Build

Same as BurPath: Java 21 bytecode, JDK 25, Gradle 9.9.4 with a pinned checksum, MockBukkit for tests, nothing packaged into the jar.
