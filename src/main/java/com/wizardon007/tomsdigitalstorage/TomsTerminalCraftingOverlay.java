package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.inventory.TerminalItemStack;
import com.tom.storagemod.menu.StorageTerminalMenu;
import com.tom.storagemod.screen.AbstractStorageTerminalScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@EventBusSubscriber(modid = TomsDigitalStorageAddon.MOD_ID, value = Dist.CLIENT)
public class TomsTerminalCraftingOverlay {
    private static List<NetworkCraftingPayload.CraftablePatternData> patterns = List.of();
    private static List<NetworkCraftingPayload.ActiveJobData> activeJobs = List.of();
    private static long lastSyncMs = 0L;
    private static Field searchFieldRef;

    private static NetworkCraftingPayload.CraftablePatternData activeModalPattern = null;
    private static boolean monitorModalOpen = false;
    private static int monitorScrollOffset = 0;
    private static int craftAmount = 1;
    private static String amountInputText = "1";
    private static boolean amountInputPristine = true;
    private static int ingredientScrollOffset = 0;
    private static boolean draggingScrollbar = false;
private static boolean draggingMonitorScrollbar = false;

    public static List<NetworkCraftingPayload.CraftablePatternData> getPatterns() { return patterns; }
    public static NetworkCraftingPayload.CraftablePatternData findChemicalPattern(String chemId) { if (chemId == null || chemId.isEmpty()) return null; for (var pat : patterns) if (pat.isChemicalPattern() && chemId.equals(pat.chemicalOutput().chemicalId())) return pat; return null; }
    public static NetworkCraftingPayload.CraftablePatternData findFluidPattern(Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) return null;
        for (NetworkCraftingPayload.CraftablePatternData p : patterns) {
            if (p.isFluidPattern() && p.fluidOutput().getFluid() == fluid) return p;
        }
        return null;
    }
    public static boolean isModalActive() { return activeModalPattern != null || monitorModalOpen; }
    public static void openExternalCraftModal(NetworkCraftingPayload.CraftablePatternData pattern) { openCraftModal(pattern); }
    public static void updateNetworkData(
        List<NetworkCraftingPayload.CraftablePatternData> list,
        List<NetworkCraftingPayload.ActiveJobData> jobs
    ) {
        patterns = list != null ? list : List.of();
        activeJobs = jobs != null ? jobs : List.of();
        lastSyncMs = System.currentTimeMillis();
    }

    public static net.minecraft.client.renderer.Rect2i getExclusionArea(AbstractStorageTerminalScreen<?> screen) {
        Rect r = getMonitorButtonBounds(screen);
        return new net.minecraft.client.renderer.Rect2i(r.x(), r.y(), r.w(), r.h());
    }

    private static Rect getMonitorButtonBounds(AbstractStorageTerminalScreen<?> screen) {
        int btnW = activeJobs.isEmpty() ? 44 : 50;
        int btnH = 18;
        int bx = Math.min(screen.width - btnW - 2, screen.leftPos + screen.imageWidth + 2);
        int by = Math.max(4, screen.topPos + 4) + 20;
        return new Rect(bx, by, btnW, btnH);
    }
private static NetworkCraftingPayload.CraftablePatternData findPattern(ItemStack stack) {
if (stack == null || stack.isEmpty()) return null;
for (NetworkCraftingPayload.CraftablePatternData p : patterns) {
if (ItemStack.isSameItemSameComponents(p.output(), stack)) {
return p;
}
}
return null;
}
private static String getSearchQuery(AbstractStorageTerminalScreen<?> screen) {
try {
if (searchFieldRef == null) {
searchFieldRef = AbstractStorageTerminalScreen.class.getDeclaredField("searchField");
searchFieldRef.setAccessible(true);
}
if (searchFieldRef.get(screen) instanceof EditBox box) {
return box.getValue().trim().toLowerCase(Locale.ROOT);
}
} catch (ReflectiveOperationException ignored) {}
return "";
}
private static void injectVirtualCraftables(AbstractStorageTerminalScreen<?> screen) {
if (TomsTerminalFluidOverlay.isFluidMode()) return;
StorageTerminalMenu menu = screen.getMenu();
if (menu == null || menu.itemListClientSorted == null || patterns.isEmpty()) return;
String query = getSearchQuery(screen);
boolean modSearch = query.startsWith("@");
String term = modSearch ? query.substring(1).trim() : query;
boolean addedAny = false;
for (NetworkCraftingPayload.CraftablePatternData p : patterns) {
ItemStack out = p.output();
if (out.isEmpty()) continue;
if (!term.isEmpty()) {
if (modSearch) {
String ns = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(out.getItem()).getNamespace().toLowerCase(Locale.ROOT);
if (!ns.contains(term)) continue;
} else {
String name = out.getHoverName().getString().toLowerCase(Locale.ROOT);
if (!name.contains(term)) continue;
}
}
boolean alreadyPresent = false;
for (TerminalItemStack existing : menu.itemListClientSorted) {
if (existing != null && !existing.getStack().isEmpty()
&& ItemStack.isSameItemSameComponents(existing.getStack(), out)) {
alreadyPresent = true;
break;
}
}
if (!alreadyPresent) {
menu.itemListClientSorted.add(new TerminalItemStack(out.copyWithCount(1), 0L));
addedAny = true;
}
}
if (addedAny) {
menu.scrollTo(0.0f);
}
}
@SubscribeEvent
    public static void onRenderTooltipPre(RenderTooltipEvent.Pre event) {
        if ((isModalActive() || TomsTerminalProcessorOverlay.isModalActive() || TomsTerminalNetworkOverlay.isModalActive()) && Minecraft.getInstance().screen instanceof AbstractStorageTerminalScreen<?>) {
            event.setCanceled(true);
        }
    }

@SubscribeEvent
public static void onScreenClosing(ScreenEvent.Closing event) {
if (event.getScreen() instanceof AbstractStorageTerminalScreen<?>) {
patterns = List.of();
activeJobs = List.of();
activeModalPattern = null;
monitorModalOpen = false;
draggingScrollbar = false;
craftAmount = 1;
}
}
@SubscribeEvent
public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
        GuiGraphicsExtractor graphics = event.getGuiGraphics();
