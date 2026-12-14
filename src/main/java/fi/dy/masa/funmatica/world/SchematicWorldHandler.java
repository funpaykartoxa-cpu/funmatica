package fi.dy.masa.funmatica.world;

import java.util.function.Supplier;
import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;

import fi.dy.masa.funmatica.Funmatica;
import fi.dy.masa.funmatica.render.IWorldSchematicRenderer;
import fi.dy.masa.funmatica.render.FunmaticaRenderer;

public class SchematicWorldHandler
{
    public static final SchematicWorldHandler INSTANCE = new SchematicWorldHandler(FunmaticaRenderer.getInstance()::getWorldRenderer);

    protected final Supplier<IWorldSchematicRenderer> rendererSupplier;
    @Nullable protected WorldSchematic world;
    @Nullable protected RegistryAccess.Frozen dynamicRegistryManager = RegistryAccess.EMPTY;

    
    public SchematicWorldHandler(Supplier<IWorldSchematicRenderer> rendererSupplier)
    {
        this.rendererSupplier = rendererSupplier;
    }

    @Nullable
    public static WorldSchematic getSchematicWorld()
    {
        return INSTANCE.getWorld();
    }

    @Nullable
    public WorldSchematic getWorld()
    {
        if (this.world == null)
        {
            this.world = createSchematicWorld(this.rendererSupplier.get());
        }

        return this.world;
    }

    public void setDynamicRegistryManager(@Nullable RegistryAccess.Frozen immutable)
    {
        if (immutable == null)
        {
            return;
        }

        this.dynamicRegistryManager = immutable;
    }

    


    public RegistryAccess getRegistryManager()
    {
        return this.dynamicRegistryManager;
    }

    public static WorldSchematic createSchematicWorld(@Nullable IWorldSchematicRenderer worldRenderer)
    {
        Level world = Minecraft.getInstance().level;

        if (world == null)
        {
            return null;
        }

        
        ClientLevel.ClientLevelData levelInfo = new ClientLevel.ClientLevelData(Difficulty.PEACEFUL, false, true);

        return new WorldSchematic(levelInfo, world.registryAccess(), world.dimensionTypeRegistration(), worldRenderer);
    }

    public void recreateSchematicWorld(boolean remove)
    {
        if (remove)
        {
            Funmatica.debugLog("Removing the schematic world...");
            if (this.world != null)
            {
                this.world.clearEntities();

                try
                {
                    this.world.close();
                }
                catch (Exception ignored) {}
            }

            this.world = null;
            FunmaticaRenderer.getInstance().onSchematicWorldChanged(null);
        }
        else
        {
            Funmatica.debugLog("(Re-)creating the schematic world...");
            @Nullable IWorldSchematicRenderer worldRenderer = this.world != null ? this.world.worldRenderer : FunmaticaRenderer.getInstance().resetWorldRenderer();
            
            this.world = createSchematicWorld(worldRenderer);
            Funmatica.debugLog("Schematic world (re-)created: {}", this.world);
        }

        FunmaticaRenderer.getInstance().onSchematicWorldChanged(this.world);
    }
}
