package io.github.azenenen.burcore.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** The other way round than the standard settings. */
class DebugTest extends BurCoreTestBase {

    @Override
    protected String config() {
        return "burcore:\n  debug: true\n  integrations:\n    discovery-log: false\n";
    }

    @Test
    void explainsEveryStepAndKeepsQuietAboutPlugins() {
        Plugin example = load("burcore.example");
        server.getPluginManager().enablePlugin(example);
        new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP).callEvent();
        assertEquals(0, log.size());

        PlayerMock player = join("Player");
        player.setSneaking(true);
        assertEquals(9, swing(player, zombie(), 6).getDamage());
        assertEquals(3, log.size());
        assertTrue(messages().getFirst().startsWith("Damage 1: ENTITY_ATTACK ["));
        assertEquals("  PLAYER burcoreexample:focus MULTIPLY_TOTAL 0.5 (sneaking) -> 9.0", messages().get(1));
        assertEquals("Damage 1: result 9.0", messages().get(2));
    }
}
