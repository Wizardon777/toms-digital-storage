package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.screen.widget.ToggleButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.NotNull;

public class FluidLevelEmitterScreen extends AbstractContainerScreen<FluidLevelEmitterMenu> {
    private static final Identifier GUI_TEXTURE =
        Identifier.fromNamespaceAndPath("toms_storage", "textures/gui/level_emitter.png");

    private EditBox amountBox;
    private ToggleButton lessThanBtn;
    private long lastSyncedBuckets = -1L;

    public FluidLevelEmitterScreen(FluidLevelEmitterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
        this.inventoryLabelY = 73;
    }

    @Override
    protected void init() {
        super.init();
        int left = this.leftPos;
        int top = this.topPos;

        String[] plusLabels = { "+1", "+10", "+100", "+1000" };
        int[] widths = { 20, 25, 30, 35 };
        int[] xs = { 20, 45, 75, 110 };

        for (int i = 0; i < 4; i++) {
            final int id = i;
            this.addRenderableWidget(Button.builder(Component.literal(plusLabels[i]), _ -> {
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
            }).bounds(left + xs[i], top + 18, widths[i], 15).build());
        }

        String[] minusLabels = { "-1", "-10", "-100", "-1000" };
        for (int i = 0; i < 4; i++) {
            final int id = i + 4;
            this.addRenderableWidget(Button.builder(Component.literal(minusLabels[i]), _ -> {
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
            }).bounds(left + xs[i], top + 57, widths[i], 14).build());
        }

        long initialBuckets = this.menu.getThresholdMb() / 1000L;
        this.lastSyncedBuckets = initialBuckets;

        this.amountBox = new EditBox(this.font, left + 70, top + 42, 89, 9, Component.literal("Buckets"));
        this.amountBox.setMaxLength(12);
        this.amountBox.setBordered(false);
        this.amountBox.setVisible(true);
        this.amountBox.setTextColor(-1);
        this.amountBox.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
        this.amountBox.setValue(Long.toString(initialBuckets));
        this.amountBox.setResponder(s -> {
            long val = s.isEmpty() ? 0L : Long.parseLong(s);
            this.lastSyncedBuckets = val;
            ClientPacketDistributor.sendToServer(new SetFluidLevelEmitterPayload(
                this.menu.getBlockEntity().getBlockPos(), "", val * 1000L
            ));
        });
        this.addRenderableWidget(this.amountBox);

        this.lessThanBtn = ToggleButton.builder(left - 18, top + 5)
            .iconOff(Identifier.fromNamespaceAndPath("toms_storage", "icons/greater_than"))
            .iconOn(Identifier.fromNamespaceAndPath("toms_storage", "icons/less_than"))
            .build(state -> {
                this.lessThanBtn.setState(state);
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 8);
            });
        this.lessThanBtn.setTooltip(
            Tooltip.create(Component.literal("Emit when stored >= threshold")),
            Tooltip.create(Component.literal("Emit when stored <= threshold"))
        );
        this.lessThanBtn.setState(this.menu.isEmitLessThan());
        this.addRenderableWidget(this.lessThanBtn);
    }

    @Override
    public void extractBackground(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractMenuBackground(graphics);
        int left = this.leftPos;
        int top = this.topPos;
        graphics.blit(RenderPipelines.GUI_TEXTURED, GUI_TEXTURE, left, top, 0, 0, this.imageWidth, this.imageHeight, 256, 256);
        var f = this.menu.getBlockEntity().getFilterFluid();
        if (f != null && f != net.minecraft.world.level.material.Fluids.EMPTY) {
            var fm = net.minecraft.client.Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(f.defaultFluidState());
            int tint = f.isSame(net.minecraft.world.level.material.Fluids.WATER) ? 0xFF3F76E4 : (fm.tintSource() != null ? (0xFF000000 | fm.tintSource().color(f.defaultFluidState().createLegacyBlock())) : 0xFFFFFFFF);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, fm.stillMaterial().sprite(), left + 43, top + 38, 16, 16, tint);
        }

        long serverBuckets = this.menu.getThresholdMb() / 1000L;
        if (this.amountBox != null && !this.amountBox.isFocused() && serverBuckets != this.lastSyncedBuckets) {
            this.lastSyncedBuckets = serverBuckets;
            this.amountBox.setValue(Long.toString(serverBuckets));
        }
        if (this.lessThanBtn != null) {
            this.lessThanBtn.setState(this.menu.isEmitLessThan());
        }
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.extractTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void extractLabels(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractLabels(graphics, mouseX, mouseY);
        if (!this.menu.isOnline()) {
            String status = "Offline";
            int badgeW = this.font.width(status) + 8;
            int bx = this.imageWidth - badgeW - 7;
            int by = 5;
            graphics.fill(bx - 1, by - 1, bx + badgeW + 1, by + 11, 0xFF2B0A0A);
            graphics.fill(bx, by, bx + badgeW, by + 10, 0xFF551111);
            graphics.text(this.font, Component.literal(status), bx + 4, by + 1, 0xFFFF5555, false);
        } else {
            String stored = FluidStorageDiskItem.formatBuckets(this.menu.getCurrentMb()) + " B";
            graphics.text(this.font, Component.literal(stored), this.imageWidth - this.font.width(stored) - 8, 6, 0xFF404040, false);
        }
    }
}
