package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.menu.StorageTerminalMenu;
import com.tom.storagemod.screen.AbstractStorageTerminalScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import org.lwjgl.glfw.GLFW;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@EventBusSubscriber(modid = TomsDigitalStorageAddon.MOD_ID, value = Dist.CLIENT)
public class TomsTerminalNetworkOverlay {
    private static NetworkMonitorPayload snapshot = NetworkMonitorPayload.empty();
    private static boolean modalOpen = false;
    private static long lastSyncMs = 0L;
    private static int scrollOffset = 0;
    private static boolean draggingScrollbar = false;

    private record Rect(int x, int y, int w, int h) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private sealed interface MonitorRow permits TextRow, BarRow, TopItemsRow, TopFluidsRow, TopChemicalsRow {}
    private record TopChemicalsRow(List<NetworkMonitorPayload.TopChemicalEntry> chemicals) implements MonitorRow {}
    private record TextRow(String text, int color) implements MonitorRow {}
    private record BarRow(long used, long cap, int color) implements MonitorRow {}
    private record TopItemsRow(List<NetworkMonitorPayload.TopItemEntry> items) implements MonitorRow {}
    private record TopFluidsRow(List<NetworkMonitorPayload.TopFluidEntry> fluids) implements MonitorRow {}

    public static boolean isModalActive() { return modalOpen; }
    public static void closeModal() { modalOpen = false; draggingScrollbar = false; }

    public static void updateSnapshot(NetworkMonitorPayload data) {
        snapshot = data != null ? data : NetworkMonitorPayload.empty();
        lastSyncMs = System.currentTimeMillis();
    }

    public static Rect2i getExclusionArea(AbstractStorageTerminalScreen<?> screen) {
        Rect r = getButtonBounds(screen);
        return new Rect2i(r.x(), r.y(), r.w(), r.h());
    }

    private static Rect getButtonBounds(AbstractStorageTerminalScreen<?> screen) {
        int btnW = 44, btnH = 18;
        int bx = Math.min(screen.width - btnW - 2, screen.leftPos + screen.imageWidth + 2);
        int by = Math.max(4, screen.topPos + 4) + 60;
        return new Rect(bx, by, btnW, btnH);
    }

    private static Rect getModalBounds(AbstractStorageTerminalScreen<?> screen) {
        int x = screen.leftPos + 4;
        int y = screen.topPos + 4;
        int w = Math.max(182, screen.imageWidth - 8);
        StorageTerminalMenu menu = screen.getMenu();
        if (menu != null && menu.storageSlotList != null && !menu.storageSlotList.isEmpty()) {
            int maxY = Integer.MIN_VALUE;
            for (StorageTerminalMenu.SlotStorage s : menu.storageSlotList) {
                if (s != null) maxY = Math.max(maxY, screen.topPos + s.yDisplayPosition + 17);
            }
            if (maxY > y + 60) return new Rect(x, y, w, (maxY - y) + 3);
        }
        return new Rect(x, y, w, Math.max(96, screen.imageHeight - 94));
    }

    private static String fmtCompact(long v) {
        if (v >= 1_000_000_000L) return String.format(Locale.US, "%.1fB", v / 1_000_000_000.0);
        if (v >= 1_000_000L) return String.format(Locale.US, "%.1fM", v / 1_000_000.0);
        if (v >= 1_000L) return String.format(Locale.US, "%.1fk", v / 1_000.0);
        return NumberFormat.getNumberInstance(Locale.US).format(v);
    }

    private static String formatDimensionName(String raw) {
        String path = raw.contains(":") ? raw.substring(raw.indexOf(":") + 1) : raw;
        return switch (path) {
            case "overworld" -> "Overworld";
            case "the_nether" -> "The Nether";
            case "the_end" -> "The End";
            default -> {
                String[] parts = path.split("[_/-]+");
                StringBuilder sb = new StringBuilder();
                for (String part : parts) {
                    if (part.isEmpty()) continue;
                    if (!sb.isEmpty()) sb.append(" ");
                    sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
                }
                yield sb.isEmpty() ? raw : sb.toString();
            }
        };
    }