long now = System.currentTimeMillis();
if (now - lastSyncMs >= 750L) {
lastSyncMs = now;
NetworkCraftingPayload.requestSync();
}
injectVirtualCraftables(screen);
}
@SubscribeEvent
public static void onForegroundRender(ScreenEvent.Render.Foreground event) {
if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
GuiGraphicsExtractor graphics = event.getGuiGraphics();
var font = Minecraft.getInstance().font;
int mouseX = event.getMouseX();
int mouseY = event.getMouseY();

Rect jobsBtn = getMonitorButtonBounds(screen);
String jobsLabel = activeJobs.isEmpty() ? "Jobs" : ("Jobs (" + activeJobs.size() + ")");
int jobsTint = monitorModalOpen ? 0xFF5A82B8 : (activeJobs.isEmpty() ? 0xFF9E9E9E : 0xFF7EA8B8);
drawButton(graphics, font, jobsBtn, jobsLabel, mouseX, mouseY, jobsTint, true);

StorageTerminalMenu menu = screen.getMenu();
if (menu == null || menu.storageSlotList == null || patterns.isEmpty()) return;
for (StorageTerminalMenu.SlotStorage slot : menu.storageSlotList) {
if (slot == null || slot.stack == null || slot.stack.getStack().isEmpty()) continue;
NetworkCraftingPayload.CraftablePatternData pattern = findPattern(slot.stack.getStack());
if (pattern == null) continue;
int sx = screen.leftPos + slot.xDisplayPosition;
int sy = screen.topPos + slot.yDisplayPosition;
graphics.pose().pushMatrix();
float scale = 0.75f;
graphics.pose().scale(scale, scale);
graphics.text(font, Component.literal("+").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD),
(int) ((sx + 1) / scale), (int) ((sy + 1) / scale), 0xFFFFFFFF, true);
graphics.pose().popMatrix();
if (activeModalPattern == null && !monitorModalOpen
&& mouseX >= sx && mouseX < sx + 16
&& mouseY >= sy && mouseY < sy + 16) {
long storedCount = slot.stack.getQuantity();
List tip = new ArrayList<>();
tip.add(slot.stack.getStack().getHoverName());
tip.add(Component.literal("Stored: " + storedCount).withStyle(ChatFormatting.GRAY));
boolean isRep = pattern.isReplicationPattern();
tip.add(Component.literal(isRep ? "+ Replicable via Replication Bridge" : "+ Craftable via Network Processor").withStyle(isRep ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA));
tip.add(Component.literal(storedCount == 0
? "Click to request craft"
: "Middle-Click (or Alt+Click) to request craft").withStyle(ChatFormatting.DARK_AQUA));
graphics.setComponentTooltipForNextFrame(font, tip, event.getMouseX(), event.getMouseY());
}
}
}
private record Rect(int x, int y, int w, int h) {
boolean contains(double mx, double my) {
return mx >= x && mx < x + w && my >= y && my < y + h;
}
}
private static void setCraftAmount(int value) {
craftAmount = Math.max(1, Math.min(4096, value));
amountInputText = String.valueOf(craftAmount);
amountInputPristine = true;
}

private static void openCraftModal(NetworkCraftingPayload.CraftablePatternData pattern) {
ingredientScrollOffset = 0;
draggingScrollbar = false;
activeModalPattern = pattern;
setCraftAmount((pattern.isFluidPattern() || pattern.isChemicalPattern()) ? 1 : Math.max(1, pattern.output().getCount()));
}

public static boolean isCraftRequestOpen() { return activeModalPattern != null; }
public static boolean isMonitorOpen() { return monitorModalOpen; }
public static void closeMonitorModal() { monitorModalOpen = false; }
private static void drawEditBox(GuiGraphicsExtractor g, int x, int y, int w, int h) { g.fill(x, y, x + w, y + h, 0xFFA0A0A0); g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF000000); }
private static int computeMaxCraftAmount(StorageTerminalMenu menu, NetworkCraftingPayload.CraftablePatternData pattern) {
    if (pattern == null) return 1;
    if (pattern.isReplicationPattern()) {
        long maxB = 4096L;
        for (var req : pattern.matterRequirements()) if (req.requiredPerItem() > 0) maxB = Math.min(maxB, req.availableInNetwork() / req.requiredPerItem());
        return (int) Math.max(1L, Math.min(4096L, maxB));
    }
    boolean isFl = pattern.isFluidPattern(), isCh = pattern.isChemicalPattern();
    int yield = isCh ? (int) Math.min(Integer.MAX_VALUE, Math.max(1L, pattern.chemicalOutput().amount())) : (isFl ? Math.max(1, pattern.fluidOutput().getAmount()) : Math.max(1, pattern.output().getCount()));
    int maxB = (isFl || isCh) ? 4096 : Math.max(1, (int) Math.ceil(4096.0 / yield)), lo = 1, hi = maxB, best = 0;
    while (lo <= hi) { int mid = (lo + hi) >>> 1; if (hasAllRequiredItems(menu, pattern, mid)) { best = mid; lo = mid + 1; } else hi = mid - 1; }
    if (best <= 0) return (isFl || isCh) ? 1 : yield;
    return (isFl || isCh) ? best : Math.min(4096, best * yield);
}
private static void closeCraftModal() {
activeModalPattern = null;
draggingScrollbar = false;
amountInputPristine = true;
}

private static long getStoredCount(StorageTerminalMenu menu, ItemStack target, boolean allowTagSubst) {
if (menu == null || target.isEmpty()) return 0L;
List<TerminalItemStack> list = menu.itemListClient != null ? menu.itemListClient : menu.itemListClientSorted;
if (list == null) return 0L;
long total = 0L;
long emptyBuckets = 0L;
for (TerminalItemStack entry : list) {
if (entry == null || entry.getStack().isEmpty()) continue;
if (PunchCardData.matchesIngredient(target, entry.getStack(), allowTagSubst)) {
total += entry.getQuantity();
}
if (entry.getStack().is(net.minecraft.world.item.Items.BUCKET)) {
emptyBuckets += entry.getQuantity();
}
}
FluidStack bucketFluid = ProcessorBlockEntity.getBucketFluid(target);
if (!bucketFluid.isEmpty() && emptyBuckets > 0L) {
long fluidBuckets = TomsTerminalFluidOverlay.getStoredFluidMb(bucketFluid) / 1000L;
total += Math.min(emptyBuckets, fluidBuckets);
}
return total;
}

