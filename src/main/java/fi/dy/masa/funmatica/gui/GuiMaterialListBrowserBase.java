package fi.dy.masa.funmatica.gui;

import java.nio.file.Path;
import javax.annotation.Nullable;

import fi.dy.masa.malilib.gui.GuiListBase;
import fi.dy.masa.malilib.gui.interfaces.ISelectionListener;
import fi.dy.masa.malilib.gui.widgets.WidgetDirectoryEntry;
import fi.dy.masa.malilib.gui.widgets.WidgetFileBrowserBase.DirectoryEntry;
import fi.dy.masa.funmatica.gui.widgets.WidgetMaterialListBrowser;

public abstract class GuiMaterialListBrowserBase extends GuiListBase<DirectoryEntry, WidgetDirectoryEntry, WidgetMaterialListBrowser>
{
    public GuiMaterialListBrowserBase(int browserX, int browserY)
    {
        super(browserX, browserY);
    }

    @Override
    protected WidgetMaterialListBrowser createListWidget(int listX, int listY)
    {
        
        return new WidgetMaterialListBrowser(listX, listY, 100, 100, this, this.getSelectionListener());
    }

    




    public abstract String getBrowserContext();

    public abstract Path getDefaultDirectory();

    @Override
    @Nullable
    protected ISelectionListener<DirectoryEntry> getSelectionListener()
    {
        return null;
    }

    @Override
    protected int getBrowserWidth()
    {
        return this.getScreenWidth() - 20;
    }

    @Override
    protected int getBrowserHeight()
    {
        return this.getScreenHeight() - 70;
    }

    public int getMaxInfoHeight()
    {
        return this.getBrowserHeight();
    }
}
