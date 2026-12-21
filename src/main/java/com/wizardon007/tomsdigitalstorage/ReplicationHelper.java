package com.wizardon007.tomsdigitalstorage;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import java.util.List;

public final class ReplicationHelper {
    private ReplicationHelper() {}
    public static boolean isLoaded() { return ModList.get().isLoaded("replication"); }

    public static List<NetworkCraftingPayload.CraftablePatternData> collectPatterns(ServerLevel level, BlockPos origin) {
        return isLoaded() ? com.wizardon007.tomsdigitalstorage.replication.ReplicationCompat.collectPatterns(level, origin) : List.of();
    }
public static List<NetworkCraftingPayload.ActiveJobData> collectActiveJobs(ServerLevel level, BlockPos origin) {
return isLoaded() ? com.wizardon007.tomsdigitalstorage.replication.ReplicationCompat.collectActiveJobs(level, origin) : List.of();
}
public static boolean tryDispatchReplication(ServerLevel level, BlockPos origin, ServerPlayer player, ItemStack target, int amount) {
return isLoaded() && com.wizardon007.tomsdigitalstorage.replication.ReplicationCompat.tryDispatchReplication(level, origin, player, target, amount);
}
public static boolean cancelMatchingJob(ServerLevel level, BlockPos origin, ItemStack target) {
return isLoaded() && com.wizardon007.tomsdigitalstorage.replication.ReplicationCompat.cancelMatchingJob(level, origin, target);
}
public static void cancelAllJobs(ServerLevel level, BlockPos origin) {
if (isLoaded()) com.wizardon007.tomsdigitalstorage.replication.ReplicationCompat.cancelAllJobs(level, origin);
}
}