private record TagPreview(ItemStack displayIcon, String resolvedNames) {}

private static TagPreview resolveTagPreview(StorageTerminalMenu menu, ItemStack template, String tagId, long needed) {
    if (menu == null || template.isEmpty()) return new TagPreview(template, "");
    List<TerminalItemStack> list = menu.itemListClient != null ? menu.itemListClient : menu.itemListClientSorted;
    if (list == null) return new TagPreview(template, "");
    long remaining = Math.max(1L, needed);
    ItemStack firstIcon = ItemStack.EMPTY;
    List<String> names = new ArrayList<>();
    for (TerminalItemStack entry : list) {
        if (entry == null || entry.getStack().isEmpty() || entry.getQuantity() <= 0) continue;
        if (PunchCardData.matchesIngredient(template, entry.getStack(), true, tagId)) {
            if (firstIcon.isEmpty()) firstIcon = entry.getStack().copyWithCount(1);
            String n = entry.getStack().getHoverName().getString();
            if (!names.contains(n)) names.add(n);
            remaining -= entry.getQuantity();
            if (remaining <= 0) break;
        }
    }
    if (firstIcon.isEmpty()) return new TagPreview(template, "");
    return new TagPreview(firstIcon, String.join(", ", names));
}

private record PlanDisplayRow(
    ItemStack stack,
    long count,
    long available,
    boolean isSubCraft,
    String customLabel,
    int matterColor
) {
    PlanDisplayRow(ItemStack stack, long count, long available, boolean isSubCraft) {
        this(stack, count, available, isSubCraft, "", 0);
    }
    boolean isMatterRow() {
        return matterColor != 0;
    }
    boolean isMissing() {
        return !isSubCraft && available < count;
    }
}

private static List<PlanDisplayRow> buildDisplayRows(CraftingPlanHelper.CraftPlan plan) {
    List<PlanDisplayRow> rows = new ArrayList<>();
    boolean allowTag = activeModalPattern != null && activeModalPattern.allowTagSubstitution();
    StorageTerminalMenu menu = (Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof StorageTerminalMenu tm) ? tm : null;
    for (CraftingPlanHelper.RawRequirement req : plan.rawRequirements()) {
        String tag = allowTag ? PunchCardData.resolvePrimaryTag(req.stack()) : "";
        TagPreview prev = !tag.isEmpty() ? resolveTagPreview(menu, req.stack(), tag, req.needed()) : new TagPreview(req.stack(), "");
        boolean merged = false;
        for (int i = 0; i < rows.size(); i++) {
            PlanDisplayRow ex = rows.get(i);
            if (ex.isSubCraft()) continue;
            String exTag = allowTag ? PunchCardData.resolvePrimaryTag(ex.stack()) : "";
            TagPreview exPrev = !exTag.isEmpty() ? resolveTagPreview(menu, ex.stack(), exTag, ex.count()) : new TagPreview(ex.stack(), "");
            boolean sameDisplay = ItemStack.isSameItemSameComponents(exPrev.displayIcon(), prev.displayIcon())
                || (!tag.isEmpty() && tag.equals(exTag));
            if (sameDisplay) {
                rows.set(i, new PlanDisplayRow(ex.stack(), ex.count() + req.needed(), Math.max(ex.available(), req.available()), false));
                merged = true;
                break;
            }
        }
        if (!merged) {
            rows.add(new PlanDisplayRow(req.stack(), req.needed(), req.available(), false));
        }
    }
    for (CraftingPlanHelper.CraftStep step : plan.steps()) {
        if (step.isSubCraft()) {
            rows.add(new PlanDisplayRow(step.pattern().output(), step.totalOutput(), step.totalOutput(), true));
        }
    }
    return rows;
}

private static CraftingPlanHelper.CraftPlan computeModalPlan(StorageTerminalMenu menu, NetworkCraftingPayload.CraftablePatternData pattern, int batches) {
    return CraftingPlanHelper.computePlan(
        pattern,
        batches,
        patterns,
        (stack, allowSubst) -> getStoredCount(menu, stack, allowSubst)
    );
}

private static boolean hasAllRequiredItems(StorageTerminalMenu menu, NetworkCraftingPayload.CraftablePatternData pattern, int batches) {
return computeModalPlan(menu, pattern, batches).canCraft();
}

private static Rect getModalBounds(AbstractStorageTerminalScreen<?> screen) {
int w = 212;
int h = 182;
int x = screen.leftPos + (screen.imageWidth - w) / 2;
int y = screen.topPos + (screen.imageHeight - h) / 2;
return new Rect(x, y, w, h);
}
private static String formatJobStatus(int statusCode) {
    return switch (statusCode) {
        case ProcessorBlockEntity.STATUS_CRAFTING -> "Crafting";
        case ProcessorBlockEntity.STATUS_MISSING_ITEMS -> "Missing";
        case ProcessorBlockEntity.STATUS_NO_MACHINE -> "Waiting for Machine";
        case ProcessorBlockEntity.STATUS_STORAGE_FULL -> "Full";
        default -> "Queued";
    };
}

private static int getJobStatusColor(int statusCode) {
    return switch (statusCode) {
        case ProcessorBlockEntity.STATUS_CRAFTING -> 0xFF7CE87C;
        case ProcessorBlockEntity.STATUS_MISSING_ITEMS,
             ProcessorBlockEntity.STATUS_NO_MACHINE,
             ProcessorBlockEntity.STATUS_STORAGE_FULL -> 0xFFFF7B7B;
        default -> 0xFFFFE07C;
    };
}

