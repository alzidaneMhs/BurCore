# API versions

| Version | Where | Meaning |
|---|---|---|
| Plugin | `gradle.properties` | The release of BurCore. Can grow without any change to the API |
| API | `BurCoreApi.API_VERSION` | What other plugins compile against |

Only the package `io.github.azenenen.burcore.api` is public. `internal` can change at any time.

## Rules

- **Patch** (1.0.1): corrections. Nothing public changes.
- **Minor** (1.1.0): additions. What was compiled against 1.0 keeps working.
- **Major** (2.0.0): something was removed or changed. Deprecate it in a minor version first where possible.

`running.supports(required)` is true for the same major version and nothing older than required. Before 1.0.0 the minor
version has to be the same too.

What counts as an addition:

- New methods in interfaces marked `@NonExtendable`. Only BurCore implements those.
- New methods in `DamageContributor`, but only with a default, because other plugins implement it.
- New components in the record `IntegrationStatus`, which only BurCore creates. Do not take it apart with a record pattern.
- New enum constants. A `switch` over an enum of this API needs a `default`.

## Two checks

1. A provider announces which BurCore API it was built against. If the running BurCore does not support that, the provider
   is `API_INCOMPATIBLE` for everybody.
2. A consumer says which version of the provider's API it needs. If the provider offers something else, it is
   `API_INCOMPATIBLE` for this consumer only.

`API_VERSION` is a constant, and the compiler copies it into the plugin that uses it. So
`ApiVersion.parse(BurCoreApi.API_VERSION)` in your plugin is the version you compiled against, and `core.version()` is the
one that is running.

## Changing the API

`ApiSurfaceTest` compares everything public with `api/src/test/resources/api.txt`. When it fails:

1. Decide with the rules above whether the change is a minor or a major one. If it was an accident, undo it.
2. Raise `API_VERSION`, and add the change to the changelog.
3. Copy `api/build/api.txt`, which the test has just written, over the old list.

BurPath, BurEnchant and Akashic compile against 1.0.0 since 2026-12-30, each with a copy in `libs/`. So the version has to be raised
from now on. They only need the new file if they use something new.
