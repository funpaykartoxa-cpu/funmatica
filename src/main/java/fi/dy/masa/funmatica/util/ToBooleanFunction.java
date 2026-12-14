package fi.dy.masa.funmatica.util;

@FunctionalInterface
public interface ToBooleanFunction<R>
{
    boolean applyAsBoolean(R value);
}
