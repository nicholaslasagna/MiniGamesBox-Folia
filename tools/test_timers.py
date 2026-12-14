"""Run with python3 tools/test_timers.py before building the Folia fork."""

from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

MODULE = Path(__file__).resolve().parents[1] / "MiniGamesBox Classic"
SRC = MODULE / "src/main/java/plugily/projects/minigamesbox/classic"


class FoliaTimers(unittest.TestCase):
    def test_no_millisecond_repeating_game_tasks(self):
        for path in SRC.rglob("*.java"):
            source = path.read_text(encoding="utf-8")
            with self.subTest(file=path.name):
                self.assertNotRegex(source, r"getAsyncScheduler\(\)\s*\.runAtFixedRate")
                self.assertNotIn("Your repeating code here", source)

    def test_cooldown_and_arena_clocks_run_once_per_game_second(self):
        for file, owner in (("user/User.java", "GlobalRegion"), ("arena/PluginArena.java", "Region")):
            source = (SRC / file).read_text(encoding="utf-8")
            self.assertRegex(source, rf"(?s)get{owner}Scheduler\(\)\.runAtFixedRate\(.+?20L,\s*20L\)")
        user = (SRC / "user/User.java").read_text(encoding="utf-8")
        self.assertIn("cooldownCounter++", user)
        self.assertIn("cooldownTask.cancel()", user)
        self.assertIn("User.stopCooldownHandler()", (SRC / "PluginMain.java").read_text(encoding="utf-8"))

    def test_reload_and_task_lifecycle(self):
        arena = (SRC / "arena/PluginArena.java").read_text(encoding="utf-8")
        self.assertRegex(arena, r"(?s)arenaTask = .*?runAtFixedRate\(.*?\brun\(\);")
        self.assertIn("arenaTask.cancel()", arena)
        registry = (SRC / "arena/PluginArenaRegistry.java").read_text(encoding="utf-8")
        self.assertRegex(registry, r"(?s)void unregisterArena\(.+?\.cancel\(\)")
        bars = (SRC / "utils/actionbar/ActionBarManager.java").read_text(encoding="utf-8")
        self.assertIn("player.getScheduler().run(", bars)
        self.assertIn("actionBar.addExecutedTicks(period)", bars)

    def test_local_build_has_distinct_coordinates(self):
        pom = ET.parse(MODULE / "pom.xml")
        self.assertEqual(pom.findtext("{*}version"), "1.4.0-Folia.1")
        for dep in pom.findall("{*}dependencies/{*}dependency"):
            if dep.findtext("{*}artifactId", "").startswith("MiniGamesBox-"):
                self.assertEqual(dep.findtext("{*}version"), "${project.parent.version}")


if __name__ == "__main__":
    unittest.main()
