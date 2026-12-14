package fi.dy.masa.funmatica.render.schematic;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import javax.annotation.Nullable;
import net.minecraft.CrashReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;

import com.google.common.collect.Lists;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import fi.dy.masa.funmatica.Funmatica;
import fi.dy.masa.funmatica.render.FunmaticaRenderer;

public class ChunkRenderWorkerFunmatica
{
    private static final Logger LOGGER = Funmatica.LOGGER;
    private final ChunkRenderDispatcherFunmatica chunkRenderDispatcher;

    public ChunkRenderWorkerFunmatica(ChunkRenderDispatcherFunmatica chunkRenderDispatcherIn)
    {
        this.chunkRenderDispatcher = chunkRenderDispatcherIn;

    }

    protected void processTask(final ChunkRenderTaskSchematic task) throws InterruptedException
    {

        task.getLock().lock();


        try
        {
            if (task.getStatus() != ChunkRenderTaskSchematic.Status.PENDING)
            {
                if (!task.isFinished())
                {
                    LOGGER.warn("Chunk render task was {} when I expected it to be pending; ignoring task", (Object) task.getStatus());
                }


                return;
            }

            task.setStatus(ChunkRenderTaskSchematic.Status.COMPILING);
        }
        finally
        {
            task.getLock().unlock();
        }

        Entity entity = Minecraft.getInstance().getCameraEntity();

        if (entity == null)
        {
            task.finish();
        }
        else
        {
            ChunkRenderTaskSchematic.Type taskType = task.getType();
	        ChunkRenderDispatcherBuffers pack = this.chunkRenderDispatcher.allocateBufferPack();
            ChunkPos cp = task.getChunkPos();
            ChunkRenderGpuUploader uploader = FunmaticaRenderer.getInstance()
                                                                .getWorldRenderer()
                                                                .getChunkRendererGpuDispatcher()
                                                                .addOrGetUploader(cp.x(), cp.z());


            if (taskType == ChunkRenderTaskSchematic.Type.REBUILD_CHUNK)
            {

                if (!uploader.isEmpty())
                {
                    uploader.clear();
                }

                task.getRenderChunk().rebuildChunk(task, pack);
            }
            else if (taskType == ChunkRenderTaskSchematic.Type.RESORT_TRANSPARENCY)
            {

                task.getRenderChunk().resortTransparency(task, pack);
            }

            task.getLock().lock();

            try
            {
                if (task.getStatus() != ChunkRenderTaskSchematic.Status.COMPILING)
                {
                    if (task.isFinished() == false)
                    {
                        LOGGER.warn("Chunk render task was {} when I expected it to be compiling; aborting task", (Object) task.getStatus());
                    }


                    return;
                }

                task.setStatus(ChunkRenderTaskSchematic.Status.UPLOADING);
            }
            finally
            {
                task.getLock().unlock();
            }


            ArrayList<ListenableFuture<Object>> futuresList = Lists.newArrayList();

            ChunkRenderDataSchematic compiledChunk = task.getChunkRenderData();







            if (taskType == ChunkRenderTaskSchematic.Type.REBUILD_CHUNK)
            {

                
                for (ChunkSectionLayer layer : ChunkRenderLayers.BLOCK_RENDER_LAYERS)
                {
                    if (compiledChunk.isBlockLayerEmpty(layer) == false)
                    {
                        

                        futuresList.add(this.chunkRenderDispatcher.uploadChunkBlocks(layer, compiledChunk, pack, uploader, task.getDistanceSq(), false));
                    }
                }

                for (OverlayRenderType type : ChunkRenderLayers.TYPES)
                {
                    if (compiledChunk.isOverlayTypeEmpty(type) == false)
                    {
                        

                        futuresList.add(this.chunkRenderDispatcher.uploadChunkOverlay(type, compiledChunk, pack, uploader, task.getDistanceSq(), false));
                    }
                }
            }
            else if (taskType == ChunkRenderTaskSchematic.Type.RESORT_TRANSPARENCY)
            {

                ChunkSectionLayer layer = ChunkSectionLayer.TRANSLUCENT;

                if (compiledChunk.isBlockLayerEmpty(layer) == false)
                {
                    

                    futuresList.add(this.chunkRenderDispatcher.uploadChunkBlocks(layer, compiledChunk, pack, uploader, task.getDistanceSq(), true));
                }

                if (compiledChunk.isOverlayTypeEmpty(OverlayRenderType.QUAD) == false)
                {
                    

                    futuresList.add(this.chunkRenderDispatcher.uploadChunkOverlay(OverlayRenderType.QUAD, compiledChunk, pack, uploader, task.getDistanceSq(), true));
                }
            }






            final ListenableFuture<List<Object>> listenablefuture = Futures.allAsList(futuresList);

            task.addFinishRunnable(new Runnable()
            {
                @Override
                public void run()
                {
                    listenablefuture.cancel(false);
                }
            });

            Futures.addCallback(listenablefuture, new FutureCallback<>()
            {
                public void onSuccess(@Nullable List<Object> list)
                {

	                ChunkRenderWorkerFunmatica.this.chunkRenderDispatcher.freeBufferPack(pack);
                    task.getLock().lock();


                    label49:
                    {
                        try
                        {
                            if (task.getStatus() == ChunkRenderTaskSchematic.Status.UPLOADING)
                            {
                                task.setStatus(ChunkRenderTaskSchematic.Status.DONE);
                                break label49;
                            }

                            if (task.isFinished() == false)
                            {
                                LOGGER.warn("Chunk render task was {} when I expected it to be uploading; aborting task", (Object) task.getStatus());
                            }
                        }
                        finally
                        {
                            task.getLock().unlock();
                        }

                        return;
                    }



                    task.getRenderChunk().updateChunkRenderData(compiledChunk);
                }

                @Override
                public void onFailure(@NotNull Throwable throwable)
                {
	                ChunkRenderWorkerFunmatica.this.chunkRenderDispatcher.freeBufferPack(pack);

                    if ((throwable instanceof CancellationException) == false && (throwable instanceof InterruptedException) == false)
                    {
                        Minecraft.getInstance().delayCrash(CrashReport.forThrowable(throwable, "Rendering Funmatica chunk"));
                    }
                }
            }, MoreExecutors.directExecutor());
        }


    }
}
