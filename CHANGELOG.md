# Changelog

## 1.0.0 (unreleased), API 1.0.0

- Finds BurPath, BurEnchant, Akashic, BurFinal and every other plugin that announces an API.
- Service handles that always reflect the current state and check API versions.
- Damage modifiers with stages, priorities, tags and limits. Blows can be told from damage that plugins deal in the name of a
  player, and the Paths of attacker and victim are both known.
- Identifiers, API versions and player snapshots.
- `/burcore status`, a report when the server has started, and a debug log for damage.
- A warning for plugins that packaged the API into their own jar.