private static void renderMonitorModal(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, AbstractStorageTerminalScreen<?> screen, double mx, double my) {
    if (TomsTerminalProcessorOverlay.isModalActive() || TomsTerminalNetworkOverlay.isModalActive()) { monitorModalOpen = false; return; }
    TomsTerminalFluidOverlay.GridBounds m = TomsTerminalFluidOverlay.getStorageGridBounds(screen);
    TomsTerminalFluidOverlay.drawGridBackdrop(graphics, m);
    graphics.fill(screen.leftPos + 7, screen.topPos + 4, screen.leftPos + screen.imageWidth - 6, screen.topPos + 16, 0xFFC6C6C6);
    graphics.text(font, Component.literal("Crafting Jobs (" + activeJobs.size() + ")"), screen.leftPos + 8, screen.topPos + 6, 0xFF404040, false);
    int listX = m.x() + 3, listY = m.y() + 13, listW = m.w() - 21, listH = Math.max(20, m.h() - 32);
    drawSunkenBox(graphics, listX, listY, listW, listH);
    int rowH = 16, visibleRows = Math.max(1, (listH - 4) / rowH);
    monitorScrollOffset = Math.max(0, Math.min(Math.max(0, activeJobs.size() - visibleRows), monitorScrollOffset));
    if (activeJobs.isEmpty()) {
        String msg = "No active crafting jobs";
        graphics.text(font, Component.literal(msg), listX + (listW - font.width(msg)) / 2, listY + (listH - 8) / 2, 0xFFAAAAAA, true);
    } else {
        int contentW = listW - 18;
        for (int row = 0; row < visibleRows && monitorScrollOffset + row < activeJobs.size(); row++) {
            var job = activeJobs.get(monitorScrollOffset + row);
            int rowY = listY + 2 + row * rowH;
            graphics.fill(listX + 2, rowY, listX + 2 + contentW, rowY + rowH - 1, 0x33000000);
            int fillW = (contentW * Math.max(0, Math.min(1000, job.progressPermille()))) / 1000;
            if (fillW > 0) graphics.fill(listX + 2, rowY, listX + 2 + fillW, rowY + rowH - 1, job.statusCode() == ProcessorBlockEntity.STATUS_CRAFTING ? 0x5528A848 : 0x44407898);
            int curX = listX + 4;
            boolean isFl = job.output().isEmpty() && !job.fluidOutput().isEmpty();
            String pfx = isFl ? (job.totalItems() + "mB ") : (job.totalItems() + "x ");
            graphics.text(font, Component.literal(pfx), curX, rowY + 3, 0xFFFFFFFF, true); curX += font.width(pfx);
            if (isFl) {
                Fluid f = job.fluidOutput().getFluid();
                var fm = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(f.defaultFluidState());
                int tint = f.isSame(Fluids.WATER) ? 0xFF3F76E4 : (fm.tintSource() != null ? (0xFF000000 | fm.tintSource().color(f.defaultFluidState().createLegacyBlock())) : 0xFFFFFFFF);
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, fm.stillMaterial().sprite(), curX, rowY + 1, 12, 12, tint);
            } else {
                graphics.pose().pushMatrix(); graphics.pose().scale(0.75f, 0.75f);
                graphics.item(job.output(), (int) (curX / 0.75f), (int) ((rowY + 1) / 0.75f)); graphics.pose().popMatrix();
            }
            curX += 14;
            String st = " [" + formatJobStatus(job.statusCode()) + "]";
            int maxW = (listX + contentW) - curX - font.width(st) - 2;
            String rawNm = isFl ? job.fluidOutput().getHoverName().getString() : job.output().getHoverName().getString();
            String nm = maxW > 4 ? font.plainSubstrByWidth(rawNm, maxW) : "";
            graphics.text(font, Component.literal(nm), curX, rowY + 3, 0xFFFFFFFF, true);
            graphics.text(font, Component.literal(st), curX + font.width(nm), rowY + 3, getJobStatusColor(job.statusCode()), true);
            drawButton(graphics, font, new Rect(listX + listW - 17, rowY + 1, 13, 13), "x", mx, my, 0xFFA86868, true);
        }
    }
    TomsTerminalFluidOverlay.drawNativeScrollbar(graphics, m.x() + m.w() - 17, listY, 14, listH, activeJobs.size(), visibleRows, monitorScrollOffset);
    int btnY = m.y() + m.h() - 16;
    drawButton(graphics, font, new Rect(m.x() + 3, btnY, 64, 14), "Cancel All", mx, my, !activeJobs.isEmpty() ? 0xFFA87878 : 0xFF707070, !activeJobs.isEmpty());
    drawButton(graphics, font, new Rect(m.x() + m.w() - 45, btnY, 42, 14), "Back", mx, my, 0xFF9E9E9E, true);
}

@SubscribeEvent
public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
GuiGraphicsExtractor graphics = event.getGuiGraphics();
var font = Minecraft.getInstance().font;
double mx = event.getMouseX();
double my = event.getMouseY();

if (activeModalPattern == null && getMonitorButtonBounds(screen).contains(mx, my)) {
    TomsTerminalProcessorOverlay.drawTopTooltip(graphics, font, List.of(
        Component.literal("Crafting Jobs (" + activeJobs.size() + ")"),
        Component.literal(monitorModalOpen ? "Currently viewing active crafting jobs" : "Click to view or cancel active crafts").withStyle(ChatFormatting.GRAY)
    ), (int) mx, (int) my, screen.width, screen.height);
}
if (monitorModalOpen) {
renderMonitorModal(graphics, font, screen, mx, my);
return;
}

if (activeModalPattern == null) return;
Rect m = getModalBounds(screen);
graphics.nextStratum();
graphics.fill(screen.leftPos, screen.topPos,
screen.leftPos + screen.imageWidth, screen.topPos + screen.imageHeight, 0x80000000);

ModGuiHelper.drawRoundedPanel(graphics, m.x(), m.y(), m.w(), m.h());

// Title in classic GUI dark gray (#404040)
graphics.text(font, Component.literal("Network Craft Request"),
m.x() + 7, m.y() + 6, 0xFF404040, false);

