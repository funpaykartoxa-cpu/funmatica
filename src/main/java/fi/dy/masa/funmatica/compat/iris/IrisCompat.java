package fi.dy.masa.funmatica.compat.iris;

import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.api.v0.IrisProgram;

import fi.dy.masa.malilib.MaLiLibFabricData;
import fi.dy.masa.malilib.compat.ModIds;
import fi.dy.masa.funmatica.Funmatica;
import fi.dy.masa.funmatica.render.FunmaticaPipelines;

public class IrisCompat
{
	private static boolean isIrisLoaded = false;
	private static String irisVersion = "";

	public static void register()
	{
		if (MaLiLibFabricData.ALL_MOD_VERSIONS.containsKey(ModIds.iris))
		{
			irisVersion = MaLiLibFabricData.ALL_MOD_VERSIONS.get(ModIds.iris);
			isIrisLoaded = true;
		}

		Funmatica.LOGGER.info("Iris: [{}]", isIrisLoaded ? irisVersion : "N/F");
	}

	public static boolean hasIris()
	{
		return isIrisLoaded;
	}

	public static boolean isShaderActive()
	{
		if (hasIris())
		{
			return IrisApi.getInstance().isShaderPackInUse();
		}

		return false;
	}

	public static boolean isShadowPassActive()
	{
		if (hasIris())
		{
			return IrisApi.getInstance().isRenderingShadowPass();
		}

		return false;
	}

	public static void registerPipelines()
	{
		if (hasIris())
		{
			Funmatica.LOGGER.info("Assigning Funmatica Pipelines to Iris Programs:");

			
			IrisApi.getInstance().assignPipeline(FunmaticaPipelines.LEGACY_SOLID_TERRAIN, IrisProgram.TERRAIN_SOLID);
			IrisApi.getInstance().assignPipeline(FunmaticaPipelines.LEGACY_WIREFRAME, IrisProgram.LINES);
			IrisApi.getInstance().assignPipeline(FunmaticaPipelines.LEGACY_CUTOUT_TERRAIN, IrisProgram.TERRAIN_CUTOUT);

			
			IrisApi.getInstance().assignPipeline(FunmaticaPipelines.LEGACY_SOLID_TERRAIN_OFFSET, IrisProgram.TERRAIN_SOLID);
			IrisApi.getInstance().assignPipeline(FunmaticaPipelines.LEGACY_WIREFRAME_OFFSET, IrisProgram.LINES);
			IrisApi.getInstance().assignPipeline(FunmaticaPipelines.LEGACY_CUTOUT_TERRAIN_OFFSET, IrisProgram.TERRAIN_CUTOUT);

			
			IrisApi.getInstance().assignPipeline(FunmaticaPipelines.LEGACY_TRANSLUCENT, IrisProgram.TRANSLUCENT);
			IrisApi.getInstance().assignPipeline(FunmaticaPipelines.LEGACY_TRANSLUCENT_OFFSET, IrisProgram.TRANSLUCENT);
		}
	}
}