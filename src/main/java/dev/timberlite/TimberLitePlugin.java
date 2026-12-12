package dev.timberlite;

import dev.timberlite.command.TimberLiteCommand;
import dev.timberlite.config.ConfigUpdater;
import dev.timberlite.config.Messages;
import dev.timberlite.config.PluginConfig;
import dev.timberlite.fell.DropCollector;
import dev.timberlite.fell.FellService;
import dev.timberlite.listener.TimberListener;
import dev.timberlite.preview.PreviewService;
import dev.timberlite.tree.PlacedBlockTracker;
import dev.timberlite.util.PlayerSettings;
import dev.timberlite.util.Scheduling;
import java.io.File;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class TimberLitePlugin extends JavaPlugin {

    private volatile PluginConfig settings;
    private Messages messages;
    private Scheduling scheduling;
    private PlayerSettings playerSettings;
    private PlacedBlockTracker placedTracker;
    private DropCollector drops;
    private FellService fellService;
    private PreviewService preview;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ConfigUpdater.merge(this, "config.yml", new File(getDataFolder(), "config.yml"));

        scheduling = Scheduling.create(this);
        messages = new Messages(this);
        playerSettings = new PlayerSettings(this, this::settings);
        placedTracker = new PlacedBlockTracker(this);
        loadSettings();

        drops = new DropCollector(this);
        fellService = new FellService(this);
        preview = new PreviewService(this);

        getServer().getPluginManager().registerEvents(new TimberListener(this), this);
        PluginCommand command = getCommand("timberlite");
        if (command != null) {
            TimberLiteCommand executor = new TimberLiteCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }

        preview.startAll();
    }

    @Override
    public void onDisable() {
        if (preview != null) {
            preview.shutdown();
        }
        if (fellService != null) {
            fellService.shutdown();
        }
        if (messages != null) {
            messages.close();
        }
    }

    /** Reloads config.yml and the language files (/tl reload). */
    public void reloadAll() {
        ConfigUpdater.merge(this, "config.yml", new File(getDataFolder(), "config.yml"));
        loadSettings();
        preview.restartAll();
    }

    private void loadSettings() {
        reloadConfig();
        settings = PluginConfig.load(getConfig(), getLogger());
        messages.reload(settings.general());
    }

    public PluginConfig settings() {
        return settings;
    }

    public Messages messages() {
        return messages;
    }

    public Scheduling scheduling() {
        return scheduling;
    }

    public PlayerSettings playerSettings() {
        return playerSettings;
    }

    public PlacedBlockTracker placedTracker() {
        return placedTracker;
    }

    public DropCollector drops() {
        return drops;
    }

    public FellService fellService() {
        return fellService;
    }

    public PreviewService preview() {
        return preview;
    }
}