// Recessed vanilla slot around output icon (item or fluid)
int slotX = m.x() + 7;
int slotY = m.y() + 19;
drawSunkenBox(graphics, slotX, slotY, 18, 18);
boolean isFluid = activeModalPattern.isFluidPattern();
boolean isChem = activeModalPattern.isChemicalPattern();
ItemStack out = activeModalPattern.output();
FluidStack fOut = activeModalPattern.fluidOutput();
int yield = isChem ? (int) Math.min(Integer.MAX_VALUE, Math.max(1L, activeModalPattern.chemicalOutput().amount())) : (isFluid ? Math.max(1, fOut.getAmount()) : Math.max(1, out.getCount()));
int batches = (isFluid || isChem) ? Math.max(1, craftAmount) : (int) Math.ceil((double) craftAmount / yield);
if (isChem) { var cOut = activeModalPattern.chemicalOutput(); com.wizardon007.tomsdigitalstorage.mekanism.MekanismClientHelper.renderChemicalIcon(graphics, cOut.getIdentifier(), slotX + 1, slotY + 1, 16); graphics.text(font, cOut.getDisplayName(), m.x() + 29, m.y() + 20, 0xFF404040, false); graphics.text(font, Component.literal("Batches (" + yield + " mB/batch = " + ((long) batches * yield) + " mB)"), m.x() + 29, m.y() + 30, 0xFF555555, false); } else if (isFluid) {
    Fluid f = fOut.getFluid();
    var fluidModel = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(f.defaultFluidState());
    TextureAtlasSprite sprite = fluidModel.stillMaterial().sprite();
    int tint = f.isSame(Fluids.WATER) ? 0xFF3F76E4 : (fluidModel.tintSource() != null ? (0xFF000000 | fluidModel.tintSource().color(f.defaultFluidState().createLegacyBlock())) : 0xFFFFFFFF);
    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, slotX + 1, slotY + 1, 16, 16, tint);
    graphics.text(font, fOut.getHoverName(), m.x() + 29, m.y() + 20, 0xFF404040, false);
    graphics.text(font, Component.literal("Batches (" + yield + " mB/batch = " + (batches * yield) + " mB)"), m.x() + 29, m.y() + 30, 0xFF555555, false);
} else {
    graphics.item(out, slotX + 1, slotY + 1);
    graphics.text(font, out.getHoverName(), m.x() + 29, m.y() + 20, 0xFF404040, false);
    graphics.text(font, Component.literal("Yield: " + yield + "/batch (" + batches + " batch" + (batches == 1 ? "" : "es") + ")"), m.x() + 29, m.y() + 30, 0xFF555555, false);
}

int amtY = m.y() + 42, boxX = m.x() + 7, boxW = m.w() - 56;
drawEditBox(graphics, boxX, amtY, boxW, 16);
graphics.text(font, Component.literal(amountInputText + (((System.currentTimeMillis() / 500L) % 2L == 0L) ? "_" : "")), boxX + 4, amtY + 4, 0xFFE0E0E0, true);
drawButton(graphics, font, new Rect(m.x() + m.w() - 45, amtY, 38, 16), "Max", mx, my, 0xFF757575, true);
int stepY = m.y() + 61;
drawButton(graphics, font, new Rect(m.x() + 7, stepY, 34, 16), "-64", mx, my, 0xFF757575, true);
drawButton(graphics, font, new Rect(m.x() + 43, stepY, 34, 16), "-10", mx, my, 0xFF757575, true);
drawButton(graphics, font, new Rect(m.x() + 79, stepY, 27, 16), "-1", mx, my, 0xFF757575, true);
drawButton(graphics, font, new Rect(m.x() + 108, stepY, 27, 16), "+1", mx, my, 0xFF757575, true);
drawButton(graphics, font, new Rect(m.x() + 137, stepY, 34, 16), "+10", mx, my, 0xFF757575, true);
drawButton(graphics, font, new Rect(m.x() + 173, stepY, 32, 16), "+64", mx, my, 0xFF757575, true);
boolean isRepModal = activeModalPattern.isReplicationPattern();
CraftingPlanHelper.CraftPlan plan = isRepModal ? null : computeModalPlan(screen.getMenu(), activeModalPattern, batches);
List<PlanDisplayRow> displayRows = new ArrayList<>();
boolean canCraft = true;
if (isRepModal) {
    for (var req : activeModalPattern.matterRequirements()) {
        long needed = req.requiredPerItem() * (long) batches;
        if (req.availableInNetwork() < needed) canCraft = false;
        displayRows.add(new PlanDisplayRow(ItemStack.EMPTY, needed, req.availableInNetwork(), false, req.matterName(), req.colorRgb()));
    }
} else { canCraft = plan.canCraft(); displayRows = buildDisplayRows(plan); }
int btnY = m.y() + 80;
drawButton(graphics, font, new Rect(m.x() + 33, btnY, 78, 16), isRepModal ? "Replicate" : "Start Craft", mx, my, canCraft ? 0xFF757575 : 0xFF555555, canCraft);
drawButton(graphics, font, new Rect(m.x() + 115, btnY, 64, 16), "Cancel", mx, my, 0xFF757575, true);
boolean hasSubCrafts = displayRows.stream().anyMatch(PlanDisplayRow::isSubCraft);
graphics.text(font, Component.literal(isRepModal ? "Required Matter:" : (hasSubCrafts ? "Crafting Plan & Materials:" : "Required Items:")), m.x() + 7, m.y() + 101, 0xFF404040, false);
int listX = m.x() + 7, listY = m.y() + 111, listW = m.w() - 14, listH = 64;
drawSunkenBox(graphics, listX, listY, listW, listH);
int visibleRows = 5;
int rowH = 12;
int maxScroll = Math.max(0, displayRows.size() - visibleRows);
if (ingredientScrollOffset > maxScroll) ingredientScrollOffset = maxScroll;
if (ingredientScrollOffset < 0) ingredientScrollOffset = 0;

boolean hasScrollbar = displayRows.size() > visibleRows;
int contentMaxX = listX + listW - (hasScrollbar ? 10 : 4);

