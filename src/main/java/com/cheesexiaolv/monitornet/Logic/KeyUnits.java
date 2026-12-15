package com.cheesexiaolv.monitornet.Logic;

import javax.annotation.Nullable;

import appeng.api.stacks.AEKey;

/**
 * Shared {@link AEKey} unit derivation and large-unit scaling helpers.
 *
 * <p>Derived purely from {@code AEKeyType#getUnitSymbol()} and
 * {@code AEKeyType#getAmountPerUnit()}, so items, fluids, chemicals, mana, etc. all follow one rule
 * across parts, menus, and screens.
 */
public final class KeyUnits {

    private KeyUnits() {
    }

    /** Whether {@code key} has both small and large display units (e.g. fluid mB / B). */
    public static boolean hasUnitChoice(@Nullable AEKey key) {
        if (key == null) {
            return false;
        }
        var type = key.getType();
        return type.getUnitSymbol() != null && type.getAmountPerUnit() > 1;
    }

    /** Display unit suffix for {@code key} ({@code ""} for items, {@code "mB"}/{@code "B"} for fluids). */
    public static String valueUnit(@Nullable AEKey key, boolean largeUnit) {
        if (key == null) {
            return "";
        }
        var type = key.getType();
        String symbol = type.getUnitSymbol();
        if (symbol == null) {
            return "";
        }
        boolean divisible = type.getAmountPerUnit() > 1;
        return divisible ? (largeUnit ? symbol : "m" + symbol) : symbol;
    }

    /** Convert a base amount/rate to display units (divides by {@code getAmountPerUnit()} if {@code largeUnit}). */
    public static double displayValue(@Nullable AEKey key, double baseValue, boolean largeUnit) {
        if (!largeUnit || key == null) {
            return baseValue;
        }
        var type = key.getType();
        int perUnit = Math.max(1, type.getAmountPerUnit());
        boolean divisible = type.getUnitSymbol() != null && perUnit > 1;
        return divisible ? baseValue / perUnit : baseValue;
    }

    /** Scale a series array in-place into large units when applicable. */
    public static void scaleToLargeUnit(@Nullable AEKey key, float[] values) {
        if (key == null || values.length == 0) {
            return;
        }
        var type = key.getType();
        int perUnit = Math.max(1, type.getAmountPerUnit());
        if (perUnit > 1 && type.getUnitSymbol() != null) {
            float factor = 1f / perUnit;
            for (int i = 0; i < values.length; i++) {
                values[i] *= factor;
            }
        }
    }

    /** Chart Y-axis / rate unit string for the given key, large-unit flag, routine, and metric. */
    public static String chartUnit(@Nullable AEKey key, boolean largeUnit, int routineOrdinal,
            ThroughputHistory.Metric metric) {
        String valueUnit = valueUnit(key, largeUnit);
        String rateUnit = TerminalSettings.routineUnit(routineOrdinal);
        return switch (metric) {
            case AMOUNT -> valueUnit;
            case RATE -> valueUnit + "/" + rateUnit;
            case ACCELERATION -> valueUnit + "/" + rateUnit + "/s";
        };
    }
}
