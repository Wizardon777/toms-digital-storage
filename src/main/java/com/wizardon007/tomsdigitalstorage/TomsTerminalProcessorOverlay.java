package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.menu.StorageTerminalMenu;
import com.tom.storagemod.screen.AbstractStorageTerminalScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

import java.util.*;

@EventBusSubscriber(modid = TomsDigitalStorageAddon.MOD_ID, value = Dist.CLIENT)
public class TomsTerminalProcessorOverlay {
    private static List<ProcessorTerminalPayload.ProcessorEntry> entries = List.of();
    private static boolean modalOpen = false;
    private static int scrollOffset = 0;
    private static boolean draggingScrollbar = false;
    private static long lastSyncMs = 0L;
    private static String searchFilter = "";

    private record Rect(int x, int y, int w, int h) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private sealed interface DisplayRow permits GroupHeaderRow, ProcessorSlotsRow {}
    private record GroupHeaderRow(String name, ItemStack icon, int count) implements DisplayRow {}
    private record ProcessorSlotsRow(ProcessorTerminalPayload.ProcessorEntry entry, int indexInGroup, int slotOffset) implements DisplayRow {}

    public static boolean isModalActive() { return modalOpen; }
    public static void closeModal() { modalOpen = false; }
    public static void updateEntries(List<ProcessorTerminalPayload.ProcessorEntry> list) {
        entries = list != null ? list : List.of();
        lastSyncMs = System.currentTimeMillis();
    }

    public static Rect2i getExclusionArea(AbstractStorageTerminalScreen<?> screen) {
        Rect r = getButtonBounds(screen);
        return new Rect2i(r.x(), r.y(), r.w(), r.h());
    }

