/*
 *  MiniGamesBox - Library box with massive content that could be seen as minigames core.
 *  Copyright (C) 2023 Plugily Projects - maintained by Tigerpanzer_02 and contributors
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package plugily.projects.minigamesbox.classic.utils.actionbar;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import plugily.projects.minigamesbox.api.arena.IPluginArena;
import plugily.projects.minigamesbox.string.StringFormatUtils;
import plugily.projects.minigamesbox.classic.PluginMain;
import plugily.projects.minigamesbox.classic.handlers.language.MessageBuilder;
import plugily.projects.minigamesbox.classic.utils.version.VersionUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;
import java.util.Map;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;

/**
 * @author Tigerpanzer_02
 * <p>
 * Created at 02.09.2022
 */
public class ActionBarManager extends BukkitRunnable {

  private final PluginMain plugin;
  private final int period = 10;
  private final Map<Player, List<ActionBar>> actionBars = new ConcurrentHashMap<>();
  private final ScheduledTask task;

  public ActionBarManager(PluginMain plugin) {
    this.plugin = plugin;
    task = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, ignored -> run(), 1L, period);
  }

  @Override
  public void cancel() {
    task.cancel();
    actionBars.clear();
  }

  @Override
  public boolean isCancelled() {
    return task.isCancelled();
  }

  @Override
  public void run() {
    actionBars.forEach((player, bars) -> {
      Runnable retire = () -> actionBars.remove(player, bars);
      if (player.getScheduler().run(plugin, ignored -> render(player, bars), retire) == null) {
        retire.run();
      }
    });
  }

  private void render(Player player, List<ActionBar> bars) {
    if (actionBars.get(player) != bars) {
      return;
    }
    IPluginArena arena = plugin.getArenaRegistry().getArena(player);
    List<ActionBar> snapshot = new ArrayList<>(bars);
    snapshot.stream().max(Comparator.comparingInt(ActionBar::getPriority)).ifPresent(actionBar -> {
      int seconds = (actionBar.getTicks() - actionBar.getExecutedTicks()) / 20;
      MessageBuilder message;
      switch (actionBar.getActionBarType()) {
        case FLASHING:
          List<String> messages = plugin.getLanguageManager().getLanguageListFromKey(actionBar.getKey());
          if (messages.isEmpty()) {
            return;
          }
          int frame = (actionBar.getExecutedTicks() / period) % messages.size();
          message = new MessageBuilder(messages.get(frame));
          break;
        case COOLDOWN:
        case DISPLAY:
          message = actionBar.getMessage();
          break;
        case PROGRESS:
          String progress = StringFormatUtils.getProgressBar(actionBar.getExecutedTicks() + period,
              actionBar.getTicks(), 10, "█", ChatColor.COLOR_CHAR + "a", ChatColor.COLOR_CHAR + "c");
          message = actionBar.getMessage().value(progress);
          break;
        default:
          return;
      }
      VersionUtils.sendActionBar(player, message.integer(seconds).player(player).arena(arena).build());
    });
    for (ActionBar actionBar : snapshot) {
      actionBar.addExecutedTicks(period);
      if (actionBar.getExecutedTicks() >= actionBar.getTicks()) {
        bars.remove(actionBar);
      }
    }
    actionBars.computeIfPresent(player, (key, current) -> current.isEmpty() ? null : current);
  }

  public Map<Player, List<ActionBar>> getActionBars() {
    return Collections.unmodifiableMap(actionBars);
  }

  public void addActionBar(Player player, ActionBar actionBar) {
    actionBars.compute(player, (key, existing) -> {
      List<ActionBar> bars = existing == null ? new CopyOnWriteArrayList<>() : existing;
      bars.removeIf(bar -> bar.getActionBarType() == ActionBar.ActionBarType.DISPLAY
          && bar.getPriority() == actionBar.getPriority());
      bars.add(actionBar);
      return bars;
    });
  }

  public void clearActionBarsFromPlayer(Player player) {
    actionBars.remove(player);
  }
}
