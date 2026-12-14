package fi.dy.masa.funmatica;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.fabricmc.api.ModInitializer;

import fi.dy.masa.malilib.event.InitializationHandler;
import fi.dy.masa.funmatica.compat.iris.IrisCompat;
import fi.dy.masa.funmatica.compat.voxy.VoxyCompat;
import fi.dy.masa.funmatica.config.Configs;

public class Funmatica implements ModInitializer
{
    public static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    @Override
    public void onInitialize()
    {
        IrisCompat.register();
        VoxyCompat.register();
        InitializationHandler.getInstance().registerInitializationHandler(new InitHandler());
    }

    public static void debugLog(String msg, Object... args)
    {
        if (Configs.Generic.DEBUG_LOGGING.getBooleanValue() || Reference.DEBUG_MODE)
        {
            String message = "[DEBUG] "+msg;
            Funmatica.LOGGER.info(message, args);
        }
    }
}
