package fi.dy.masa.funmatica.interfaces;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import com.google.gson.JsonObject;

import fi.dy.masa.malilib.util.data.tag.CompoundData;
import fi.dy.masa.funmatica.schematic.FunmaticaSchematic;
import fi.dy.masa.funmatica.schematic.placement.SchematicPlacement;
import fi.dy.masa.funmatica.schematic.placement.SchematicPlacementEventHandler;
import fi.dy.masa.funmatica.schematic.placement.SubRegionPlacement;




public interface ISchematicPlacementEventListener
{
    



    default void onPlacementInit(SchematicPlacement placement) {}

    



    default void onSubRegionInit(SubRegionPlacement subRegion) {}

    








    default void onPlacementCreateFor(SchematicPlacement placement, FunmaticaSchematic schematic, BlockPos origin, String name, boolean enabled, boolean enableRender) {}

    





    default void onPlacementCreateForConversion(SchematicPlacement placement, FunmaticaSchematic schematic, BlockPos origin) {}

    








    default void onPlacementCreateFromJson(SchematicPlacement placement, FunmaticaSchematic schematic, BlockPos origin, String name, Rotation rotation, Mirror mirror, boolean enabled, boolean enableRender, JsonObject obj) {}

    









    @Deprecated(forRemoval = true)
    default void onPlacementCreateFromNbt(SchematicPlacement placement, FunmaticaSchematic schematic, BlockPos origin, String name, Rotation rotation, Mirror mirror, boolean enabled, boolean enableRender, CompoundTag nbt) {}

    








    default void onPlacementCreateFromData(SchematicPlacement placement, FunmaticaSchematic schematic, BlockPos origin, String name, Rotation rotation, Mirror mirror, boolean enabled, boolean enableRender, CompoundData nbt) {}

    




    default void onSavePlacementToJson(SchematicPlacement placement, JsonObject json) {}

    






    @Deprecated(forRemoval = true)
    default void onSavePlacementToNbt(SchematicPlacement placement, CompoundTag nbt) {}

    





    default void onSavePlacementToData(SchematicPlacement placement, CompoundData nbt) {}

    







    default void onSubRegionCreateFromJson(SubRegionPlacement subRegion, BlockPos origin, String name, Rotation rotation, Mirror mirror, boolean enabled, boolean enableRender, JsonObject obj) {}

    




    default void onSaveSubRegionToJson(SubRegionPlacement subRegion, JsonObject json) {}

    




    default void onToggleLocked(SchematicPlacement placement, boolean toggle) {}

    




    default void onSetEnabled(SchematicPlacement placement, boolean toggle) {}

    




    default void onSetRender(SchematicPlacement placement, boolean toggle) {}

    




    default void onSetName(SchematicPlacement placement, String name) {}

    




    default void onSetOrigin(SchematicPlacement placement, BlockPos origin) {}

    




    default void onSetMirror(SchematicPlacement placement, Mirror mirror) {}

    




    default void onSetRotation(SchematicPlacement placement, Rotation rotation) {}

    



    default void onPlacementReset(SchematicPlacement placement) {}

    




    default void onSetSubRegionEnabled(SubRegionPlacement subRegion, boolean toggle) {}

    




    default void onSetSubRegionRender(SubRegionPlacement subRegion, boolean toggle) {}

    




    default void onSetSubRegionOrigin(SubRegionPlacement subRegion, BlockPos origin) {}

    




    default void onSetSubRegionMirror(SubRegionPlacement subRegion, Mirror mirror) {}

    




    default void onSetSubRegionRotation(SubRegionPlacement subRegion, Rotation rotation) {}

    



    default void onSubRegionReset(SubRegionPlacement subRegion) {}

    





    default void onPlacementSelected(@Nullable SchematicPlacement prevPlacement, @Nullable SchematicPlacement selected) {}

    



    void onPlacementAdded(SchematicPlacement placement);

    



    void onPlacementRemoved(SchematicPlacement placement);

    



    default void onPlacementUpdated(SchematicPlacement placement) {}
}
