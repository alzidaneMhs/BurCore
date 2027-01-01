# Compatibility

| Check | 1.21.11 | 26.4.1 |
|---|---|---|
| Sources compile against the Paper API | yes | yes |
| Automated tests on a simulated server | yes | no |
| Started on a real Paper server | yes, see below | no |
| Started on a real Purpur server | **no** | no |

On 2026-12-30 the owner started BurCore with BurPath, BurEnchant and Akashic on Paper 1.21.11. `/burcore status` showed all three as
`AVAILABLE` and as contributors to damage, so the real class loader works. Which of the other steps at the end of this page were
tried is not written down.

BurCore only uses the Paper API, which Purpur includes. Servers older than 1.21.11 refuse to load it. BurEnchant and Akashic
also run on older versions, just without BurCore. Folia is not supported.

## Bur plugins

Real jars on a simulated server, with `./gradlew ecosystemTest`. Last run on 2026-12-30. The tests of the three plugins
themselves run without BurCore:

| BurCore API | Plugin | Runs next to BurCore | Uses BurCore |
|---|---|---|---|
| 1.0.0 | BurPath 1.0.0 | yes, see below | Names the Paths of both sides |
| 1.0.0 | BurEnchant 0.1.0 | yes | Names the enchantments |
| 1.0.0 | Akashic 0.1.0 | yes | Names the weapon |
| 1.0.0 | All three together | yes | One hit with all of it, and the same damage with and without BurCore |
| 1.0.0 | BurFinal 0.12.0 | yes, in the tests of BurFinal | Names the boss and the kind of skill, and applies the defense of the boss |

For BurPath the part that asks the server about biomes and similar things is replaced, because the simulated server does not
have them. The tests of BurPath do the same.

## Tests that the specification asks for

| Combination | How |
|---|---|
| BurCore alone | Simulated |
| With each of BurPath, BurEnchant, Akashic | Simulated, real jars |
| With BurFinal | Simulated, in the tests of BurFinal, with the real jars of all others. On 2027-01-01 also with the newest BurPath and Akashic |
| All together, one missing, one disabled | Simulated, real jars |
| A bonus for blows next to Plaguebringer, which hurts every second | Simulated, real jar of BurEnchant |
| Incompatible API version | Simulated, with a plugin made for the test |
| A plugin that uses BurCore, with and without it | Simulated, real jar of the example |
| Restart, fights with many players, several bosses | **Not tested** |

## What only a real server can show

The simulated server does not sort plugins by `loadbefore` and `softdepend`, has its own class loader, and does not calculate
armor. Before using BurCore anywhere important:

1. Start a test server with BurCore only. The log shows a report and no errors.
2. Add BurPath, BurEnchant and Akashic. BurCore has to start first. `/burcore status` shows all three as `AVAILABLE`. With
   `burcore.debug: true` every hit is in the log.
3. Add `BurCoreExample`. It becomes `AVAILABLE`. Set `burcore.debug: true`, restart, and hit a creature while sneaking: the log
   shows the hit with 50% more damage.
4. Take a deadly hit with an enchantment or Path that saves from death. It still has to work.
5. Remove BurCore and leave the example. It starts and says `Running without BurCore.`
6. Stop and start the server again with everything installed.

Then fill in the table at the top.