    private static Rect getButtonBounds(AbstractStorageTerminalScreen<?> screen) {
        int btnW = 44, btnH = 18;
        int bx = Math.min(screen.width - btnW - 2, screen.leftPos + screen.imageWidth + 2);
        int by = Math.max(4, screen.topPos + 4) + 40;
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
            if (maxY > y + 60) {
                return new Rect(x, y, w, (maxY - y) + 3);
            }
        }
        return new Rect(x, y, w, Math.max(96, screen.imageHeight - 94));
    }

    private static int getVisibleRows(Rect modal) { return Math.max(1, Math.max(20, modal.h() - 32) / 20); }

    private static List<DisplayRow> buildFilteredRows() {
        String q = searchFilter.trim().toLowerCase(Locale.ROOT);
        Map<String, List<ProcessorTerminalPayload.ProcessorEntry>> grouped = new LinkedHashMap<>();
        for (ProcessorTerminalPayload.ProcessorEntry e : entries) {
            boolean matches = q.isEmpty()
                || e.groupName().toLowerCase(Locale.ROOT).contains(q)
                || (!e.upgrade().isEmpty() && e.upgrade().getHoverName().getString().toLowerCase(Locale.ROOT).contains(q))
                || (!e.parallelUpgrade().isEmpty() && e.parallelUpgrade().getHoverName().getString().toLowerCase(Locale.ROOT).contains(q))
                || e.cards().stream().anyMatch(c -> {
                    if (c.isEmpty()) return false;
                    if (c.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)) return true;
                    PunchCardData data = c.get(ModDataComponents.PUNCH_CARD_DATA.get());
                    if (data == null) return false;
                    if (!data.output().isEmpty() && data.output().getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)) return true;
                    if (data.extraOutputs().stream().anyMatch(eo -> !eo.isEmpty() && eo.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q))) return true;
                    if (data.fluidOutputs().stream().anyMatch(fo -> !fo.isEmpty() && fo.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q))) return true;
                    return false;
                });
            if (matches) grouped.computeIfAbsent(e.groupName(), k -> new ArrayList<>()).add(e);
        }
        List<DisplayRow> rows = new ArrayList<>();
        for (var group : grouped.entrySet()) {
            List<ProcessorTerminalPayload.ProcessorEntry> list = group.getValue();
            ItemStack icon = list.stream().map(ProcessorTerminalPayload.ProcessorEntry::targetIcon).filter(s -> !s.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
            rows.add(new GroupHeaderRow(group.getKey(), icon, list.size()));
            for (int i = 0; i < list.size(); i++) {
                ProcessorTerminalPayload.ProcessorEntry pe = list.get(i);
                int totalCards = Math.max(8, pe.cards().size());
                for (int off = 0; off < totalCards; off += 8) {
                    rows.add(new ProcessorSlotsRow(pe, i + 1, off));
                }
            }
        }
        return rows;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        int mouseX = event.getMouseX(), mouseY = event.getMouseY();

        if (modalOpen && System.currentTimeMillis() - lastSyncMs > 1000L) {
            lastSyncMs = System.currentTimeMillis();
            ProcessorTerminalPayload.requestSync();
        }

        Rect btn = getButtonBounds(screen);
        drawButton(graphics, font, btn, "Proc", mouseX, mouseY, modalOpen ? 0xFF7EA8B8 : 0xFF9E9E9E, true);
        if (!modalOpen && !TomsTerminalCraftingOverlay.isModalActive() && btn.contains(mouseX, mouseY)) {
            graphics.setComponentTooltipForNextFrame(font, List.of(
                Component.literal("Processor Terminal"),
                Component.literal("View & edit all connected Processor slots grouped by name").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
        if (!modalOpen) return;

        Rect modal = getModalBounds(screen);
        ModGuiHelper.drawRoundedPanel(graphics, modal.x(), modal.y(), modal.w(), modal.h());
        graphics.text(font, Component.literal("Processors (" + entries.size() + ")"), modal.x() + 5, modal.y() + 4, 0xFF404040, false);

        Rect closeBtn = new Rect(modal.x() + modal.w() - 14, modal.y() + 3, 10, 10);
        drawButton(graphics, font, closeBtn, "x", mouseX, mouseY, 0xFFC06060, true);

        int searchX = modal.x() + 4, searchY = modal.y() + 15, searchW = modal.w() - 8, searchH = 12;
        graphics.fill(searchX, searchY, searchX + searchW, searchY + searchH, 0xFF202020);
        String dispSearch = searchFilter.isEmpty() ? "Filter name/card..." : searchFilter + "_";
        graphics.text(font, Component.literal(font.plainSubstrByWidth(dispSearch, searchW - 4)), searchX + 2, searchY + 2, searchFilter.isEmpty() ? 0xFF888888 : 0xFFFFFFFF, false);

        List<DisplayRow> rows = buildFilteredRows();
        int listX = modal.x() + 4, listY = modal.y() + 29, listW = modal.w() - 22, rowH = 20, visibleRows = getVisibleRows(modal);
        int maxScroll = Math.max(0, rows.size() - visibleRows);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        ItemStack hoveredStack = ItemStack.EMPTY;
        List<Component> hoveredExtraTip = null;
        if (rows.isEmpty()) graphics.text(font, Component.literal("No processors found."), listX + 3, listY + 6, 0xFF606060, false);

        int slotsStartX = listX + 1, slotStep = 16, upgradeX = slotsStartX + 8 * slotStep + 1;
        for (int r = 0; r < visibleRows; r++) {
            int idx = scrollOffset + r;
            if (idx >= rows.size()) break;
            int ry = listY + r * rowH;
            DisplayRow row = rows.get(idx);
            if (row instanceof GroupHeaderRow gh) {
                graphics.fill(listX, ry + 1, listX + listW, ry + rowH - 1, 0xFF5A6570);
                int tx = listX + 3;
                if (!gh.icon().isEmpty()) {
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(listX + 2, ry + 3);
                    graphics.pose().scale(0.75f, 0.75f);
                    graphics.item(gh.icon(), 0, 0);
                    graphics.pose().popMatrix();
                    tx += 14;
                }
                String label = gh.name() + " (" + gh.count() + ")";
                graphics.text(font, Component.literal(font.plainSubstrByWidth(label, listW - (tx - listX) - 2)), tx, ry + 6, 0xFFFFFFFF, true);
            } else if (row instanceof ProcessorSlotsRow pr) {
                ProcessorTerminalPayload.ProcessorEntry pe = pr.entry();
                int off = pr.slotOffset();
                boolean twoRows = pe.cards().size() > 8;
                int bgTop = (twoRows && off == 8 && r > 0) ? ry : ry + 1;
                int bgBot = (twoRows && off == 0 && r + 1 < visibleRows) ? ry + rowH : ry + rowH - 1;
                graphics.fill(listX, bgTop, listX + listW, bgBot, 0x33000000);
                for (int s = 0; s < 8; s++) {
                    int cardIdx = off + s;
                    int sx = slotsStartX + s * slotStep, sy = ry + 2;
                    drawCompactSlot(graphics, sx, sy);
                    ItemStack st = cardIdx < pe.cards().size() ? pe.cards().get(cardIdx) : ItemStack.EMPTY;
                    if (!st.isEmpty()) drawCompactItem(graphics, font, st, sx, sy);
                    if (mouseX >= sx && mouseX < sx + 17 && mouseY >= sy && mouseY < sy + 16) {
                        graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x66FFFFFF);
                        hoveredStack = st;
                        hoveredExtraTip = List.of(Component.literal(pe.groupName() + " (#" + pr.indexInGroup() + ") - Card " + (cardIdx + 1)).withStyle(ChatFormatting.AQUA),
                            Component.literal(pe.pos().pos().toShortString() + " (" + pe.pos().dimension().identifier().getPath() + ")").withStyle(ChatFormatting.DARK_GRAY));
                    }
                }
                int uy = ry + 2;
                if (!twoRows) {
                    drawCompactSlot(graphics, upgradeX, uy);
                    ItemStack upg = pe.upgrade();
                    if (!upg.isEmpty()) drawCompactItem(graphics, font, upg, upgradeX, uy);
                    else drawGhostTexture(graphics, "overclock_upgrade.png", upgradeX, uy);
                    if (mouseX >= upgradeX && mouseX < upgradeX + 18 && mouseY >= uy && mouseY < uy + 18) {
                        graphics.fill(upgradeX + 1, uy + 1, upgradeX + 17, uy + 17, 0x66FFFFFF);
                        hoveredStack = upg;
                        hoveredExtraTip = List.of(Component.literal(pe.groupName() + " (#" + pr.indexInGroup() + ") - Overclock Upgrade").withStyle(ChatFormatting.GOLD),
                            Component.literal(pe.pos().pos().toShortString() + " (" + pe.pos().dimension().identifier().getPath() + ")").withStyle(ChatFormatting.DARK_GRAY));
                    }
                    int px = upgradeX + 17;
                    drawCompactSlot(graphics, px, uy);
                    ItemStack par = pe.parallelUpgrade();
                    if (!par.isEmpty()) drawCompactItem(graphics, font, par, px, uy);
                    else drawGhostTexture(graphics, "parallel_upgrade.png", px, uy);
                    if (mouseX >= px && mouseX < px + 18 && mouseY >= uy && mouseY < uy + 18) {
                        graphics.fill(px + 1, uy + 1, px + 17, uy + 17, 0x66FFFFFF);
                        hoveredStack = par;
                        hoveredExtraTip = List.of(Component.literal(pe.groupName() + " (#" + pr.indexInGroup() + ") - Parallel Upgrade").withStyle(ChatFormatting.AQUA),
                            Component.literal(pe.pos().pos().toShortString() + " (" + pe.pos().dimension().identifier().getPath() + ")").withStyle(ChatFormatting.DARK_GRAY));
                    }
                } else {
                    int ux = upgradeX + 8;
                    drawCompactSlot(graphics, ux, uy);
                    ItemStack upg = off == 0 ? pe.upgrade() : pe.parallelUpgrade();
                    if (!upg.isEmpty()) drawCompactItem(graphics, font, upg, ux, uy);
                    else drawGhostTexture(graphics, off == 0 ? "overclock_upgrade.png" : "parallel_upgrade.png", ux, uy);
                    if (mouseX >= ux && mouseX < ux + 18 && mouseY >= uy && mouseY < uy + 18) {
                        graphics.fill(ux + 1, uy + 1, ux + 17, uy + 17, 0x66FFFFFF);
                        hoveredStack = upg;
                        String label = off == 0 ? " - Overclock Upgrade" : " - Parallel Upgrade";
                        ChatFormatting col = off == 0 ? ChatFormatting.GOLD : ChatFormatting.AQUA;
                        hoveredExtraTip = List.of(Component.literal(pe.groupName() + " (#" + pr.indexInGroup() + ")" + label).withStyle(col),
                            Component.literal(pe.pos().pos().toShortString() + " (" + pe.pos().dimension().identifier().getPath() + ")").withStyle(ChatFormatting.DARK_GRAY));
                    }
                }
            }
        }

        int trackX = listX + listW + 2, trackY = listY, trackW = 12, trackH = visibleRows * rowH;
        // Inset recessed track matching Tom's Storage Terminal scrollbar
        graphics.fill(trackX, trackY, trackX + trackW, trackY + trackH, 0xFF8B8B8B);
        graphics.fill(trackX, trackY, trackX + trackW - 1, trackY + 1, 0xFF373737);
        graphics.fill(trackX, trackY, trackX + 1, trackY + trackH - 1, 0xFF373737);
        graphics.fill(trackX + 1, trackY + trackH - 1, trackX + trackW, trackY + trackH, 0xFFFFFFFF);
        graphics.fill(trackX + trackW - 1, trackY + 1, trackX + trackW, trackY + trackH, 0xFFFFFFFF);

        boolean canScroll = rows.size() > visibleRows;
        int thumbW = trackW - 2;
        int thumbH = 15;
        int thumbX = trackX + 1;
        int thumbY = trackY + 1 + (canScroll && maxScroll > 0 ? (int) ((double) scrollOffset / maxScroll * (trackH - 2 - thumbH)) : 0);
        int thumbBg = canScroll ? 0xFFC6C6C6 : 0xFF8B8B8B;
        graphics.fill(thumbX, thumbY, thumbX + thumbW, thumbY + thumbH, thumbBg);
        graphics.fill(thumbX, thumbY, thumbX + thumbW - 1, thumbY + 1, canScroll ? 0xFFFFFFFF : 0xFFA8A8A8);
        graphics.fill(thumbX, thumbY, thumbX + 1, thumbY + thumbH - 1, canScroll ? 0xFFFFFFFF : 0xFFA8A8A8);
        graphics.fill(thumbX + 1, thumbY + thumbH - 1, thumbX + thumbW, thumbY + thumbH, 0xFF555555);
        graphics.fill(thumbX + thumbW - 1, thumbY + 1, thumbX + thumbW, thumbY + thumbH, 0xFF555555);
        int gripCol = canScroll ? 0xFF6B6B6B : 0xFF555555;
        for (int g = 3; g <= 11; g += 2) {
            graphics.fill(thumbX + 2, thumbY + g, thumbX + thumbW - 2, thumbY + g + 1, gripCol);
        }

        graphics.nextStratum();
        ItemStack carried = screen.getMenu().getCarried();
        if (!carried.isEmpty()) {
            graphics.item(carried, mouseX - 8, mouseY - 8);
            graphics.itemDecorations(font, carried, mouseX - 8, mouseY - 8);
        }
        List<Component> tipLines = null;
        if (!hoveredStack.isEmpty()) {
            tipLines = new ArrayList<>(net.minecraft.client.gui.screens.Screen.getTooltipFromItem(Minecraft.getInstance(), hoveredStack));
            if (hoveredExtraTip != null) tipLines.addAll(hoveredExtraTip);
        } else if (hoveredExtraTip != null) {
            tipLines = hoveredExtraTip;
        }
        if (tipLines != null && !tipLines.isEmpty()) {
            drawTopTooltip(graphics, font, tipLines, mouseX, mouseY, screen.width, screen.height);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseClickPre(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        double mx = event.getMouseX(), my = event.getMouseY();
        int button = event.getButton();
        if (!modalOpen) {
            if (!TomsTerminalCraftingOverlay.isModalActive() && getButtonBounds(screen).contains(mx, my) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                TomsTerminalNetworkOverlay.closeModal();
                modalOpen = true; scrollOffset = 0; searchFilter = "";
                ProcessorTerminalPayload.requestSync();
                event.setCanceled(true);
            }
            return;
        }
        Rect modal = getModalBounds(screen);
        if (new Rect(modal.x() + modal.w() - 14, modal.y() + 3, 10, 10).contains(mx, my)) { modalOpen = false; event.setCanceled(true); return; }
        if (!modal.contains(mx, my)) {
            int invX = screen.leftPos + 6, invY = screen.topPos + screen.imageHeight - 84;
            int invW = screen.imageWidth - 12, invH = 80;
            boolean inPlayerInv = mx >= invX && mx < invX + invW && my >= invY && my < invY + invH;
            if (!inPlayerInv) {
                modalOpen = false;
                if (getButtonBounds(screen).contains(mx, my)) {
                    event.setCanceled(true);
                }
            }
            return;
        }
        List<DisplayRow> rows = buildFilteredRows();
        int listX = modal.x() + 4, listY = modal.y() + 29, listW = modal.w() - 22, rowH = 20, visibleRows = getVisibleRows(modal);
        int maxScroll = Math.max(0, rows.size() - visibleRows);
        if (rows.size() > visibleRows && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int trackX = listX + listW + 2, trackY = listY, trackH = visibleRows * rowH;
            if (mx >= trackX && mx <= trackX + 12 && my >= trackY && my <= trackY + trackH) {
                draggingScrollbar = true;
                scrollOffset = (int) Math.round(Math.max(0.0, Math.min(1.0, (my - trackY) / (double) trackH)) * maxScroll);
                event.setCanceled(true);
                return;
            }
        }
        int slotsStartX = listX + 1, slotStep = 16, upgradeX = slotsStartX + 8 * slotStep + 1;
        for (int r = 0; r < visibleRows; r++) {
            int idx = scrollOffset + r;
            if (idx >= rows.size() || !(rows.get(idx) instanceof ProcessorSlotsRow pr)) continue;
            int ry = listY + r * rowH;
            int off = pr.slotOffset();
            for (int s = 0; s < 8; s++) {
                int sx = slotsStartX + s * slotStep, sy = ry + 2;
                if (mx >= sx && mx < sx + 17 && my >= sy && my < sy + 16) {
                    ProcessorTerminalPayload.sendClickSlot(pr.entry().pos(), off + s, button == GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                    event.setCanceled(true);
                    return;
                }
            }
            boolean twoRows = pr.entry().cards().size() > 8;
            int uy = ry + 2;
            int baseUpgIdx = Math.max(8, pr.entry().cards().size());
            if (!twoRows) {
                if (mx >= upgradeX && mx < upgradeX + 18 && my >= uy && my < uy + 18) {
                    ProcessorTerminalPayload.sendClickSlot(pr.entry().pos(), baseUpgIdx, button == GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                    event.setCanceled(true);
                    return;
                }
                int px = upgradeX + 17;
                if (mx >= px && mx < px + 18 && my >= uy && my < uy + 18) {
                    ProcessorTerminalPayload.sendClickSlot(pr.entry().pos(), baseUpgIdx + 1, button == GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                    event.setCanceled(true);
                    return;
                }
            } else {
                int ux = upgradeX + 8;
                if (mx >= ux && mx < ux + 18 && my >= uy && my < uy + 18) {
                    ProcessorTerminalPayload.sendClickSlot(pr.entry().pos(), baseUpgIdx + (off == 0 ? 0 : 1), button == GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                    event.setCanceled(true);
                    return;
                }
            }
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseDragPre(ScreenEvent.MouseDragged.Pre event) {
        if (!modalOpen || !draggingScrollbar || !(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        Rect modal = getModalBounds(screen);
        int listY = modal.y() + 29, rowH = 20, visibleRows = getVisibleRows(modal), trackH = visibleRows * rowH;
        int maxScroll = Math.max(0, buildFilteredRows().size() - visibleRows);
        scrollOffset = (int) Math.round(Math.max(0.0, Math.min(1.0, (event.getMouseY() - listY) / (double) trackH)) * maxScroll);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseReleasePre(ScreenEvent.MouseButtonReleased.Pre event) {
        if (draggingScrollbar) { draggingScrollbar = false; if (modalOpen) event.setCanceled(true); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseScrollPre(ScreenEvent.MouseScrolled.Pre event) {
        if (!modalOpen || !(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        int maxScroll = Math.max(0, buildFilteredRows().size() - getVisibleRows(getModalBounds(screen)));
        int delta = event.getScrollDeltaY() > 0 ? -1 : (event.getScrollDeltaY() < 0 ? 1 : 0);
        if (delta != 0) scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + delta));
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyPressedPre(ScreenEvent.KeyPressed.Pre event) {
        if (!modalOpen || !(event.getScreen() instanceof AbstractStorageTerminalScreen<?>)) return;
        int key = event.getKeyCode();
        if (key == GLFW.GLFW_KEY_ESCAPE) { modalOpen = false; event.setCanceled(true); return; }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !searchFilter.isEmpty()) { searchFilter = searchFilter.substring(0, searchFilter.length() - 1); scrollOffset = 0; }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onCharTypedPre(ScreenEvent.CharacterTyped.Pre event) {
        if (!modalOpen || !(event.getScreen() instanceof AbstractStorageTerminalScreen<?>)) return;
        char c = (char) event.getCodePoint();
        if (c >= 32 && searchFilter.length() < 32) { searchFilter += c; scrollOffset = 0; }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onScreenClose(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof AbstractStorageTerminalScreen<?>) { modalOpen = false; draggingScrollbar = false; }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderTooltipPre(net.neoforged.neoforge.client.event.RenderTooltipEvent.Pre event) {
        if (!modalOpen) return;
        if (Minecraft.getInstance().screen instanceof AbstractStorageTerminalScreen<?> screen) {
            if (getModalBounds(screen).contains(event.getX(), event.getY())) {
                event.setCanceled(true);
            }
        }
    }

    private static void drawTopTooltip(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, List<Component> lines, int mx, int my, int screenW, int screenH) {
        int maxW = 0;
        for (Component c : lines) maxW = Math.max(maxW, font.width(c));
        int boxW = maxW + 8;
        int boxH = lines.size() * 10 + 6;
        int x = mx + 12;
        int y = my - 12;
        if (x + boxW > screenW - 4) x = Math.max(4, mx - boxW - 8);
        if (y + boxH > screenH - 4) y = Math.max(4, screenH - boxH - 4);
        if (y < 4) y = 4;
        graphics.fill(x - 1, y, x + boxW + 1, y + boxH, 0xF0100010);
        graphics.fill(x, y - 1, x + boxW, y + boxH + 1, 0xF0100010);
        graphics.fill(x, y, x + boxW, y + 1, 0x505000FF);
        graphics.fill(x, y + boxH - 1, x + boxW, y + boxH, 0x5028007F);
        graphics.fill(x, y + 1, x + 1, y + boxH - 1, 0x505000FF);
        graphics.fill(x + boxW - 1, y + 1, x + boxW, y + boxH - 1, 0x505000FF);
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(font, lines.get(i), x + 4, y + 4 + i * 10, 0xFFFFFFFF, true);
        }
    }

    private static void drawCompactSlot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 17, y + 17, 0xFF8B8B8B);
        graphics.fill(x, y, x + 16, y + 1, 0xFF373737);
        graphics.fill(x, y, x + 1, y + 16, 0xFF373737);
        graphics.fill(x + 1, y + 16, x + 17, y + 17, 0xFFFFFFFF);
        graphics.fill(x + 16, y + 1, x + 17, y + 17, 0xFFFFFFFF);
    }

    private static void drawGhostTexture(GuiGraphicsExtractor graphics, String texName, int x, int y) {
        Identifier tex = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "textures/item/" + texName);
        graphics.blit(RenderPipelines.GUI_TEXTURED, tex, x + 1, y + 1, 0.0F, 0.0F, 15, 15, 16, 16, 0x35FFFFFF);
    }

    private static void drawCompactItem(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, ItemStack stack, int x, int y) {
        graphics.item(stack, x + 1, y + 1);
        graphics.itemDecorations(font, stack, x + 1, y + 1);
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