    private static List<MonitorRow> buildRows(NetworkMonitorPayload s) {
        List<MonitorRow> rows = new ArrayList<>();
        int itemPct = s.itemCapacity() > 0 ? (int) Math.min(100, Math.round(100.0 * s.itemUsed() / s.itemCapacity())) : 0;
        rows.add(new TextRow("Items: " + fmtCompact(s.itemUsed()) + " / " + fmtCompact(s.itemCapacity()) + " (" + itemPct + "%)", 0xFF303030));
        rows.add(new BarRow(s.itemUsed(), s.itemCapacity(), 0xFF2EA043));

        int fluidPct = s.fluidCapacityMb() > 0 ? (int) Math.min(100, Math.round(100.0 * s.fluidUsedMb() / s.fluidCapacityMb())) : 0;
        rows.add(new TextRow("Fluids: " + fmtCompact(s.fluidUsedMb()) + " / " + fmtCompact(s.fluidCapacityMb()) + " mB (" + fluidPct + "%)", 0xFF303030));
        rows.add(new BarRow(s.fluidUsedMb(), s.fluidCapacityMb(), 0xFF1F8FEB));
        if (s.chemicalDiskCount() > 0 || s.chemicalUsedMb() > 0) {
            int chemPct = s.chemicalCapacityMb() > 0 ? (int) Math.min(100, Math.round(100.0 * s.chemicalUsedMb() / s.chemicalCapacityMb())) : 0;
            rows.add(new TextRow("Chemicals: " + fmtCompact(s.chemicalUsedMb()) + " / " + fmtCompact(s.chemicalCapacityMb()) + " mB (" + chemPct + "%)", 0xFF303030));
            rows.add(new BarRow(s.chemicalUsedMb(), s.chemicalCapacityMb(), 0xFFC026D3));
        }

        rows.add(new TextRow("Processors: " + s.activeProcessors() + "/" + s.totalProcessors() + " active", 0xFF303030));
        rows.add(new TextRow(" - (" + s.queuedBatches() + " queued)", 0xFF2D6A4F));
        rows.add(new TextRow("Disk Drives: " + s.onlineDrives() + " online", 0xFF303030));
        rows.add(new TextRow(" - " + s.itemDiskCount() + " Item Disks", 0xFF2EA043));
        rows.add(new TextRow(" - " + s.fluidDiskCount() + " Fluid Disks", 0xFF1F8FEB));
        if (s.chemicalDiskCount() > 0) rows.add(new TextRow(" - " + s.chemicalDiskCount() + " Chemical Disks", 0xFFC026D3));
        rows.add(new TextRow("Stock Keepers: " + s.onlineStockKeepers() + " online", 0xFF303030));
        if (s.onlineFluidInterfaces() > 0) rows.add(new TextRow("Fluid Interfaces: " + s.onlineFluidInterfaces() + " online", 0xFF303030));
        if (s.onlineChemicalInterfaces() > 0) rows.add(new TextRow("Chemical Interfaces: " + s.onlineChemicalInterfaces() + " online", 0xFF303030));

        String beaconStatus = s.beaconLevel() >= 4 ? " (Max)" : (s.beaconLevel() == 0 ? " (None)" : "");
        rows.add(new TextRow("Beacon Level: " + s.beaconLevel() + beaconStatus, 0xFF5A3E85));

        List<String> dims = s.dimensions().isEmpty() ? List.of("overworld") : s.dimensions();
        rows.add(new TextRow("Dimensions (" + dims.size() + "):", 0xFF1F4E78));
        for (String dim : dims) {
            rows.add(new TextRow(" - " + formatDimensionName(dim), 0xFF1F4E78));
            for (NetworkMonitorPayload.WirelessLinkEntry link : s.wirelessLinks()) {
                if (link.srcDim().equals(dim)) {
                    String tag = link.inRange() ? "" : " [Out of Range]";
                    rows.add(new TextRow("   -> " + link.srcPos().toShortString() + " to " + link.dstPos().toShortString() + tag, link.inRange() ? 0xFF2D6A4F : 0xFFB02A37));
                } else if (link.dstDim().equals(dim) && !link.srcDim().equals(link.dstDim())) {
                    rows.add(new TextRow("   <- Linked at " + link.dstPos().toShortString(), 0xFF2D6A4F));
                }
            }
        }

        if (!s.topItems().isEmpty()) {
            rows.add(new TextRow("Top Items:", 0xFF303030));
            rows.add(new TopItemsRow(s.topItems()));
            rows.add(new TextRow("", 0xFF303030));
        }
        if (!s.topFluids().isEmpty()) {
            rows.add(new TextRow("Top Fluids:", 0xFF303030));
            rows.add(new TopFluidsRow(s.topFluids()));
            rows.add(new TextRow("", 0xFF303030));
        }
        if (!s.topChemicals().isEmpty() && net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
            rows.add(new TextRow("Top Chemicals:", 0xFF303030));
            rows.add(new TopChemicalsRow(s.topChemicals()));
            rows.add(new TextRow("", 0xFF303030));
        }
        return rows;
    }

