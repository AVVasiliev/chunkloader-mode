package com.dreamworld.chunker.gui;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.StatCollector;

import com.dreamworld.chunker.DreamWorldMod;
import com.dreamworld.chunker.block.TileChunkLoader;
import com.dreamworld.chunker.network.PacketToggleLoader;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class GuiChunkLoader extends GuiScreen {

    private final TileChunkLoader tile;
    private GuiButton toggleButton;

    public GuiChunkLoader(TileChunkLoader tile) {
        this.tile = tile;
    }

    @SuppressWarnings("unchecked")
    @Override
    public void initGui() {
        buttonList.clear();
        toggleButton = new GuiButton(0, width / 2 - 60, height / 2 + 35, 120, 20, getToggleText());
        buttonList.add(toggleButton);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        if (toggleButton != null) {
            toggleButton.displayString = getToggleText();
        }
        int centerX = width / 2;
        drawCenteredString(
            fontRendererObj,
            StatCollector.translateToLocal("gui.dreamworld.chunk_loader.title"),
            centerX,
            height / 2 - 65,
            0xFFFFFF);
        drawCenteredString(
            fontRendererObj,
            StatCollector.translateToLocalFormatted(
                "gui.dreamworld.chunk_loader.variant",
                tile.getVariant()
                    .getLabel(),
                tile.getChunks()),
            centerX,
            height / 2 - 45,
            0xA0A0A0);
        drawCenteredString(
            fontRendererObj,
            StatCollector.translateToLocalFormatted("gui.dreamworld.chunk_loader.serial", tile.serial),
            centerX,
            height / 2 - 30,
            0xA0A0A0);
        drawCenteredString(
            fontRendererObj,
            StatCollector.translateToLocalFormatted("gui.dreamworld.chunk_loader.owner", tile.getOwnerDisplayName()),
            centerX,
            height / 2 - 15,
            0xA0A0A0);
        drawCenteredString(
            fontRendererObj,
            StatCollector.translateToLocal("gui.dreamworld.chunk_loader.status") + ": " + tile.getStatusText(),
            centerX,
            height / 2 + 5,
            tile.active ? 0x55FF55 : 0xFF5555);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            // The server validates ownership and answers with a tile-entity update.
            DreamWorldMod.network.sendToServer(new PacketToggleLoader(tile.xCoord, tile.yCoord, tile.zCoord));
        }
    }

    private String getToggleText() {
        return StatCollector.translateToLocal(
            tile.enabled ? "gui.dreamworld.chunk_loader.turn_off" : "gui.dreamworld.chunk_loader.turn_on");
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
