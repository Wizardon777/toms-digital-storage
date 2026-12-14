package com.wizardon007.tomsdigitalstorage;

import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.menu.StorageTerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Nameable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public record ProcessorTerminalPayload(
    int action,
    GlobalPos targetProc,
    int slotIndex,
    boolean rightClick,
    List<ProcessorEntry> entries
) implements CustomPacketPayload {

    public static final int ACTION_REQUEST_SYNC = 0;
    public static final int ACTION_CLICK_SLOT = 1;
    public static final int ACTION_SYNC_RESPONSE = 2;

    public static final Type<ProcessorTerminalPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "processor_terminal"));

    public record ProcessorEntry(
        GlobalPos pos,
        String groupName,
        ItemStack targetIcon,
        boolean enabled,
        List<ItemStack> cards,
        ItemStack upgrade,
        ItemStack parallelUpgrade
    ) {
        public static final StreamCodec<RegistryFriendlyByteBuf, ProcessorEntry> CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, ProcessorEntry::pos,
            ByteBufCodecs.STRING_UTF8, ProcessorEntry::groupName,
            ItemStack.OPTIONAL_STREAM_CODEC, ProcessorEntry::targetIcon,
            ByteBufCodecs.BOOL, ProcessorEntry::enabled,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), ProcessorEntry::cards,
            ItemStack.OPTIONAL_STREAM_CODEC, ProcessorEntry::upgrade,
            ItemStack.OPTIONAL_STREAM_CODEC, ProcessorEntry::parallelUpgrade,
            ProcessorEntry::new
        );
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, ProcessorTerminalPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ProcessorTerminalPayload::action,
        GlobalPos.STREAM_CODEC, ProcessorTerminalPayload::targetProc,
        ByteBufCodecs.VAR_INT, ProcessorTerminalPayload::slotIndex,
        ByteBufCodecs.BOOL, ProcessorTerminalPayload::rightClick,
        ProcessorEntry.CODEC.apply(ByteBufCodecs.list()), ProcessorTerminalPayload::entries,
        ProcessorTerminalPayload::new
    );

    private static final GlobalPos DUMMY_POS = GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, BlockPos.ZERO);

    public static void requestSync() {
        ClientPacketDistributor.sendToServer(new ProcessorTerminalPayload(ACTION_REQUEST_SYNC, DUMMY_POS, -1, false, List.of()));
    }

    public static void sendClickSlot(GlobalPos procPos, int slotIndex, boolean rightClick) {
        ClientPacketDistributor.sendToServer(new ProcessorTerminalPayload(ACTION_CLICK_SLOT, procPos, slotIndex, rightClick, List.of()));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(ProcessorTerminalPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof StorageTerminalMenu menu)) return;
            StorageTerminalBlockEntity terminal = getTerminal(menu);
            if (terminal == null || !(terminal.getLevel() instanceof ServerLevel termLevel)) return;

            List<ProcessorBlockEntity> procs = collectConnectedProcessors(termLevel, terminal.getBlockPos());

            if (payload.action == ACTION_CLICK_SLOT && payload.slotIndex >= 0 && payload.slotIndex <= 17) {
                for (ProcessorBlockEntity proc : procs) {
                    if (proc.getLevel() != null
                        && proc.getLevel().dimension().equals(payload.targetProc.dimension())
                        && proc.getBlockPos().equals(payload.targetProc.pos())) {
                        handleSlotClick(player, menu, proc, payload.slotIndex, payload.rightClick);
                        break;
                    }
                }
            }

            List<ProcessorEntry> snapshot = buildSnapshot(procs);
            player.connection.send(new ProcessorTerminalPayload(ACTION_SYNC_RESPONSE, DUMMY_POS, -1, false, snapshot));
        });
    }

    private static void handleSlotClick(ServerPlayer player, StorageTerminalMenu menu, ProcessorBlockEntity proc, int slotIndex, boolean rightClick) {
        int cardSlots = proc.getCards().getSlots();
        if (slotIndex < 0 || slotIndex > cardSlots + 1) return;
        ModItemStackHandler handler = slotIndex < cardSlots ? proc.getCards() : proc.getUpgrades();
        int localSlot = slotIndex < cardSlots ? slotIndex : (slotIndex - cardSlots);
        ItemStack carried = menu.getCarried();
        ItemStack inSlot = handler.getStackInSlot(localSlot);

        if (carried.isEmpty()) {
            if (!inSlot.isEmpty()) {
                menu.setCarried(inSlot.copy());
                handler.setStackInSlot(localSlot, ItemStack.EMPTY);
                proc.setChanged();
            }
        } else if (handler.isItemValid(localSlot, carried)) {
            if (inSlot.isEmpty()) {
                handler.setStackInSlot(localSlot, carried.copyWithCount(1));
                carried.shrink(1);
                menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
                proc.setChanged();
            } else if (carried.getCount() == 1) {
                handler.setStackInSlot(localSlot, carried.copy());
                menu.setCarried(inSlot.copy());
                proc.setChanged();
            }
        }
        menu.broadcastChanges();
    }

    private static List<ProcessorBlockEntity> collectConnectedProcessors(ServerLevel termLevel, BlockPos origin) {
        List<ProcessorBlockEntity> list = new ArrayList<>();
        StorageNetworkHelper.forEachConnectedBlockEntity(termLevel, origin, (lvl, be) -> {
            if (be instanceof ProcessorBlockEntity proc && proc.isOnline()) {
                list.add(proc);
            }
        });
        return list;
    }

    private static List<ProcessorEntry> buildSnapshot(List<ProcessorBlockEntity> procs) {
        List<ProcessorEntry> list = new ArrayList<>();
        for (ProcessorBlockEntity proc : procs) {
            if (proc.getLevel() == null) continue;
            ItemStack icon = ItemStack.EMPTY;
            String groupName = proc.isAdvanced() ? "Advanced Processor" : "Processor";
            BlockPos invPos = proc.getPointedInventoryPos();
            if (invPos != null) {
                BlockState st = proc.getLevel().getBlockState(invPos);
                icon = new ItemStack(st.getBlock().asItem());
                groupName = st.getBlock().getName().getString();
                BlockEntity invBe = proc.getLevel().getBlockEntity(invPos);
                if (invBe instanceof Nameable n && n.hasCustomName() && n.getCustomName() != null) {
                    groupName = n.getCustomName().getString();
                }
            }
            if (!proc.getCustomName().isEmpty()) {
                groupName = proc.getCustomName();
            } else {
                net.minecraft.network.chat.Component compName = proc.components().get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
                if (compName != null && !compName.getString().isBlank()) {
                    groupName = compName.getString();
                }
            }
            int cardSlots = proc.getCards().getSlots();
            List<ItemStack> cards = new ArrayList<>(cardSlots);
            for (int i = 0; i < cardSlots; i++) {
                cards.add(proc.getCards().getStackInSlot(i).copy());
            }
            ItemStack upgrade = proc.getUpgrades().getStackInSlot(0).copy();
            ItemStack parallelUpgrade = proc.getUpgrades().getStackInSlot(1).copy();
            list.add(new ProcessorEntry(
                GlobalPos.of(proc.getLevel().dimension(), proc.getBlockPos()),
                groupName,
                icon,
                proc.isEnabled(),
                cards,
                upgrade,
                parallelUpgrade
            ));
        }
        list.sort(Comparator.comparing(ProcessorEntry::groupName, String.CASE_INSENSITIVE_ORDER)
            .thenComparingInt(e -> e.pos().pos().getX())
            .thenComparingInt(e -> e.pos().pos().getY())
            .thenComparingInt(e -> e.pos().pos().getZ()));
        return list;
    }

    private static StorageTerminalBlockEntity getTerminal(StorageTerminalMenu menu) {
        try {
            var field = StorageTerminalMenu.class.getDeclaredField("te");
            field.setAccessible(true);
            if (field.get(menu) instanceof StorageTerminalBlockEntity te) return te;
        } catch (ReflectiveOperationException ignored) {}
        return null;
    }

    public static void handleClient(ProcessorTerminalPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (payload.action == ACTION_SYNC_RESPONSE) {
                TomsTerminalProcessorOverlay.updateEntries(payload.entries);
            }
        });
    }
}
