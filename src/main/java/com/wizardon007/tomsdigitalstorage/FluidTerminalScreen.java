package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.NotNull;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class FluidTerminalScreen extends AbstractContainerScreen<FluidTerminalMenu> {
    private static final Identifier TEXTURE =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/gui/fluid_terminal.png");

    public FluidTerminalScreen(FluidTerminalMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    public boolean mouseClicked(@NotNull MouseButtonEvent event, boolean doubleClick) {
        int gridX0 = this.leftPos + 8;
        int gridY0 = this.topPos + 18;
        int relX = (int) event.x() - gridX0;
        int relY = (int) event.y() - gridY0;
        if (relX >= 0 && relX < 5 * 18 && relY >= 0 && relY < 3 * 18) {
            int col = relX / 18;
            int row = relY / 18;
            int idx = row * 5 + col;
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, idx);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 256, 256);
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int hoveredGrid = -1;
        for (int i = 0; i < 15; i++) {
            Fluid fluid = this.menu.getFluidAt(i);
            int amountMb = this.menu.getFluidAmountMb(i);
            if (fluid == Fluids.EMPTY || amountMb <= 0) continue;

            int col = i % 5;
            int row = i / 5;
            int sx = this.leftPos + 8 + col * 18;
            int sy = this.topPos + 18 + row * 18;

            var fluidModel = Minecraft.getInstance().getModelManager()
                    .getFluidStateModelSet()
                    .get(fluid.defaultFluidState());
                TextureAtlasSprite sprite = fluidModel.stillMaterial().sprite();
                int tint = fluidModel.tintSource() != null
                    ? (0xFF000000 | fluidModel.tintSource().color(fluid.defaultFluidState().createLegacyBlock()))
                    : 0xFFFFFFFF;
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, sx, sy, 16, 16, tint);

            if (mouseX >= sx && mouseX < sx + 16 && mouseY >= sy && mouseY < sy + 16) {
                graphics.fill(sx, sy, sx + 16, sy + 16, 0x80FFFFFF);
                hoveredGrid = i;
            }

            graphics.pose().pushMatrix();
            graphics.pose().scale(0.62f, 0.62f);
            String label = formatBuckets(amountMb);
            int tx = (int) ((sx + 16) / 0.62f) - this.font.width(label);
            int ty = (int) ((sy + 10) / 0.62f);
            graphics.text(this.font, Component.literal(label), tx, ty, 0xFFFFFFFF, true);
            graphics.pose().popMatrix();
        }

        if (hoveredGrid >= 0) {
            Fluid fluid = this.menu.getFluidAt(hoveredGrid);
            int amountMb = this.menu.getFluidAmountMb(hoveredGrid);
            String fmtMb = NumberFormat.getNumberInstance(Locale.US).format(amountMb);
            graphics.setComponentTooltipForNextFrame(
                this.font,
                List.of(
                    fluid.getFluidType().getDescription(),
                    Component.literal("Stored: " + fmtMb + " mB (" + formatBuckets(amountMb) + ")").withStyle(ChatFormatting.AQUA),
                    Component.literal("Click with Bucket to fill/drain").withStyle(ChatFormatting.GRAY)
                ),
                mouseX,
                mouseY
            );
        } else {
            this.extractTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        graphics.text(this.font, Component.literal("Bucket"), 124, 25, 0xFF404040, false);

        if (!this.menu.isOnline()) {
            String status = "Offline";
            int badgeW = this.font.width(status) + 8;
            int bx = this.imageWidth - badgeW - 7;
            int by = 5;
            graphics.fill(bx - 1, by - 1, bx + badgeW + 1, by + 11, 0xFF2B0A0A);
            graphics.fill(bx, by, bx + badgeW, by + 10, 0xFF551111);
            graphics.text(this.font, Component.literal(status), bx + 4, by + 1, 0xFFFF5555, false);
        }
    }

    private static String formatBuckets(int mb) {
        if (mb >= 1_000_000) return String.format(Locale.US, "%.1fKB", mb / 1_000_000.0);
        if (mb >= 1_000) return (mb / 1_000) + "B";
        return mb + "mB";
    }
}
