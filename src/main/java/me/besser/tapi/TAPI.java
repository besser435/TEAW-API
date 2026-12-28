package me.besser.tapi;

import com.mojang.logging.LogUtils;
import me.besser.tapi.customStats.LongestSessionTracker;
import me.besser.tapi.database.DatabaseManager;
import me.besser.tapi.database.InsertMethods;
import me.besser.tapi.listeners.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;

@Mod(value = TAPI.MODID, dist = Dist.DEDICATED_SERVER)
public class TAPI {
    public static final String MODID = "tapi";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static String VERSION;

    public TAPI(IEventBus modEventBus, ModContainer modContainer) {
        VERSION = modContainer.getModInfo().getVersion().toString();

        NeoForge.EVENT_BUS.register(this);

        // Set up config
        modContainer.registerConfig(ModConfig.Type.COMMON, TAPIConfig.SPEC);

        // Set up database
        modEventBus.addListener(this::databaseSetup);

        // General Trackers
        NeoForge.EVENT_BUS.register(new ChatTracker());
        NeoForge.EVENT_BUS.register(new DiscordChatTracker());

        NeoForge.EVENT_BUS.register(new PlayerTracker());
        NeoForge.EVENT_BUS.register(new CombatTracker());
        NeoForge.EVENT_BUS.register(new StatTracker());

        NeoForge.EVENT_BUS.register(new ServerInfoTracker());

        // OPAC
        NeoForge.EVENT_BUS.addListener(OPACTracker::onServerTick);
        NeoForge.EVENT_BUS.addListener(OPACPartyCleanup::onServerTick);

        // Server start/stop
        NeoForge.EVENT_BUS.addListener(this::onServerStarting);
        NeoForge.EVENT_BUS.addListener(this::onServerStopped);

        // Custom stats
        NeoForge.EVENT_BUS.register(new LongestSessionTracker());


        LOGGER.info("TEAW API v{} started!", VERSION);
    }


    private void databaseSetup(final FMLCommonSetupEvent event) {
        DatabaseManager.initialize();
    }

    private void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        InsertMethods.shutdown();


        LOGGER.info("TEAW API v{} stopped!", VERSION);
    }

    private void onServerStarting(ServerStartingEvent event) {
        InsertMethods.resetOnlinePlayers();
    }
}
