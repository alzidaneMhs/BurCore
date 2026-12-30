# Damage

A plugin registers a `DamageContributor`. For every hit on a living creature BurCore

1. takes the damage of Bukkit's event as the base,
2. lets every contributor describe the hit: weapon, enchantments, the Paths of attacker and victim, boss,
   tags,
3. asks every contributor for its modifiers, which can depend on what the others described,
4. calculates, and writes the result into the event.

The damage is the one before armor and other protection, as in `EntityDamageEvent.getDamage()`.

## Order

| Stage | For | Plugin |
|---|---|---|
| `WEAPON` | Weapons and items | Akashic |
| `ENCHANTMENT` | Enchantments | BurEnchant |
| `PLAYER` | What a player is or has learned, for attack and defense | BurPath |
| `TARGET` | Resistance and vulnerability of special creatures | BurFinal |

Within a stage, lower priorities come first. With the same priority: `ADD`, `MULTIPLY_BASE`, `MULTIPLY_TOTAL`, then by
ID. The order in which plugins start makes no difference.

## Operations

| Operation | Value `v` | Result |
|---|---|---|
| `SET_BASE` | 0 or more | The base becomes `v`. Only in the stage `WEAPON`, and before everything else |
| `ADD` | half hearts | damage + `v` |
| `MULTIPLY_BASE` | fraction | damage + base × `v` |
| `MULTIPLY_TOTAL` | fraction, at least -1 | damage × (1 + `v`) |

`0.2` always means 20% more and `-0.2` 20% less, as in Bukkit's attribute modifiers.

Example with a base of 10: Akashic adds 2, BurEnchant multiplies by 1.5, BurPath adds 4, a boss takes half:
((10 + 2) × 1.5 + 4) × 0.5 = 11.

The result is never below 0, and never above 1,000,000 unless the base already was. Values that are not a number, infinite or
beyond 1,000,000 cannot be created.

## Together with plugins that change the event themselves

BurPath, BurEnchant and Akashic do that today:

| Priority | Who | What |
|---|---|---|
| `LOW` | BurPath | Melee bonus |
| `NORMAL` | Akashic, BurPath | Boosts and arrows, reductions |
| `HIGH` | BurEnchant | Enchantments |
| `HIGHEST` | **BurCore**, then BurEnchant and BurPath | The calculation, then their checks for deadly damage |

So their changes are part of the base and are not counted twice. The order of the stages only applies to modifiers that go
through BurCore. **A plugin that moves an effect into a contributor has to remove it from its own listener.**

The checks for deadly damage have to see the final number. That is why BurCore starts before these plugins
(`loadbefore` in its `plugin.yml`).

## Blows and everything else

For Bukkit, a blow with a sword and `victim.damage(2, player)` by a plugin are the same event. Plaguebringer of BurEnchant does
the second one every second, and abilities of Akashic do it too. A bonus for blows must not apply to them.

| Tag | A real blow | Sweep | A plugin in the name of a player | A creature hits |
|---|---|---|---|---|
| `melee` | yes | yes | yes, with `ENTITY_ATTACK` | yes |
| `swing` | **yes** | no | no | no |

So **use `swing` for whatever belongs to a blow**, and `melee` only for what applies to all of these. `scene.weapon()` is
empty for damage by a plugin, because what the player holds at that moment did not hit anybody. BurCore finds this out on its own,
no plugin has to help.

One gap: if a blow does nothing because the victim is still protected from the last one, and a plugin hurts the same victim in
the same tick, that counts as the blow.

## Paths of both sides

`context.path()` belongs to the attacker and `context.victimPath()` to the victim, each with a Tier. That is enough for effects
like Sun against Frost without asking BurPath. BurPath names both.

## Protection

- Damage that a contributor deals while BurCore asks it does not start another calculation.
- Every modifier ID counts once per hit. Its namespace has to be the plugin it comes from.
- The first plugin that names a weapon, Path or boss is right.
- If a contributor throws, its modifiers are left out for this hit. The log gets that once a minute per contributor, and
  `/burcore status` counts it.
- A plugin that is disabled no longer contributes.
- `/kill`, armor stands and cancelled hits are not calculated.

## Good to know

- All other tags come from the cause Minecraft names. Abilities of BurPath use `MAGIC`, `SONIC_BOOM`, `THORNS` and `DRAGON_BREATH`,
  which are all tagged `magic`, or `LIGHTNING`. Most abilities of Akashic are `ENTITY_ATTACK` and tagged `melee`.
- Contributors run for every hit. Create modifiers that never change once, as the example does.
- `burcore.debug: true` writes every step into the log.

Measured on one computer, in a loop: 13 ns per hit without contributors, 0.18 µs with one and 0.7 µs with four, each with two
modifiers. Those contributors did no work of their own.
