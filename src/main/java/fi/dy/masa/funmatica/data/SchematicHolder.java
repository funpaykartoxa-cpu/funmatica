package fi.dy.masa.funmatica.data;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import javax.annotation.Nullable;

import fi.dy.masa.funmatica.Funmatica;
import fi.dy.masa.funmatica.schematic.FunmaticaSchematic;
import fi.dy.masa.funmatica.util.FileType;

public class SchematicHolder
{
    private static final SchematicHolder INSTANCE = new SchematicHolder();
    private final List<FunmaticaSchematic> schematics = new ArrayList<>();

    public static SchematicHolder getInstance()
    {
        return INSTANCE;
    }

    public void clearLoadedSchematics()
    {
        this.schematics.clear();
    }

    @Nullable
    public FunmaticaSchematic getOrLoad(Path file)
    {
		if (file == null || !Files.exists(file) || !Files.isReadable(file))
		{
			Funmatica.LOGGER.warn("SchematicHolder#getOrLoad(): file is NULL or is unreadable; please correct this when attempting to load files.");
			return null;
		}

		for (FunmaticaSchematic schematic : this.schematics)
        {
            if (file.equals(schematic.getFile()))
            {
                return schematic;
            }
        }

        FileType type = FileType.fromFile(file);
        FunmaticaSchematic schematic = FunmaticaSchematic.createFromFile(file.getParent(), file.getFileName().toString(), type);

        if (schematic != null)
        {
            this.schematics.add(schematic);
        }

        return schematic;
    }

    public void addSchematic(FunmaticaSchematic schematic, boolean allowDuplicates)
    {
        if (allowDuplicates || this.schematics.contains(schematic) == false)
        {
            if (allowDuplicates == false && schematic.getFile() != null)
            {
                for (FunmaticaSchematic tmp : this.schematics)
                {
                    if (schematic.getFile().equals(tmp.getFile()))
                    {
                        return;
                    }
                }
            }

            this.schematics.add(schematic);
        }
    }

    public boolean removeSchematic(FunmaticaSchematic schematic)
    {
        if (this.schematics.remove(schematic))
        {
            DataManager.getSchematicPlacementManager().removeAllPlacementsOfSchematic(schematic);
            return true;
        }

        return false;
    }

    public Collection<FunmaticaSchematic> getAllSchematics()
    {
        return this.schematics;
    }
}