    private static int getVisibleRows(Rect modal) {
        return Math.max(1, (modal.h() - 20) / 10);
    }

    private static void drawBar(GuiGraphicsExtractor g, int x, int y, int w, int h, long used, long cap, int fillCol) {
        g.fill(x, y, x + w, y + h, 0xFF8B8B8B);
        g.fill(x, y, x + w - 1, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + h - 1, 0xFF373737);
        g.fill(x + 1, y + h - 1, x + w, y + h, 0xFFFFFFFF);
        g.fill(x + w - 1, y + 1, x + w, y + h, 0xFFFFFFFF);
        if (cap > 0 && used > 0) {
            int innerW = w - 2;
            int fw = (int) Math.min(innerW, Math.max(2, Math.round((double) used / cap * innerW)));
            g.fill(x + 1, y + 1, x + 1 + fw, y + h - 1, fillCol);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        GuiGraphicsExtractor g = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        int mx = event.getMouseX(), my = event.getMouseY();

        if (modalOpen && System.currentTimeMillis() - lastSyncMs > 1000L) {
            lastSyncMs = System.currentTimeMillis();
            NetworkMonitorPayload.requestSync();
        }

        Rect btn = getButtonBounds(screen);
        drawButton(g, font, btn, "Net", mx, my, modalOpen ? 0xFF7EA8B8 : 0xFF9E9E9E, true);
        if (!modalOpen && !TomsTerminalCraftingOverlay.isModalActive() && !TomsTerminalProcessorOverlay.isModalActive() && btn.contains(mx, my)) {
            g.setComponentTooltipForNextFrame(font, List.of(
                Component.literal("Network Monitor"),
                Component.literal("View disk capacity, dimensions & devices").withStyle(ChatFormatting.GRAY)
            ), mx, my);
        }
        if (!modalOpen) return;

        Rect m = getModalBounds(screen);
        ModGuiHelper.drawRoundedPanel(g, m.x(), m.y(), m.w(), m.h());
        g.text(font, Component.literal("Network Monitor"), m.x() + 5, m.y() + 4, 0xFF404040, false);

        Rect closeBtn = new Rect(m.x() + m.w() - 14, m.y() + 3, 10, 10);
        drawButton(g, font, closeBtn, "x", mx, my, 0xFFC06060, true);

        List<MonitorRow> rows = buildRows(snapshot);
        int listX = m.x() + 5, listY = m.y() + 16, rowH = 10;
        int visibleRows = getVisibleRows(m);
        int listW = m.w() - 22;
        int maxScroll = Math.max(0, rows.size() - visibleRows);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        ItemStack hoveredStack = ItemStack.EMPTY;
        List<Component> hoveredTip = null;

        for (int r = 0; r < visibleRows; r++) {
            int idx = scrollOffset + r;
            if (idx >= rows.size()) break;
            int ry = listY + r * rowH;
            MonitorRow row = rows.get(idx);
            if (row instanceof TextRow tr) {
                if (!tr.text().isEmpty()) {
                    g.text(font, Component.literal(font.plainSubstrByWidth(tr.text(), listW)), listX, ry + 1, tr.color(), false);
                }
            } else if (row instanceof BarRow br) {
                drawBar(g, listX, ry + 1, listW, 7, br.used(), br.cap(), br.color());
            } else if (row instanceof TopItemsRow tir && r + 1 < visibleRows) {
                int colW = Math.max(32, listW / Math.min(5, tir.items().size()));
                for (int i = 0; i < tir.items().size(); i++) {
                    NetworkMonitorPayload.TopItemEntry it = tir.items().get(i);
                    int ix = listX + i * colW;
                    g.item(it.stack(), ix, ry);
                    String cnt = fmtCompact(it.count());
                    g.pose().pushMatrix();
                    g.pose().translate(ix + 16, ry + 8);
                    g.pose().scale(0.75f, 0.75f);
                    g.text(font, Component.literal(cnt), 0, 0, 0xFF222222, false);
                    g.pose().popMatrix();
                    if (mx >= ix && mx < ix + colW && my >= ry && my < ry + 16) {
                        hoveredStack = it.stack();
                        hoveredTip = List.of(it.stack().getHoverName(), Component.literal(NumberFormat.getNumberInstance(Locale.US).format(it.count()) + " stored").withStyle(ChatFormatting.GREEN));
                    }
                }
            } else if (row instanceof TopFluidsRow tfr && r + 1 < visibleRows) {
                int colW = Math.max(38, listW / Math.min(5, tfr.fluids().size()));
                for (int i = 0; i < tfr.fluids().size(); i++) {
                    NetworkMonitorPayload.TopFluidEntry fl = tfr.fluids().get(i);
                    int fx = listX + i * colW;
                    FluidStack fs = fl.fluid();
                    ItemStack bucket = fs.getFluid().getBucket().getDefaultInstance();
                    if (!bucket.isEmpty()) g.item(bucket, fx, ry);
                    String cnt = fmtCompact(fl.amountMb()) + "mB";
                    g.pose().pushMatrix();
                    g.pose().translate(fx + 16, ry + 8);
                    g.pose().scale(0.72f, 0.72f);
                    g.text(font, Component.literal(cnt), 0, 0, 0xFF0E4A7B, false);
                    g.pose().popMatrix();
                    if (mx >= fx && mx < fx + colW && my >= ry && my < ry + 16) {
                        hoveredTip = List.of(fs.getHoverName(), Component.literal(NumberFormat.getNumberInstance(Locale.US).format(fl.amountMb()) + " mB stored").withStyle(ChatFormatting.AQUA));
                    }
                }
            } else if (row instanceof TopChemicalsRow tcr && r + 1 < visibleRows) {
                int colW = Math.max(38, listW / Math.min(5, tcr.chemicals().size()));
                for (int i = 0; i < tcr.chemicals().size(); i++) {
                    NetworkMonitorPayload.TopChemicalEntry ch = tcr.chemicals().get(i);
                    int cx = listX + i * colW;
                    var cid = net.minecraft.resources.Identifier.tryParse(ch.chemicalId());
                    if (cid != null) com.wizardon007.tomsdigitalstorage.mekanism.MekanismClientHelper.renderChemicalIcon(g, cid, cx, ry, 16);
                    String cnt = fmtCompact(ch.amountMb()) + "mB";
                    g.pose().pushMatrix();
                    g.pose().translate(cx + 16, ry + 8);
                    g.pose().scale(0.72f, 0.72f);
                    g.text(font, Component.literal(cnt), 0, 0, 0xFF701A75, false);
                    g.pose().popMatrix();
                    if (mx >= cx && mx < cx + colW && my >= ry && my < ry + 16 && cid != null) {
                        hoveredTip = List.of(com.wizardon007.tomsdigitalstorage.mekanism.MekanismClientHelper.getChemicalName(cid), Component.literal(NumberFormat.getNumberInstance(Locale.US).format(ch.amountMb()) + " mB stored").withStyle(ChatFormatting.LIGHT_PURPLE));
                    }
                }
            }
        }

        int trackX = m.x() + m.w() - 16, trackY = listY, trackW = 12, trackH = visibleRows * rowH;
        g.fill(trackX, trackY, trackX + trackW, trackY + trackH, 0xFF8B8B8B);
        g.fill(trackX, trackY, trackX + trackW - 1, trackY + 1, 0xFF373737);
        g.fill(trackX, trackY, trackX + 1, trackY + trackH - 1, 0xFF373737);
        g.fill(trackX + 1, trackY + trackH - 1, trackX + trackW, trackY + trackH, 0xFFFFFFFF);
        g.fill(trackX + trackW - 1, trackY + 1, trackX + trackW, trackY + trackH, 0xFFFFFFFF);

        boolean canScroll = rows.size() > visibleRows;
        int thumbW = trackW - 2, thumbH = 15, thumbX = trackX + 1;
        int thumbY = trackY + 1 + (canScroll && maxScroll > 0 ? (int) ((double) scrollOffset / maxScroll * (trackH - 2 - thumbH)) : 0);
        g.fill(thumbX, thumbY, thumbX + thumbW, thumbY + thumbH, canScroll ? 0xFFC6C6C6 : 0xFF8B8B8B);
        g.fill(thumbX, thumbY, thumbX + thumbW - 1, thumbY + 1, canScroll ? 0xFFFFFFFF : 0xFFA8A8A8);
        g.fill(thumbX, thumbY, thumbX + 1, thumbY + thumbH - 1, canScroll ? 0xFFFFFFFF : 0xFFA8A8A8);
        g.fill(thumbX + 1, thumbY + thumbH - 1, thumbX + thumbW, thumbY + thumbH, 0xFF555555);
        g.fill(thumbX + thumbW - 1, thumbY + 1, thumbX + thumbW, thumbY + thumbH, 0xFF555555);
        int gripCol = canScroll ? 0xFF6B6B6B : 0xFF555555;
        for (int gLine = 3; gLine <= 11; gLine += 2) {
            g.fill(thumbX + 2, thumbY + gLine, thumbX + thumbW - 2, thumbY + gLine + 1, gripCol);
        }

        if (hoveredTip != null) g.setComponentTooltipForNextFrame(font, hoveredTip, mx, my);
        else if (!hoveredStack.isEmpty()) g.setTooltipForNextFrame(font, hoveredStack, mx, my);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseClickPre(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        double mx = event.getMouseX(), my = event.getMouseY();
        int button = event.getButton();
        if (!modalOpen) {
            if (!TomsTerminalCraftingOverlay.isModalActive() && getButtonBounds(screen).contains(mx, my) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                TomsTerminalProcessorOverlay.closeModal();
                modalOpen = true;
                scrollOffset = 0;
                NetworkMonitorPayload.requestSync();
                event.setCanceled(true);
            }
            return;
        }
        Rect m = getModalBounds(screen);
        if (new Rect(m.x() + m.w() - 14, m.y() + 3, 10, 10).contains(mx, my)) {
            closeModal();
            event.setCanceled(true);
            return;
        }
        if (!m.contains(mx, my)) {
            int invX = screen.leftPos + 6, invY = screen.topPos + screen.imageHeight - 84;
            int invW = screen.imageWidth - 12, invH = 80;
            boolean inPlayerInv = mx >= invX && mx < invX + invW && my >= invY && my < invY + invH;
            if (!inPlayerInv) {
                closeModal();
                if (getButtonBounds(screen).contains(mx, my)) event.setCanceled(true);
            }
            return;
        }
        List<MonitorRow> rows = buildRows(snapshot);
        int visibleRows = getVisibleRows(m);
        int maxScroll = Math.max(0, rows.size() - visibleRows);
        if (rows.size() > visibleRows && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int trackX = m.x() + m.w() - 16, trackY = m.y() + 16, trackH = visibleRows * 10;
            if (mx >= trackX && mx <= trackX + 12 && my >= trackY && my <= trackY + trackH) {
                draggingScrollbar = true;
                scrollOffset = (int) Math.round(Math.max(0.0, Math.min(1.0, (my - trackY) / (double) trackH)) * maxScroll);
                event.setCanceled(true);
                return;
            }
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseDragPre(ScreenEvent.MouseDragged.Pre event) {
        if (!modalOpen || !draggingScrollbar || !(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        Rect m = getModalBounds(screen);
        int trackY = m.y() + 16, visibleRows = getVisibleRows(m), trackH = visibleRows * 10;
        int maxScroll = Math.max(0, buildRows(snapshot).size() - visibleRows);
        scrollOffset = (int) Math.round(Math.max(0.0, Math.min(1.0, (event.getMouseY() - trackY) / (double) trackH)) * maxScroll);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseReleasePre(ScreenEvent.MouseButtonReleased.Pre event) {
        if (draggingScrollbar) {
            draggingScrollbar = false;
            if (modalOpen) event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseScrollPre(ScreenEvent.MouseScrolled.Pre event) {
        if (!modalOpen || !(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        int maxScroll = Math.max(0, buildRows(snapshot).size() - getVisibleRows(getModalBounds(screen)));
        int delta = event.getScrollDeltaY() > 0 ? -1 : (event.getScrollDeltaY() < 0 ? 1 : 0);
        if (delta != 0) scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + delta));
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyPressedPre(ScreenEvent.KeyPressed.Pre event) {
        if (modalOpen && event.getKeyCode() == GLFW.GLFW_KEY_ESCAPE) {
            closeModal();
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onScreenClose(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof AbstractStorageTerminalScreen<?>) closeModal();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderTooltipPre(RenderTooltipEvent.Pre event) {
        if (!modalOpen) return;
        if (Minecraft.getInstance().screen instanceof AbstractStorageTerminalScreen<?> screen) {
            if (getModalBounds(screen).contains(event.getX(), event.getY())) event.setCanceled(true);
        }
    }

    private static void drawButton(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, Rect r, String label, int mx, int my, int baseColor, boolean enabled) {
        boolean hover = enabled && r.contains(mx, my);
        int fill = hover ? Math.min(0xFF, ((baseColor >> 16) & 0xFF) + 20) << 16
            | Math.min(0xFF, ((baseColor >> 8) & 0xFF) + 20) << 8

            | Math.min(0xFF, (baseColor & 0xFF) + 20) | 0xFF000000 : baseColor;
        graphics.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0xFF000000);
        graphics.fill(r.x() + 1, r.y() + 1, r.x() + r.w() - 1, r.y() + r.h() - 1, fill);
        if (enabled) {
            graphics.fill(r.x() + 1, r.y() + 1, r.x() + r.w() - 2, r.y() + 2, 0xFFDCDCDC);
            graphics.fill(r.x() + 1, r.y() + 1, r.x() + 2, r.y() + r.h() - 2, 0xFFDCDCDC);
            graphics.fill(r.x() + 2, r.y() + r.h() - 2, r.x() + r.w() - 1, r.y() + r.h() - 1, 0xFF555555);
            graphics.fill(r.x() + r.w() - 2, r.y() + 2, r.x() + r.w() - 1, r.y() + r.h() - 1, 0xFF555555);
        }
        int tx = r.x() + (r.w() - font.width(label)) / 2;
        int ty = r.y() + (r.h() - 8) / 2;
        int labelColor = !enabled ? 0xFFA0A0A0 : (hover ? 0xFFFFFFA0 : 0xFFFFFFFF);
        graphics.text(font, Component.literal(label), tx, ty, labelColor, true);
    }
}
