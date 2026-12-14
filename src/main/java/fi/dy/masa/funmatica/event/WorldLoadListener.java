package fi.dy.masa.funmatica.event;

import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.datafix.fixes.BlockStateData;

import fi.dy.masa.malilib.interfaces.IWorldLoadListener;
import fi.dy.masa.funmatica.Funmatica;
import fi.dy.masa.funmatica.compat.jade.JadeCompat;
import fi.dy.masa.funmatica.config.Configs;
import fi.dy.masa.funmatica.data.CachedTagManager;
import fi.dy.masa.funmatica.data.DataManager;
import fi.dy.masa.funmatica.data.EntityDataManager;
import fi.dy.masa.funmatica.materials.MaterialCache;
import fi.dy.masa.funmatica.render.FunmaticaDebugHud;
import fi.dy.masa.funmatica.render.FunmaticaRenderer;
import fi.dy.masa.funmatica.schematic.conversion.SchematicConversionMaps;
import fi.dy.masa.funmatica.schematic.placement.TemporaryWorldManager;
import fi.dy.masa.funmatica.util.ItemUtils;
import fi.dy.masa.funmatica.world.SchematicWorldHandler;

public class WorldLoadListener implements IWorldLoadListener
{
    @Override
    public void onWorldLoadImmutable(RegistryAccess.Frozen immutable)
    {
        
        SchematicWorldHandler.INSTANCE.setDynamicRegistryManager(immutable);
    }

    @Override
    public void onWorldLoadPre(@Nullable ClientLevel worldBefore, @Nullable ClientLevel worldAfter, Minecraft mc)
    {
        
        if (worldBefore != null)
        {
            DataManager.save();
        }
        if (worldAfter != null)
        {
            MaterialCache.getInstance().clearCache();
            ItemUtils.clearCache();
            JadeCompat.checkForJade();
            EntityDataManager.getInstance().onWorldPre();
            DataManager.getInstance().onWorldPre(worldAfter.registryAccess());
        }
    }

    @Override
    public void onWorldLoadPost(@Nullable ClientLevel worldBefore, @Nullable ClientLevel worldAfter, Minecraft mc)
    {
        SchematicWorldHandler.INSTANCE.recreateSchematicWorld(worldAfter == null);
        DataManager.getInstance().reset(worldAfter == null);
        EntityDataManager.getInstance().reset(worldAfter == null);
        TemporaryWorldManager.INSTANCE.reset();

        if (worldAfter != null)
        {
            Funmatica.debugLog("onWorldLoadPost(): Init BlockStateFlattening DataFixer [Test: {}]", BlockStateData.upgradeBlock("minecraft:air"));
            SchematicConversionMaps.computeMaps();
            Configs.checkBaseLanguage();
            DataManager.load();
            EntityDataManager.getInstance().onWorldJoin();
            CachedTagManager.startCache();
	        FunmaticaDebugHud.INSTANCE.checkConfig();
            DataManager.getSchematicPlacementManager().onWorldJoin();
            FunmaticaRenderer.getInstance().updateConfigState();
        }
        else
        {
            TemporaryWorldManager.INSTANCE.clear();
            DataManager.clear();
        }
    }
}