for (int row = 0; row < visibleRows; row++) {
    int idx = ingredientScrollOffset + row;
    if (idx >= displayRows.size()) break;
    PlanDisplayRow entry = displayRows.get(idx);
    int rowY = listY + 3 + row * rowH;

    if (entry.isMissing()) {
        graphics.fill(listX + 2, rowY, contentMaxX + 2, rowY + rowH - 1, 0x66B02020);
    } else if (entry.isSubCraft()) {
        graphics.fill(listX + 2, rowY, contentMaxX + 2, rowY + rowH - 1, 0x55206090);
    }

    int curX = listX + 4;
    int textColor = entry.isMissing() ? 0xFFFF6B6B : (entry.isSubCraft() ? 0xFF7CE8FF : 0xFFFFFFFF);

    String countPrefix = (entry.isSubCraft() ? "+" : "") + entry.count() + "x ";
    graphics.text(font, Component.literal(countPrefix), curX, rowY + 1, textColor, true);
    curX += font.width(countPrefix);

    boolean isTaggedRow = !entry.isSubCraft() && activeModalPattern != null && activeModalPattern.allowTagSubstitution();
    String rowTag = isTaggedRow ? PunchCardData.resolvePrimaryTag(entry.stack()) : "";
    TagPreview preview = !rowTag.isEmpty()
        ? resolveTagPreview(screen.getMenu(), entry.stack(), rowTag, entry.count())
        : new TagPreview(entry.stack(), "");

    if (entry.isMatterRow()) {
        graphics.fill(curX + 1, rowY + 1, curX + 9, rowY + 9, 0xFF202020);
        graphics.fill(curX + 2, rowY + 2, curX + 8, rowY + 8, entry.matterColor());
        curX += 11;
    } else {
        graphics.pose().pushMatrix();
        float iconScale = 0.625f;
        graphics.pose().scale(iconScale, iconScale);
        graphics.item(preview.displayIcon(), (int) (curX / iconScale), (int) (rowY / iconScale));
        graphics.pose().popMatrix();
        curX += 12;
    }

    String statusSuffix = entry.isSubCraft()
        ? " (To Craft)"
        : (entry.isMissing() ? " (" + entry.available() + "/" + entry.count() + ")" : "");
    int suffixW = font.width(statusSuffix);
    int availW = contentMaxX - curX - suffixW;
    if (availW > 4) {
        String rawName = entry.isMatterRow() ? entry.customLabel() : entry.stack().getHoverName().getString();
        if (!rowTag.isEmpty()) {
            rawName = !preview.resolvedNames().isEmpty()
                ? preview.resolvedNames()
                : ("#" + rowTag);
        }
        String nameStr = font.plainSubstrByWidth(rawName, availW);
        int nameColor = (!entry.isMissing() && !rowTag.isEmpty()) ? 0xFFFFD700 : textColor;
        graphics.text(font, Component.literal(nameStr), curX, rowY + 1, nameColor, true);
        curX += font.width(nameStr);
    }
    if (!statusSuffix.isEmpty() && curX + suffixW <= contentMaxX + 2) {
        int suffixColor = entry.isSubCraft() ? 0xFFB8F2FF : 0xFFFF9E9E;
        graphics.text(font, Component.literal(statusSuffix), curX, rowY + 1, suffixColor, true);
    }
}

if (hasScrollbar) {
    int trackX = listX + listW - 7;
    int trackY = listY + 2;
    int trackH = listH - 4;
    graphics.fill(trackX, trackY, trackX + 5, trackY + trackH, 0xFF555555);
    int thumbH = Math.max(10, (int) ((double) visibleRows / displayRows.size() * trackH));
    int thumbY = trackY + (maxScroll > 0 ? (int) ((double) ingredientScrollOffset / maxScroll * (trackH - thumbH)) : 0);
    graphics.fill(trackX, thumbY, trackX + 5, thumbY + thumbH, 0xFFC6C6C6);
    graphics.fill(trackX, thumbY, trackX + 4, thumbY + 1, 0xFFFFFFFF);
    graphics.fill(trackX, thumbY, trackX + 1, thumbY + thumbH - 1, 0xFFFFFFFF);
}
}

private static List<ItemStack> getMergedInputs(NetworkCraftingPayload.CraftablePatternData pattern) {
List<ItemStack> mergedInputs = new ArrayList<>();
for (ItemStack raw : pattern.inputs()) {
if (raw.isEmpty()) continue;
boolean merged = false;
for (ItemStack existing : mergedInputs) {
if (ItemStack.isSameItemSameComponents(existing, raw)) {
existing.grow(raw.getCount());
merged = true;
break;
}
}
if (!merged) {
mergedInputs.add(raw.copy());
}
}
return mergedInputs;
}

private static void drawSunkenBox(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
graphics.fill(x, y, x + w, y + h, 0xFF8B8B8B);
graphics.fill(x, y, x + w - 1, y + 1, 0xFF373737);
graphics.fill(x, y, x + 1, y + h - 1, 0xFF373737);
graphics.fill(x + 1, y + h - 1, x + w, y + h, 0xFFFFFFFF);
graphics.fill(x + w - 1, y + 1, x + w, y + h, 0xFFFFFFFF);
}

