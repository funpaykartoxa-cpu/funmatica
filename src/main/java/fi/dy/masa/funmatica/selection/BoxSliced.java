package fi.dy.masa.funmatica.selection;

import net.minecraft.core.Direction;

public class BoxSliced extends Box
{
    private Direction sliceDirection = Direction.EAST;
    private int sliceStart = 0;
    private int sliceEnd = 1;
    private int sliceCount;

    public Direction getSliceDirection()
    {
        return sliceDirection;
    }

    



    public int getSliceStart()
    {
        return sliceStart;
    }

    



    public int getSliceEnd()
    {
        return sliceEnd;
    }

    public int getSliceCount()
    {
        return sliceCount;
    }

    public int getMaxSliceLength()
    {
	    return switch (this.sliceDirection.getAxis())
	    {
		    case X -> this.getSize().getX();
		    case Y -> this.getSize().getY();
		    case Z -> this.getSize().getZ();
		    default -> 1;
	    };
    }

    public void setSliceDirection(Direction sliceDirection)
    {
        this.sliceDirection = sliceDirection;
    }

    public void setSliceStart(int sliceStart)
    {
        this.sliceStart = Math.min(sliceStart, this.getMaxSliceLength() - 1);
    }

    public void setSliceEnd(int sliceEnd)
    {
        this.sliceEnd = Math.min(sliceEnd, this.getMaxSliceLength());
    }

    public void setSliceCount(int sliceCount)
    {
        this.sliceCount = sliceCount;
    }
}
