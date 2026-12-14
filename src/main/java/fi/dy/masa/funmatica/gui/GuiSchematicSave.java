package fi.dy.masa.funmatica.gui;

import java.nio.file.Files;
import java.nio.file.Path;
import javax.annotation.Nullable;
import org.jspecify.annotations.NonNull;

import net.minecraft.client.Minecraft;
import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.gui.Message.MessageType;
import fi.dy.masa.malilib.gui.button.ButtonBase;
import fi.dy.masa.malilib.gui.button.IButtonActionListener;
import fi.dy.masa.malilib.interfaces.ICompletionListener;
import fi.dy.masa.malilib.interfaces.IStringConsumer;
import fi.dy.masa.malilib.util.FileNameUtils;
import fi.dy.masa.malilib.util.FileUtils;
import fi.dy.masa.malilib.util.GuiUtils;
import fi.dy.masa.malilib.util.StringUtils;
import fi.dy.masa.funmatica.config.Configs;
import fi.dy.masa.funmatica.data.DataManager;
import fi.dy.masa.funmatica.scheduler.TaskScheduler;
import fi.dy.masa.funmatica.scheduler.tasks.TaskSaveSchematic;
import fi.dy.masa.funmatica.schematic.FunmaticaSchematic;
import fi.dy.masa.funmatica.selection.AreaSelection;
import fi.dy.masa.funmatica.selection.SelectionManager;
import fi.dy.masa.funmatica.util.FuntimeUtils;

public class GuiSchematicSave extends GuiSchematicSaveBase implements ICompletionListener
{
    protected final SelectionManager selectionManager;

    public GuiSchematicSave()
    {
        this(null);
    }

    public GuiSchematicSave(@Nullable FunmaticaSchematic schematic)
    {
        super(schematic);

        if (schematic != null)
        {
            this.title = StringUtils.translate("funmatica.gui.title.save_schematic_from_memory");
        }
        else
        {
            this.title = StringUtils.translate("funmatica.gui.title.create_schematic_from_selection");
        }

        this.selectionManager = DataManager.getSelectionManager();

        AreaSelection area = this.selectionManager.getCurrentSelection();

        if (area != null)
        {
            this.defaultText = FileNameUtils.generateSafeFileName(area.getName());

            if (Configs.Generic.GENERATE_LOWERCASE_NAMES.getBooleanValue())
            {
                this.defaultText = FileNameUtils.generateSimpleSafeFileName(this.defaultText);
            }
        }
    }

    @Override
    public String getBrowserContext()
    {
        return "schematic_save";
    }

    @Override
    public Path getDefaultDirectory()
    {
        return DataManager.getSchematicsBaseDirectory();
    }

    @Override
    protected IButtonActionListener createButtonListener(ButtonType type)
    {
        return new ButtonListener(type, this.selectionManager, this);
    }

    @Override
    public void onTaskCompleted()
    {
        if (this.mc.isSameThread())
        {
            this.refreshList();
        }
        else
        {
            this.mc.execute(GuiSchematicSave.this::refreshList);
        }
    }

    private void refreshList()
    {
        if (GuiUtils.getCurrentScreen() == this)
        {
            this.getListWidget().refreshEntries();
            this.getListWidget().clearSchematicMetadataCache();
        }
    }

