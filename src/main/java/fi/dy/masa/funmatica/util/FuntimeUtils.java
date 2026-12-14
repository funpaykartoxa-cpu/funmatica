package fi.dy.masa.funmatica.util;

import java.util.Locale;
import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

import fi.dy.masa.malilib.gui.Message.MessageType;
import fi.dy.masa.malilib.util.InfoUtils;

public final class FuntimeUtils
{
    private static final String[] BANNED_HOSTS = {
            "funtime.su",
            "play.funtime.su",
            "play2.funtime.su",
            "mc.funtime.su",
            "tcpshield.funtime.su",
            "tcpshield-ovh.funtime.su",
            "connect.funtime.su",
            "tt.funtime.su",
            "mcfuntime.su",
            "funtime.me",
            "tcpshield.funtime.me",
            "funtime.sh",
            "tchp.funtime.sh",
            "test-tcp.funtime.sh",
    };

    private static final String[] BANNED_IP_PREFIXES = {
            "85.155.227.",
    };

    private static final String[] BANNED_IPS = {
            "85.155.227.9",
            "85.155.227.65",
            "85.155.227.66",
            "185.178.208.138",
            "195.18.27.110",
            "50.114.4.194",
            "50.114.4.195",
            "50.114.4.196",
            "57.128.235.119",
    };

    private FuntimeUtils()
    {
    }

    public static boolean isFuntimeServer()
    {
        ServerData server = Minecraft.getInstance().getCurrentServer();

        return server != null && isFuntimeAddress(server.ip);
    }

    public static boolean isFuntimeAddress(@Nullable String address)
    {
        if (address == null)
        {
            return false;
        }

        String host = address.trim().toLowerCase(Locale.ROOT);

        if (host.isEmpty())
        {
            return false;
        }

        if (host.startsWith("["))
        {
            int end = host.indexOf(']');

            if (end > 0)
            {
                host = host.substring(1, end);
            }
        }
        else
        {
            int colon = host.indexOf(':');

            if (colon > 0)
            {
                host = host.substring(0, colon);
            }
        }

        for (String banned : BANNED_IPS)
        {
            if (host.equals(banned))
            {
                return true;
            }
        }

        for (String prefix : BANNED_IP_PREFIXES)
        {
            if (host.startsWith(prefix))
            {
                return true;
            }
        }

        for (String banned : BANNED_HOSTS)
        {
            if (host.equals(banned) || host.endsWith("." + banned))
            {
                return true;
            }
        }

        return false;
    }

    public static void showSaveBlockedMessage()
    {
        InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "funmatica.message.error.funtime_save_blocked");
    }
}
