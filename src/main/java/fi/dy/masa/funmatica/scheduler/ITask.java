package fi.dy.masa.funmatica.scheduler;

import net.minecraft.util.profiling.ProfilerFiller;

public interface ITask
{
    



    String getDisplayName();

    


    void init();

    



    boolean canExecute();

    



    boolean execute(ProfilerFiller profiler);

    



    boolean shouldRemove();

    


    void stop();

    



    TaskTimer getTimer();

    



    void createTimer(int interval);
}
