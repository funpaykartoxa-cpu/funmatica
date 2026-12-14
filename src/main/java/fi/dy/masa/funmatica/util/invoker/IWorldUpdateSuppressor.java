package fi.dy.masa.funmatica.util.invoker;

public interface IWorldUpdateSuppressor
{
    boolean funmatica_getShouldPreventBlockUpdates();

    void funmatica_setShouldPreventBlockUpdates(boolean preventUpdates);
}
