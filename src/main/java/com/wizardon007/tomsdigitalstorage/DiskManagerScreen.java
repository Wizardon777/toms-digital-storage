package com.wizardon007.tomsdigitalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class DiskManagerScreen extends AbstractContainerScreen<DiskManagerMenu> {
    private static final Identifier TEXTURE =
        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/gui/disk_manager.png");

    private Button dumpModeButton;

    public DiskManagerScreen(DiskManagerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        super.init();
        this.dumpModeButton = this.addRenderableWidget(Button.builder(getDumpModeLabel(), _ -> {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
        }).bounds(this.leftPos + (this.imageWidth - 76) / 2, this.topPos + 17, 76, 14).build());
    }

    private Component getDumpModeLabel() {
        return this.menu.isDumpToNetwork()
            ? Component.literal("To: Network")
            : Component.literal("To: Disk");
    }

    private boolean isTransferComplete() {
        if (!this.menu.isOnline() || this.menu.isTransferring()) return false;
        ItemStack src = this.menu.slots.get(0).getItem();
        if (src.isEmpty()) return false;
        DiskStats srcStats = src.get(ModDataComponents.DISK_STATS.get());
        if (srcStats == null || srcStats.storedCount() > 0) return false;
        if (this.menu.isDumpToNetwork()) return true;
        ItemStack dst = this.menu.slots.get(1).getItem();
        return !dst.isEmpty();
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        if (this.dumpModeButton != null) {
            this.dumpModeButton.setMessage(getDumpModeLabel());
            this.dumpModeButton.active = this.menu.isOnline();
        }
        ModGuiHelper.drawRoundedPanel(graphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.leftPos + 4, this.topPos + 4, 4, 4, this.imageWidth - 8, this.imageHeight - 8, 256, 256);

        int ux = this.leftPos + 149;
        int uy = this.topPos + 34;
        graphics.fill(ux, uy, ux + 18, uy + 18, 0xFF373737);
        graphics.fill(ux + 1, uy + 1, ux + 18, uy + 18, 0xFFFFFFFF);
        graphics.fill(ux + 1, uy + 1, ux + 17, uy + 17, 0xFF8B8B8B);
        if (!this.menu.getSlot(2).hasItem()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/item/overclock_upgrade.png"), this.leftPos + this.menu.getSlot(2).x, this.topPos + this.menu.getSlot(2).y, 0.0F, 0.0F, 16, 16, 16, 16, 0x35FFFFFF);
        }

        int ax = this.leftPos + 76;
        int ay = this.topPos + 35;
        int aw = 24;
        int ah = 16;

        // Fill the pixel-art green arrow smoothly from left to right based on transfer progress
        float progress = isTransferComplete() ? 1.0f : this.menu.getTransferProgress();
        int filledW = Math.round(aw * progress);
        if (filledW > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, ax, ay, 176, 0, filledW, ah, 256, 256);
        }
       
        // Subtle animated glowing pixel pulse along the arrow shaft while actively transferring
        if (this.menu.isTransferring()) {
            float cycle = (System.currentTimeMillis() % 750L) / 750.0f;
            int pulseX = ax + 2 + Math.round(16 * cycle);
            graphics.fill(pulseX, ay + 6, pulseX + 2, ay + 10, 0xCC99FFFF);
        }
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        graphics.text(this.font, Component.literal("Input"), 39, 54, 0xFF404040, false);
        graphics.text(this.font, Component.literal(this.menu.isDumpToNetwork() ? "Network" : "Output"), this.menu.isDumpToNetwork() ? 105 : 107, 54, 0xFF404040, false);

        if (this.menu.isTransferring()) {
            int pct = Math.round(this.menu.getTransferProgress() * 100.0f);
            String label = pct + "%";
            int lx = (this.imageWidth - this.font.width(label)) / 2;
            graphics.text(this.font, Component.literal(label), lx, 55, 0xFF1A8F4C, false);
        } else if (this.menu.isUnableToTransfer()) {
            String label = "Unable to Transfer";
            int lx = (this.imageWidth - this.font.width(label)) / 2;
            graphics.text(this.font, Component.literal(label), lx, 63, 0xFFCC2222, false);
        } else if (isTransferComplete()) {
            String label = "Done";
            int lx = (this.imageWidth - this.font.width(label)) / 2;
            graphics.text(this.font, Component.literal(label), lx, 55, 0xFF1A8F4C, false);
        }

        if (!this.menu.isOnline()) {
            String status = "Offline";
            int badgeW = this.font.width(status) + 8;
            int bx = this.imageWidth - badgeW - 7;
            int by = 5;
            graphics.fill(bx - 1, by - 1, bx + badgeW + 1, by + 11, 0xFF2B0A0A);
            graphics.fill(bx, by, bx + badgeW, by + 10, 0xFF551111);
            graphics.text(this.font, Component.literal(status), bx + 4, by + 1, 0xFFFF5555, false);
        }

        int relX = mouseX - this.leftPos;
        int relY = mouseY - this.topPos;
        if (relX >= 149 && relX < 167 && relY >= 34 && relY < 52 && this.menu.slots.get(2).getItem().isEmpty()) {
            graphics.setComponentTooltipForNextFrame(
                this.font,
                List.of(
                    Component.literal("Overclock Upgrade Slot").withStyle(ChatFormatting.GOLD),
                    Component.literal("Speed: 1x -> 2x -> 4x -> 8x -> 16x").withStyle(ChatFormatting.GRAY)
                ),
                mouseX,
                mouseY
            );
        }

        // Hover tooltip on the center progress bar
        if (relX >= 76 && relX < 100 && relY >= 35 && relY < 51) {
            if (this.menu.isTransferring()) {
                int total = this.menu.getTotalBatchItems();
                int moved = Math.max(0, total - this.menu.getRemainingItems());
                NumberFormat fmt = NumberFormat.getNumberInstance(Locale.US);
                graphics.setComponentTooltipForNextFrame(
                    this.font,
                    List.of(
                        Component.literal("Transferring Data...").withStyle(ChatFormatting.GREEN),
                        Component.literal(fmt.format(moved) + " / " + fmt.format(total) + " items").withStyle(ChatFormatting.GRAY)
                    ),
                    mouseX,
                    mouseY
                );
            } else if (this.menu.isUnableToTransfer()) {
                graphics.setComponentTooltipForNextFrame(
                    this.font,
                    List.of(Component.literal("Unable to Transfer").withStyle(ChatFormatting.RED)),
                    mouseX,
                    mouseY
                );
            } else if (isTransferComplete()) {
                graphics.setComponentTooltipForNextFrame(
                    this.font,
                    List.of(Component.literal("Transfer Complete").withStyle(ChatFormatting.GREEN)),
                    mouseX,
                    mouseY
                );
            }
        }
    }
}
