package fi.dy.masa.funmatica.schematic.placement;

import java.util.concurrent.atomic.AtomicBoolean;

import fi.dy.masa.malilib.interfaces.IThreadDaemonExecutor;
import fi.dy.masa.malilib.util.MathUtils;
import fi.dy.masa.funmatica.Funmatica;

public class PlacementManagerDaemonExecutor implements IThreadDaemonExecutor<PlacementManagerTask>
{
	private final AtomicBoolean running = new AtomicBoolean(true);
	private final AtomicBoolean paused = new AtomicBoolean(false);
	private final long sleepTime;
	private final float sleepDelay;
	private final long maxTicks;
	private long lastTaskTime;
	private long ticks;

	public PlacementManagerDaemonExecutor()
	{
		this(1800000L);  
	}

	public PlacementManagerDaemonExecutor(long sleepTime)
	{
		this.sleepTime = MathUtils.clamp(sleepTime, 60000L, Long.MAX_VALUE); 
		this.sleepDelay = 0.75F;        
		this.maxTicks = 64L;            
		this.ticks = 0L;
	}

	@Override
	public boolean isRunning()
	{
		return this.running.get();
	}

	@Override
	public boolean isPaused()
	{
		return this.paused.get();
	}

	@Override
	public void start()
	{
		if (PlacementManagerDaemonHandler.INSTANCE.isForceStop())
		{
			this.stop();
			return;
		}

		if (!this.isRunning())
		{
			Funmatica.debugLog("Executor: Starting");
			if (this.isPaused())
			{
				this.paused.set(false);
			}

			this.run();
		}
	}

	@Override
	public void interrupt(InterruptedException interrupt)
	{
		Funmatica.debugLog("Executor: Interrupt Signal: {}",
		                        interrupt.getLocalizedMessage() != null
		                        ? interrupt.getLocalizedMessage()  
		                        : "received interrupt signal");
		if (this.isPaused() || !this.isRunning())
		{
			this.resume();
		}
	}

	@Override
	public void pause()
	{
		Funmatica.debugLog("Executor: Pausing");
		this.paused.set(true);
	}

	@Override
	public void resume()
	{
		if (PlacementManagerDaemonHandler.INSTANCE.isForceStop())
		{
			this.stop();
			return;
		}

		if (this.isPaused())
		{
			Funmatica.debugLog("Executor: Paused; Resuming");
			this.paused.set(false);
		}

		this.start();
	}

	@Override
	public void stop()
	{
		Funmatica.debugLog("Executor: Stopping");
		if (!this.isPaused())
		{
			this.paused.set(true);
		}
		if (this.isRunning())
		{
			this.running.set(false);
		}
	}

	@Override
	public long sleepTime()
	{
		return this.sleepTime;
	}

	@Override
	public String getName()
	{
		return PlacementManagerDaemonHandler.INSTANCE.getName();
	}

	@Override
	public boolean hasTasks()
	{
		return PlacementManagerDaemonHandler.INSTANCE.hasActiveTasks();
	}

	@Override
	public void run()
	{
		if (!this.isCorrectThread()) { return; }

		if (PlacementManagerDaemonHandler.INSTANCE.isForceStop())
		{
			this.stop();
			return;
		}

		this.running.set(true);

		this.lastTaskTime = System.currentTimeMillis();
		this.ticks = 0L;
		Funmatica.debugLog("Executor: Running: [{}/{}]", this.isRunning(), this.isPaused());

		while (this.isRunning())
		{
			if (this.isPaused() && this.hasTasks())
			{
				this.resume();
			}
			else if (!this.isPaused() && this.loopSafe())
			{
				this.paused.set(true);
				this.ticks = 0L;
				this.sleep();
				
			}

			if (PlacementManagerDaemonHandler.INSTANCE.isForceStop())
			{
				this.stop();
				return;
			}
		}

		Funmatica.debugLog("Executor: Stopped: [{}/{}]", this.isRunning(), this.isPaused());
	}

	@Override
	public boolean loopSafe()
	{
		this.ticks++;

		try
		{
			PlacementManagerTask task = this.takeNextTask();

			if (task != null)
			{
				this.processTask(task);
				this.lastTaskTime = System.currentTimeMillis();
			}
		}
		catch (InterruptedException e)
		{
			this.interrupt(e);
		}
		catch (Exception err)
		{
			Funmatica.debugLog("PlacementManagerDaemonExecutor#loopSafe: Exception: {}", err.getLocalizedMessage());
		}

		return this.shouldPause();
	}

	@Override
	public boolean shouldPause()
	{
		if (this.hasTasks()) { return false; }
		if (this.ticks > this.maxTicks) { return true; }
		return this.checkTaskTime();
	}

	private boolean checkTaskTime()
	{
		return (System.currentTimeMillis() - this.lastTaskTime) > (this.sleepDelay * 1000L);
	}

	private PlacementManagerTask takeNextTask() throws InterruptedException
	{
		return PlacementManagerDaemonHandler.INSTANCE.getNextTask();
	}

	@Override
	public void processTask(PlacementManagerTask task) throws InterruptedException
	{
		task.run();
	}
}
