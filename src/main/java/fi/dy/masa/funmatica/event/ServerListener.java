package fi.dy.masa.funmatica.event;

import fi.dy.masa.malilib.interfaces.IServerListener;
import net.minecraft.client.server.IntegratedServer;
import fi.dy.masa.funmatica.data.DataManager;

public class ServerListener implements IServerListener
{
    @Override
    public void onServerIntegratedSetup(IntegratedServer server)
    {
        DataManager.getInstance().setHasIntegratedServer(true);
    }
}
