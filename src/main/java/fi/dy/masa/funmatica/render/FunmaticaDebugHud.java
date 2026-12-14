package fi.dy.masa.funmatica.render;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.util.StringUtils;
import fi.dy.masa.malilib.util.game.DebugHudUtils;
import fi.dy.masa.funmatica.Reference;
import fi.dy.masa.funmatica.config.Configs;
import fi.dy.masa.funmatica.data.DataManager;
import fi.dy.masa.funmatica.schematic.placement.PlacementManagerDaemonHandler;
import fi.dy.masa.funmatica.util.DebugHudMode;
import fi.dy.masa.funmatica.util.EntityUtils;
import fi.dy.masa.funmatica.world.SchematicWorldHandler;
import fi.dy.masa.funmatica.world.WorldSchematic;

public class FunmaticaDebugHud implements DebugScreenEntry
{
	public static final Identifier FUNMATICA_DEBUG = Identifier.fromNamespaceAndPath(Reference.MOD_ID, "funmatica_renderer");
	public static final Identifier SECTION_ID = Identifier.withDefaultNamespace(Reference.MOD_ID);
	public static final FunmaticaDebugHud INSTANCE = new FunmaticaDebugHud();
	private boolean left;

	private FunmaticaDebugHud()
	{
		this.left = true;
	}

	public DebugHudMode getMode()
	{
		return (DebugHudMode) Configs.Generic.DEBUG_HUD_MODE.getOptionListValue();
	}

	public void checkConfig()
	{
		Minecraft mc = Minecraft.getInstance();
		if (mc.debugEntries == null) return;

		if (this.getMode() == DebugHudMode.VANILLA)
		{
			DebugHudUtils.register(FUNMATICA_DEBUG, FunmaticaDebugHud.INSTANCE);
		}
		else if (this.getMode() != DebugHudMode.VANILLA)
		{
			DebugHudUtils.unregister(FUNMATICA_DEBUG);
		}
	}

	public boolean isLeft()
	{
		return this.left;
	}

	public void toggleRight()
	{
		this.left = false;
	}

	public void toggleLeft()
	{
		this.left = true;
	}

	@Override
	public void display(@Nonnull DebugScreenDisplayer lines, @Nullable Level world, @Nullable LevelChunk clientChunk, @Nullable LevelChunk chunk)
	{
		if (this.getMode() == DebugHudMode.NONE)
		{
			return;
		}

		List<String> list = FunmaticaDebugHud.INSTANCE.getDebugLines();

		if (!list.isEmpty())
		{
			lines.addToGroup(SECTION_ID, list);
		}
	}

	@Override
	public boolean isAllowed(boolean reducedDebugInfo)
	{
		return true;
	}

	public List<String> getDebugLines()
	{
		WorldSchematic worldSchematic = SchematicWorldHandler.getSchematicWorld();
		List<String> list = new ArrayList<>();
		String pre = GuiBase.TXT_GOLD;
		String red = GuiBase.TXT_RED;
		String rst = GuiBase.TXT_RST;

		if (worldSchematic != null)
		{
			
			Pair<String, String> pair = EntityUtils.getEntityDebug();

			IWorldSchematicRenderer renderer = FunmaticaRenderer.getInstance().getWorldRenderer();
			String str = this.getWorldDebug(worldSchematic);
			String pmStr = PlacementManagerDaemonHandler.INSTANCE.getDebugString();

			if (this.isLeft())
			{
				list.add(String.format("%s[Funmatica]%s %s",
				                       pre, rst,
				                       renderer.getDebugInfoRenders()
				));

				if (Configs.Generic.DEBUG_HUD_WORLD.getBooleanValue())
				{
					list.add(String.format("%s[Funmatica]%s %s %s",
					                       pre, rst,
					                       renderer.getDebugInfoEntities(),
					                       str
					));
				}

				if (Configs.Generic.DEBUG_HUD_PM_THREADS.getBooleanValue())
				{
					list.add(String.format("%s[Funmatica]%s %s",
					                       pre, rst,
					                       pmStr
					));
				}

				if (!pair.getLeft().isEmpty())
				{
					list.add(String.format("%s[%s]%s %s",
					                       pre, pair.getLeft(),
					                       rst, pair.getRight()
					));
				}
			}
			else
			{
				list.add(String.format("%s %s[Funmatica]%s",
				                       renderer.getDebugInfoRenders(),
				                       rst+pre, rst
				));

				if (Configs.Generic.DEBUG_HUD_WORLD.getBooleanValue())
				{
					list.add(String.format("%s %s %s[Funmatica]%s",
					                       renderer.getDebugInfoEntities(),
					                       str,
					                       rst + pre, rst
					));
				}

				if (Configs.Generic.DEBUG_HUD_PM_THREADS.getBooleanValue())
				{
					list.add(String.format("%s %s[Funmatica]%s",
					                       pmStr,
					                       pre, rst
					));
				}

				if (!pair.getLeft().isEmpty())
				{
					list.add(String.format("%s %s[%s]%s",
					                       pair.getRight(),
					                       rst+pre, pair.getLeft(),
					                       rst
					));
				}
			}
		}
		else
		{
			
			if (this.isLeft())
			{
				list.add(String.format("%s[Funmatica]%s %s",
				                       pre, rst+red,
				                       StringUtils.translate("funmatica.gui.message.debug_hud.not_loaded")
				));
			}
			else
			{
				list.add(String.format("%s%s %s[Funmatica]%s",
				                       red,
				                       StringUtils.translate("funmatica.gui.message.debug_hud.not_loaded"),
				                       rst+pre, rst
				));

			}
		}

		return list;
	}

	private @NonNull String getWorldDebug(WorldSchematic worldSchematic)
	{
		String str;

		if (Reference.DEBUG_MODE)
		{
			str = String.format("[%s] // TE: %02d C: %02d, CT: %02d, CV: %02d",
			                    worldSchematic.getEntityDebug(),
			                    worldSchematic.getChunkSource().getTileEntityCount(),
			                    worldSchematic.getChunkSource().getLoadedChunksCount(),
			                    DataManager.getSchematicPlacementManager().getTouchedChunksCount(),
			                    DataManager.getSchematicPlacementManager().getLastVisibleChunksCount()
			);
		}
		else
		{
			str = String.format("E: %02d TE: %02d C: %02d, CT: %02d, CV: %02d",
			                    worldSchematic.getRegularEntityCount(),
			                    worldSchematic.getChunkSource().getTileEntityCount(),
			                    worldSchematic.getChunkSource().getLoadedChunksCount(),
			                    DataManager.getSchematicPlacementManager().getTouchedChunksCount(),
			                    DataManager.getSchematicPlacementManager().getLastVisibleChunksCount()
			);
		}

		return str;
	}
}
