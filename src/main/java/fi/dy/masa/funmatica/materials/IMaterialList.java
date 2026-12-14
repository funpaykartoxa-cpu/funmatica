package fi.dy.masa.funmatica.materials;

import java.util.List;
import fi.dy.masa.funmatica.util.BlockInfoListType;

public interface IMaterialList
{
    BlockInfoListType getMaterialListType();

    void setMaterialListEntries(List<MaterialListEntry> list);
}
