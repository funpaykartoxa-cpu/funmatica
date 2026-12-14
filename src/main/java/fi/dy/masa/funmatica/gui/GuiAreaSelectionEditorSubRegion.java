package fi.dy.masa.funmatica.gui;

import javax.annotation.Nullable;

import fi.dy.masa.malilib.gui.GuiTextFieldGeneric;
import fi.dy.masa.malilib.gui.wrappers.TextFieldType;
import fi.dy.masa.malilib.util.StringUtils;
import fi.dy.masa.funmatica.selection.AreaSelection;
import fi.dy.masa.funmatica.selection.Box;
import fi.dy.masa.funmatica.util.PositionUtils.Corner;

public class GuiAreaSelectionEditorSubRegion extends GuiAreaSelectionEditorSimple
{
    protected final Box box;

    public GuiAreaSelectionEditorSubRegion(AreaSelection selection, Box box)
    {
        super(selection);

        this.box = box;
        this.title = StringUtils.translate("funmatica.gui.title.area_editor_sub_region");
    }

    @Override
    protected void createSelectionEditFields()
    {
        
    }

    @Override
    protected int addSubRegionFields(int x, int y)
    {
        x = 12;
        y = 24;
        String label = StringUtils.translate("funmatica.gui.label.area_editor.box_name");
        this.addLabel(x, y, -1, 16, 0xFFFFFFFF, label);
        y += 13;

        int width = 202;
        this.textFieldBoxName = new GuiTextFieldGeneric(x, y + 2, width, 16, this.font);
        this.textFieldBoxName.setValueWrapper(this.getBox().getName());
        this.addTextField(this.textFieldBoxName, new TextFieldListenerDummy(), TextFieldType.STRING);
        this.createButton(x + width + 4, y, -1, ButtonListener.Type.SET_BOX_NAME);
        y += 20;

        x = 12;
        width = 68;

        this.createCoordinateInputs(x, y, width, Corner.CORNER_1);
        x += width + 42;
        this.createCoordinateInputs(x, y, width, Corner.CORNER_2);
        x += width + 42;

        return y;
    }

    @Override
    @Nullable
    protected Box getBox()
    {
        return this.box;
    }

    @Override
    protected void renameSubRegion()
    {
        String oldName = this.box.getName();
        String newName = this.textFieldBoxName.getValueWrapper();
        this.selection.renameSubRegionBox(oldName, newName);
    }

    @Override
    protected void createOrigin()
    {
    }
}