    private record ButtonListener(ButtonType type, SelectionManager selectionManager, GuiSchematicSave gui)
            implements IButtonActionListener
    {
        @Override
        public void actionPerformedWithButton(ButtonBase button, int mouseButton)
        {
            if (this.gui.getListWidget() == null)
            {
                return;
            }
            if (this.type == ButtonType.SAVE)
            {
                if (FuntimeUtils.isFuntimeServer())
                {
                    FuntimeUtils.showSaveBlockedMessage();
                    return;
                }

                Path dir = this.gui.getListWidget().getCurrentDirectory();
                String fileName = FileNameUtils.generateSimpleUnicodeSafeFileName(this.gui.getTextFieldText());

                if (FileNameUtils.doesFileNameContainIllegalCharacters(fileName))
                {
                    fileName = FileNameUtils.generateSafeFileName(fileName);
                }

                if (!Files.isDirectory(dir))
                {
                    this.gui.addMessage(MessageType.ERROR, "funmatica.error.schematic_save.invalid_directory", dir.toAbsolutePath());
                    return;
                }

                if (fileName.isEmpty())
                {
                    this.gui.addMessage(MessageType.ERROR, "funmatica.error.schematic_save.invalid_schematic_name", fileName);
                    return;
                }

                
                if (this.gui.schematic != null)
                {
                    FunmaticaSchematic schematic = this.gui.schematic;

                    if (schematic.writeToFile(dir, fileName, GuiBase.isShiftDown()))
                    {
                        schematic.getMetadata().clearModifiedSinceSaved();
                        this.gui.getListWidget().refreshEntries();
                        this.gui.addMessage(MessageType.SUCCESS, "funmatica.message.schematic_saved_as", fileName);
                    }
                }
                else
                {
                    AreaSelection area = this.selectionManager.getCurrentSelection();

                    if (area != null)
                    {
                        boolean overwrite = GuiBase.isShiftDown();
                        String fileNameTmp = fileName;

                        
                        if (fileNameTmp.endsWith(FunmaticaSchematic.FILE_EXTENSION) == false)
                        {
                            fileNameTmp += FunmaticaSchematic.FILE_EXTENSION;
                        }

                        if (FileUtils.canWriteToFileAsPath(dir, fileNameTmp, overwrite) == false)
                        {
                            this.gui.addMessage(MessageType.ERROR, "funmatica.error.schematic_write_to_file_failed.exists", fileNameTmp);
                            return;
                        }

                        String author = this.gui.mc.player.getName().getString();
                        FunmaticaSchematic.SchematicSaveInfo info = this.getSchematicSaveInfo();
                        FunmaticaSchematic schematic = FunmaticaSchematic.createEmptySchematic(area, author);
                        TaskSaveSchematic task = new TaskSaveSchematic(dir, fileName, schematic, area, info, overwrite);
                        task.setCompletionListener(this.gui);
                        TaskScheduler.getServerInstanceIfExistsOrClient().scheduleTask(task, 10);
                        this.gui.addMessage(MessageType.INFO, "funmatica.message.schematic_save_task_created");
                    }
                    else
                    {
                        this.gui.addMessage(MessageType.ERROR, "funmatica.message.error.schematic_save_no_area_selected");
                    }
                }
            }
        }

        private FunmaticaSchematic.@NonNull SchematicSaveInfo getSchematicSaveInfo()
        {
            boolean ignoreEntities = this.gui.checkboxIgnoreEntities.isChecked();
            boolean visibleOnly = this.gui.checkboxVisibleOnly.isChecked();
            boolean includeSupportBlocks = this.gui.checkboxIncludeSupportBlocks.isChecked();
            boolean fromSchematicWorld = this.gui.checkboxSaveFromSchematicWorld.isChecked();
	        return new FunmaticaSchematic.SchematicSaveInfo(visibleOnly, includeSupportBlocks, ignoreEntities, fromSchematicWorld);
        }
    }

    public static class InMemorySchematicCreator implements IStringConsumer
    {
        private final AreaSelection area;
        private final Minecraft mc;

        public InMemorySchematicCreator(AreaSelection area)
        {
            this.area = area;
            this.mc = Minecraft.getInstance();
        }

        @Override
        public void setString(String string)
        {
            FunmaticaSchematic.SchematicSaveInfo info = new FunmaticaSchematic.SchematicSaveInfo(false, false); 
            String author = this.mc.player.getName().getString();
            FunmaticaSchematic schematic = FunmaticaSchematic.createEmptySchematic(this.area, author);

            if (schematic != null)
            {
                schematic.getMetadata().setName(string);
                TaskSaveSchematic task = new TaskSaveSchematic(schematic, this.area, info);
                TaskScheduler.getServerInstanceIfExistsOrClient().scheduleTask(task, 10);
            }
        }
    }
}
