# BurCore

Shared API for the Bur plugins on Paper and Purpur. It lets BurPath, BurEnchant, Akashic and future plugins find each
other and change the same damage in a fixed order, without any of them needing the others.

> **Status: complete first version, hardly tried on a real server.** It is covered by automated tests on a simulated
> server, and has been started on Paper 1.21.11 together with the other plugins. BurPath, BurEnchant and Akashic connect to it on their own. See
> [compatibility](docs/COMPATIBILITY_MATRIX.md) for what was checked.

- Finds Bur plugins, compares API versions, and gives out a service only while it can really be used.
- Damage modifiers from several plugins: fixed order, every modifier once, no endless loops.
- A plugin that fails or is missing never takes the others down.
- No gameplay, no database, no repeating tasks.

BurCore changes nothing for players, not even the damage: BurPath, BurEnchant and Akashic only tell each other through it what they
know about a hit.

## Installation

1. Put `BurCore-1.0.0.jar` into `plugins/` and start the server.
2. `/burcore status` shows the versions and the state of every Bur plugin. It needs `burcore.status`, which operators have.

Needs Paper or Purpur 1.21.11 and Java 21 or newer. Folia is not supported.

`plugins/BurCore/config.yml` has two settings, which are read when the server starts:

| Setting | Standard | Meaning |
|---|---|---|
| `burcore.debug` | `false` | Writes every damage calculation with all steps into the log |
| `burcore.integrations.discovery-log` | `true` | Writes into the log which plugins were found and when that changes |

## Documentation

- [Integration guide](docs/INTEGRATION_GUIDE.md): how a plugin uses BurCore, and what each Bur plugin does with it
- [Damage](docs/DAMAGE_PIPELINE.md): how damage is calculated
- [API versions](docs/API_VERSIONING.md)
- [Compatibility](docs/COMPATIBILITY_MATRIX.md): what was tested, and what still has to be tried on a server
- [Decisions](docs/DECISIONS.md): where BurCore differs from its specification, and why

## Build

Building needs JDK 25, because the compatibility check reads the 26.x API.

```
./gradlew build
```

| File | For |
|---|---|
| `plugin/build/libs/BurCore-1.0.0.jar` | The server |
| `api/build/libs/burcore-api-1.0.0.jar` | Compiling other plugins. Not for the server |
| `example/build/libs/BurCoreExample-1.0.0.jar` | A small plugin that shows how to use BurCore. Not for real servers |

`./gradlew ecosystemTest` also runs BurCore with the real jars of the other plugins. It expects `BurPath`, `BurEnchant` and
`Akashic` in folders next to this one, already built.

If Gradle stops with `Unable to establish loopback connection` on Windows, Java cannot create its internal socket in the
temp folder. Point it at another writable folder for that terminal (PowerShell):

```
$env:JAVA_TOOL_OPTIONS = '-Djdk.net.unixdomain.tmpdir=C:\Users\Public'
```
