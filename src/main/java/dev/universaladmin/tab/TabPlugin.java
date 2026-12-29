package dev.universaladmin.tab;

import dev.universaladmin.core.UniversalAdmin;
import dev.universaladmin.core.UniversalAdminProvider;
import dev.universaladmin.localization.MessageBundles;
import java.util.Optional;
import me.neznamy.tab.api.TabAPI;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * UniversalAdmin TAB: connects TAB (by NEZNAMY) to UniversalAdmin - the tab
 * list and name tags follow nicks, vanish and staff mode. Needs
 * UniversalAdmin 1.7 or newer (API 1.6: the {@link dev.universaladmin.status.Nicks}
 * service) and TAB 6 or newer.
 */
public final class TabPlugin extends JavaPlugin {

    private static final String REQUIRED_API = "1.6";
    private static final String REQUIRED_TAB = "6";

    @Override
    public void onEnable() {
        Optional<UniversalAdmin> universalAdmin = UniversalAdminProvider.find();
        if (universalAdmin.isEmpty()) {
            stop("UniversalAdmin is not running - UniversalAdminTAB needs it and disables itself.");
            return;
        }
        if (!ApiVersion.atLeast(REQUIRED_API)) {
            stop("UniversalAdminTAB needs UniversalAdmin 1.7 or newer - please update it (/admin update), then restart the server.");
            return;
        }
        Plugin tab = getServer().getPluginManager().getPlugin("TAB");
        String tabVersion = tab == null ? "0" : tab.getPluginMeta().getVersion();
        if (ApiVersion.compare(tabVersion, REQUIRED_TAB) < 0) {
            stop("UniversalAdminTAB needs TAB 6 or newer, this is TAB " + tabVersion + " - please update it, then restart the server.");
            return;
        }
        if (!tabIsRunning()) {
            stop("TAB is installed but not running - it says why further up in this log, usually because this TAB version does not "
                    + "support the server's Minecraft version. UniversalAdminTAB disables itself.");
            return;
        }
        MessageBundles.register(this, universalAdmin.get().messages(), "en_US", "de_DE");
        universalAdmin.get().extensions().register(this, new TabModule(universalAdmin.get()));
        universalAdmin.get().extensions().updatesFrom(this, "universaladmin-mc/universaladmin-tab", "universaladmin-tab-");
    }

    private void stop(String reason) {
        getLogger().severe(reason);
        getServer().getPluginManager().disablePlugin(this);
    }

    /** On a Minecraft version it does not know, TAB stays enabled as a plugin but never starts. */
    private static boolean tabIsRunning() {
        try {
            return TabAPI.getInstance() != null;
        } catch (IllegalStateException notStarted) {
            return false;
        }
    }
}
