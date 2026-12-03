package com.wizardon007.tomsdigitalstorage;

import net.minecraft.world.entity.player.Player;

public final class XpHelper {
    public static final int MB_PER_XP = 20;

    private XpHelper() {}

    public static boolean isLiquidXp(net.minecraft.world.level.material.Fluid fluid) {
        return fluid == ModFluids.LIQUID_XP_SOURCE.get() || fluid == ModFluids.LIQUID_XP_FLOWING.get();
    }

    public static boolean isLiquidXp(net.neoforged.neoforge.fluids.FluidStack stack) {
        return !stack.isEmpty() && isLiquidXp(stack.getFluid());
    }

    public static boolean isLiquidXp(net.neoforged.neoforge.transfer.fluid.FluidResource resource) {
        return !resource.isEmpty() && isLiquidXp(resource.getFluid());
    }


    /** Total XP points required to reach the start of {@code level} from level 0. */
    public static long getXpForLevel(int level) {
        if (level <= 0) return 0L;
        if (level <= 16) {
            return (long) level * level + 6L * level;
        }
        if (level <= 31) {
            return (long) (2.5 * level * level - 40.5 * level + 360.0);
        }
        return (long) (4.5 * level * level - 162.5 * level + 2220.0);
    }

    /** XP points needed to advance from {@code level} to {@code level + 1}. */
    public static int getXpBarCapacity(int level) {
        if (level < 0) return 7;
        if (level >= 30) return 112 + (level - 30) * 9;
        if (level >= 15) return 37 + (level - 15) * 5;
        return 7 + level * 2;
    }

    /** Exact total XP points currently held by the player (including partial bar progress). */
    public static long getPlayerTotalXp(Player player) {
        long base = getXpForLevel(player.experienceLevel);
        int barCap = getXpBarCapacity(player.experienceLevel);
        long progress = Math.round(player.experienceProgress * barCap);
        return Math.max(0L, base + progress);
    }

    /** Sets the player's exact total XP points without losing any points to rounding. */
    public static void setPlayerTotalXp(Player player, long totalXp) {
        long clamped = Math.max(0L, totalXp);
        int level = getLevelForXp(clamped);
        long remainder = clamped - getXpForLevel(level);
        int barCap = getXpBarCapacity(level);

        player.experienceLevel = level;
        player.experienceProgress = barCap > 0 ? Math.min(0.9999f, (float) remainder / (float) barCap) : 0.0f;
        player.totalExperience = (int) Math.min(Integer.MAX_VALUE, clamped);
    }

    /** Computes the exact level for a given total XP amount. */
    public static int getLevelForXp(long totalXp) {
        if (totalXp <= 0L) return 0;
        int low = 0;
        int high = 21863;
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            if (getXpForLevel(mid) <= totalXp) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low;
    }

    /** How many XP points should be taken from the player to deposit up to {@code levels} full levels. */
    public static long computeDepositForLevels(Player player, int levels) {
        long current = getPlayerTotalXp(player);
        if (current <= 0L) return 0L;
        int targetLevel = Math.max(0, player.experienceLevel - levels);
        if (levels == 1 && player.experienceProgress > 0.001f) {
            targetLevel = player.experienceLevel;
        }
        long targetXp = getXpForLevel(targetLevel);
        return Math.max(0L, current - targetXp);
    }

    /** How many XP points are needed from storage to grant the player up to {@code levels} levels. */
    public static long computeWithdrawForLevels(Player player, int levels) {
        long current = getPlayerTotalXp(player);
        int targetLevel = player.experienceLevel + levels;
        long targetXp = getXpForLevel(targetLevel);
        return Math.max(0L, targetXp - current);
    }
}