private static void drawButton(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, Rect r, String label, double mx, double my, int baseColor, boolean enabled) {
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
private static void updateScrollFromMouseY(Rect m, double my) {
if (activeModalPattern == null) return;
int batchesCalc = activeModalPattern.isFluidPattern() ? Math.max(1, craftAmount) : (int) Math.ceil((double) craftAmount / Math.max(1, activeModalPattern.output().getCount()));
int totalRows = buildDisplayRows(computeModalPlan(Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof StorageTerminalMenu termMenu ? termMenu : null, activeModalPattern, batchesCalc)).size();
int visibleRows = 6;
int maxScroll = Math.max(0, totalRows - visibleRows);
if (maxScroll <= 0) {
ingredientScrollOffset = 0;
return;
}
int listY = m.y() + 94;
int listH = 80;
int trackY = listY + 2;
int trackH = listH - 4;
int thumbH = Math.max(10, (int) ((double) visibleRows / totalRows * trackH));
int travel = Math.max(1, trackH - thumbH);
double ratio = (my - trackY - thumbH / 2.0) / travel;
ratio = Math.max(0.0, Math.min(1.0, ratio));
ingredientScrollOffset = (int) Math.round(ratio * maxScroll);
}

@SubscribeEvent
public static void onMouseClick(ScreenEvent.MouseButtonPressed.Pre event) {
if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
double mx = event.getMouseX();
double my = event.getMouseY();

if (activeModalPattern == null && getMonitorButtonBounds(screen).contains(mx, my)) {
if (!monitorModalOpen) { TomsTerminalFluidOverlay.closeAllSecondaryViews(); monitorModalOpen = true; monitorScrollOffset = 0; TomsTerminalFluidOverlay.hideItemSlots(screen.getMenu()); NetworkCraftingPayload.requestSync(); }
event.setCanceled(true); return;
}
if (monitorModalOpen) {
TomsTerminalFluidOverlay.GridBounds m = TomsTerminalFluidOverlay.getStorageGridBounds(screen);
int listX = m.x() + 3, listY = m.y() + 13, listW = m.w() - 21, listH = Math.max(20, m.h() - 32), rowH = 16, visibleRows = Math.max(1, (listH - 4) / rowH);
int maxScroll = Math.max(0, activeJobs.size() - visibleRows);
if (activeJobs.size() > visibleRows && mx >= m.x() + m.w() - 17 && mx <= m.x() + m.w() - 3 && my >= listY && my <= listY + listH) {
draggingMonitorScrollbar = true;
monitorScrollOffset = (int) Math.round(Math.max(0.0, Math.min(1.0, (my - listY) / (double) Math.max(1, listH))) * maxScroll);
event.setCanceled(true); return;
}
for (int row = 0; row < visibleRows && monitorScrollOffset + row < activeJobs.size(); row++) {
int rowY = listY + 2 + row * rowH;
if (new Rect(listX + listW - 17, rowY + 1, 13, 13).contains(mx, my)) {
var job = activeJobs.get(monitorScrollOffset + row);
if (job.output().isEmpty() && !job.fluidOutput().isEmpty()) NetworkCraftingPayload.requestCancelFluidJob(job.fluidOutput());
else NetworkCraftingPayload.requestCancelJob(job.output());
event.setCanceled(true); return;
}
}
int btnY = m.y() + m.h() - 16;
if (new Rect(m.x() + 3, btnY, 64, 14).contains(mx, my) && !activeJobs.isEmpty()) { NetworkCraftingPayload.requestCancelAll(); event.setCanceled(true); return; }
if (new Rect(m.x() + m.w() - 45, btnY, 42, 14).contains(mx, my)) { TomsTerminalFluidOverlay.returnToSelectedStorageMode(screen.getMenu()); event.setCanceled(true); return; }
if (m.contains(mx, my)) { event.setCanceled(true); return; }
}
if (activeModalPattern != null) {
Rect m = getModalBounds(screen);
int amtY = m.y() + 42, stepY = m.y() + 61, btnY = m.y() + 80;
if (new Rect(m.x() + 7, amtY, m.w() - 56, 16).contains(mx, my)) amountInputPristine = true;
else if (new Rect(m.x() + m.w() - 45, amtY, 38, 16).contains(mx, my)) setCraftAmount(computeMaxCraftAmount(screen.getMenu(), activeModalPattern));
else if (new Rect(m.x() + 7, stepY, 34, 16).contains(mx, my)) setCraftAmount(craftAmount - 64);
else if (new Rect(m.x() + 43, stepY, 34, 16).contains(mx, my)) setCraftAmount(craftAmount - 10);
else if (new Rect(m.x() + 79, stepY, 27, 16).contains(mx, my)) setCraftAmount(craftAmount - 1);
else if (new Rect(m.x() + 108, stepY, 27, 16).contains(mx, my)) setCraftAmount(craftAmount + 1);
else if (new Rect(m.x() + 137, stepY, 34, 16).contains(mx, my)) setCraftAmount(craftAmount + 10);
else if (new Rect(m.x() + 173, stepY, 32, 16).contains(mx, my)) setCraftAmount(craftAmount + 64);
else if (new Rect(m.x() + 33, btnY, 78, 16).contains(mx, my)) {
boolean isFl = activeModalPattern.isFluidPattern(), isCh = activeModalPattern.isChemicalPattern();
int yield = isCh ? (int) Math.min(Integer.MAX_VALUE, Math.max(1L, activeModalPattern.chemicalOutput().amount())) : (isFl ? Math.max(1, activeModalPattern.fluidOutput().getAmount()) : Math.max(1, activeModalPattern.output().getCount()));
int batches = (isFl || isCh) ? Math.max(1, craftAmount) : (int) Math.ceil((double) craftAmount / yield);
if (hasAllRequiredItems(screen.getMenu(), activeModalPattern, batches)) {
if (isCh) NetworkCraftingPayload.requestChemicalCraft(activeModalPattern.chemicalOutput(), batches);
else if (isFl) NetworkCraftingPayload.requestFluidCraft(activeModalPattern.fluidOutput(), batches);
else NetworkCraftingPayload.requestCraft(activeModalPattern.output(), craftAmount);
closeCraftModal();
}
} else if (new Rect(m.x() + m.w() - 16, m.y() + 111, 10, 64).contains(mx, my)) { draggingScrollbar = true; updateScrollFromMouseY(m, my); }
else if (new Rect(m.x() + 115, btnY, 64, 16).contains(mx, my) || !m.contains(mx, my)) closeCraftModal();
event.setCanceled(true); return;
}
StorageTerminalMenu menu = screen.getMenu();
if (menu == null || menu.storageSlotList == null || patterns.isEmpty()) return;
int relMouseX = (int) mx - screen.leftPos;
int relMouseY = (int) my - screen.topPos;
for (StorageTerminalMenu.SlotStorage slot : menu.storageSlotList) {
if (slot == null || slot.stack == null || slot.stack.getStack().isEmpty()) continue;
int sx = slot.xDisplayPosition;
int sy = slot.yDisplayPosition;
if (relMouseX >= sx && relMouseX < sx + 16 && relMouseY >= sy && relMouseY < sy + 16) {
NetworkCraftingPayload.CraftablePatternData pattern = findPattern(slot.stack.getStack());
if (pattern != null) {
long stored = slot.stack.getQuantity();
boolean triggerCraft = (stored == 0 && event.getButton() == 0)
|| event.getButton() == 2
|| (event.getButton() == 0 && Minecraft.getInstance().hasAltDown());
if (triggerCraft) {
openCraftModal(pattern);
event.setCanceled(true);
return;
}
}
}
}
}
@SubscribeEvent
public static void onCharacterTyped(ScreenEvent.CharacterTyped.Pre event) {
if (activeModalPattern == null) return;
if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?>)) return;
char c = (char) event.getCodePoint();
if (c >= '0' && c <= '9') {
String next = amountInputPristine ? String.valueOf(c) : (amountInputText + c);
amountInputPristine = false;
try {
int parsed = Integer.parseInt(next);
if (parsed > 4096) parsed = 4096;
if (parsed <= 0) {
amountInputText = "0";
craftAmount = 1;
} else {
amountInputText = String.valueOf(parsed);
craftAmount = parsed;
}
} catch (NumberFormatException ignored) {
setCraftAmount(4096);
}
}
event.setCanceled(true);
}
@SubscribeEvent
public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
if (activeModalPattern == null) return;
if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
int key = event.getKeyCode();
if (key == 256) { // GLFW_KEY_ESCAPE
closeCraftModal();
event.setCanceled(true);
return;
}
if (key == 259) { // GLFW_KEY_BACKSPACE
amountInputPristine = false;
if (amountInputText.length() > 1) {
amountInputText = amountInputText.substring(0, amountInputText.length() - 1);
int parsed = Integer.parseInt(amountInputText);
craftAmount = Math.max(1, parsed);
} else {
amountInputText = "1";
craftAmount = 1;
amountInputPristine = true;
}
event.setCanceled(true);
return;
}
if (key == 257 || key == 335) { // GLFW_KEY_ENTER / GLFW_KEY_KP_ENTER
boolean isFl = activeModalPattern.isFluidPattern(); boolean isCh = activeModalPattern.isChemicalPattern();
int yield = isCh ? (int) Math.min(Integer.MAX_VALUE, Math.max(1L, activeModalPattern.chemicalOutput().amount())) : (isFl ? Math.max(1, activeModalPattern.fluidOutput().getAmount()) : Math.max(1, activeModalPattern.output().getCount()));
int batches = (isFl || isCh) ? Math.max(1, craftAmount) : (int) Math.ceil((double) craftAmount / yield);
if (hasAllRequiredItems(screen.getMenu(), activeModalPattern, batches)) {
if (isCh) { NetworkCraftingPayload.requestChemicalCraft(activeModalPattern.chemicalOutput(), batches); } else if (isFl) { NetworkCraftingPayload.requestFluidCraft(activeModalPattern.fluidOutput(), batches); }
else { NetworkCraftingPayload.requestCraft(activeModalPattern.output(), craftAmount); }
closeCraftModal();
}
event.setCanceled(true);
return;
}
event.setCanceled(true);
}
@SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
public static void onMouseScroll(ScreenEvent.MouseScrolled.Pre event) {
if (monitorModalOpen && event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen) {
var m = TomsTerminalFluidOverlay.getStorageGridBounds(screen);
int listH = Math.max(20, m.h() - 32), visibleRows = Math.max(1, (listH - 4) / 16);
int maxScroll = Math.max(0, activeJobs.size() - visibleRows);
if (event.getScrollDeltaY() < 0) monitorScrollOffset = Math.min(maxScroll, monitorScrollOffset + 1);
else if (event.getScrollDeltaY() > 0) monitorScrollOffset = Math.max(0, monitorScrollOffset - 1);
event.setCanceled(true); return;
}
if (activeModalPattern == null || !(event.getScreen() instanceof AbstractStorageTerminalScreen<?>)) return;
int batchesCalc = activeModalPattern.isFluidPattern() ? Math.max(1, craftAmount) : (int) Math.ceil((double) craftAmount / Math.max(1, activeModalPattern.output().getCount()));
int totalRows = buildDisplayRows(computeModalPlan(Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof StorageTerminalMenu termMenu ? termMenu : null, activeModalPattern, batchesCalc)).size();
int maxScroll = Math.max(0, totalRows - 5);
if (event.getScrollDeltaY() < 0) ingredientScrollOffset = Math.min(maxScroll, ingredientScrollOffset + 1);
else if (event.getScrollDeltaY() > 0) ingredientScrollOffset = Math.max(0, ingredientScrollOffset - 1);
event.setCanceled(true);
}
@SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
public static void onMouseDrag(ScreenEvent.MouseDragged.Pre event) {
if (!(event.getScreen() instanceof AbstractStorageTerminalScreen<?> screen)) return;
if (draggingMonitorScrollbar && monitorModalOpen) {
var m = TomsTerminalFluidOverlay.getStorageGridBounds(screen);
int listY = m.y() + 13, listH = Math.max(20, m.h() - 32), visibleRows = Math.max(1, (listH - 4) / 16);
int maxScroll = Math.max(0, activeJobs.size() - visibleRows);
monitorScrollOffset = (int) Math.round(Math.max(0.0, Math.min(1.0, (event.getMouseY() - listY) / (double) Math.max(1, listH))) * maxScroll);
event.setCanceled(true); return;
}
if (!draggingScrollbar || activeModalPattern == null) return;
updateScrollFromMouseY(getModalBounds(screen), event.getMouseY());
event.setCanceled(true);
}
@SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
public static void onMouseRelease(ScreenEvent.MouseButtonReleased.Pre event) {
if (draggingMonitorScrollbar) { draggingMonitorScrollbar = false; event.setCanceled(true); }
if (draggingScrollbar) { draggingScrollbar = false; event.setCanceled(true); }
}
}
