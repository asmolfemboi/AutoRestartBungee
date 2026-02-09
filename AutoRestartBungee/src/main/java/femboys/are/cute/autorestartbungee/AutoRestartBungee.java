package femboys.are.cute.autorestartbungee;

import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.config.Configuration;
import net.md_5.bungee.config.ConfigurationProvider;
import net.md_5.bungee.config.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class AutoRestartBungee extends Plugin {

    private Configuration config;
    private LocalTime restartTime;
    private List<CountdownEntry> countdowns = new ArrayList<>();

    @Override
    public void onEnable() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdir();
        }

        File configFile = new File(getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            try (InputStream in = getResourceAsStream("config.yml")) {
                Files.copy(in, configFile.toPath());
            } catch (IOException e) {
                getLogger().severe("Konnte Standard-config.yml nicht erstellen!");
                e.printStackTrace();
            }
        }

        loadConfig();

        getProxy().getScheduler().schedule(this, this::checkAndScheduleRestart, 30, 30, TimeUnit.SECONDS);

        getLogger().info("§aDailyRestart aktiviert – Restart-Zeit: " + restartTime);
    }

    private void loadConfig() {
        try {
            config = ConfigurationProvider.getProvider(YamlConfiguration.class)
                    .load(new File(getDataFolder(), "config.yml"));

            String timeStr = config.getString("restart-time", "04:00");
            try {
                restartTime = LocalTime.parse(timeStr);
            } catch (Exception e) {
                getLogger().warning("Ungültiges Zeitformat in restart-time! Verwende Standard: 04:00");
                restartTime = LocalTime.of(4, 0);
            }

            countdowns.clear();
            List<String> countdownList = config.getStringList("countdowns");

            for (String entry : countdownList) {
                try {
                    String[] parts = entry.split(":", 2);
                    if (parts.length != 2) continue;

                    int minutes = Integer.parseInt(parts[0].trim());
                    String message = ChatColor.translateAlternateColorCodes('&', parts[1].trim());

                    countdowns.add(new CountdownEntry(minutes, message));
                } catch (NumberFormatException e) {
                    getLogger().warning("Ungültiger Countdown-Eintrag: " + entry);
                }
            }

            countdowns.sort((a, b) -> Integer.compare(b.minutesBefore, a.minutesBefore));

        } catch (IOException e) {
            getLogger().severe("Konnte config.yml nicht laden!");
            e.printStackTrace();
        }
    }

    private void checkAndScheduleRestart() {
        LocalTime now = LocalTime.now();

        long minutesUntil = ChronoUnit.MINUTES.between(now, restartTime);

        if (minutesUntil < 0) {
            minutesUntil += 24 * 60;
        }

        if (minutesUntil <= 60) {
            for (CountdownEntry cd : countdowns) {
                if (minutesUntil == cd.minutesBefore) {
                    broadcastMessage(cd.message);
                }
            }

            if (minutesUntil <= 0 || minutesUntil == 1 && now.getSecond() < 10) {
                broadcastMessage(ChatColor.RED + "§lServer wird JETZT neu gestartet!");
                getProxy().getScheduler().schedule(this, () -> {
                    getProxy().stop();
                }, 3, TimeUnit.SECONDS);
            }
        }
    }

    private void broadcastMessage(String msg) {
        TextComponent component = new TextComponent(msg);
        getProxy().getPlayers().forEach(p -> p.sendMessage(component));
        getLogger().info("[Broadcast] " + ChatColor.stripColor(msg));
    }

    static class CountdownEntry {
        final int minutesBefore;
        final String message;

        CountdownEntry(int minutesBefore, String message) {
            this.minutesBefore = minutesBefore;
            this.message = message;
        }
    }

}