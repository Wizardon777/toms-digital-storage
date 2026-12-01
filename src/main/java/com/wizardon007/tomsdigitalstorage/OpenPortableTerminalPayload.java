package com.wizardon007.tomsdigitalstorage;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record OpenPortableTerminalPayload() implements CustomPacketPayload {
    public static final Type<OpenPortableTerminalPayload> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "open_portable_terminal"));

    public static final StreamCodec<ByteBuf, OpenPortableTerminalPayload> STREAM_CODEC =
        StreamCodec.unit(new OpenPortableTerminalPayload());

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenPortableTerminalPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;

            // 1. Check Curios slots first if Curios is loaded (slotIndex = -1 signals Curios slot)
            if (ModList.get().isLoaded("curios") && CuriosCompat.hasEquippedTerminal(player)) {
                ItemStack curioStack = CuriosCompat.getEquippedTerminal(player);
                player.openMenu(
                    new SimpleMenuProvider(
                        (id, inv, _) -> new PortableTerminalMenu(id, inv, -1),
                        curioStack.getHoverName()
                    ),
                    buf -> buf.writeInt(-1)
                );
                return;
            }

            // 2. Fallback: search player inventory / hotbar / offhand
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (stack.getItem() instanceof PortableTerminalItem) {
                    final int foundSlot = i;
                    player.openMenu(
                        new SimpleMenuProvider(
                            (id, inv, _) -> new PortableTerminalMenu(id, inv, foundSlot),
                            stack.getHoverName()
                        ),
                        buf -> buf.writeInt(foundSlot)
                    );
                    return;
                }
            }
        });
    }
}
