package com.builder;

/** Cau hinh runtime (chua luu ra file). */
public final class BuilderConfig {
    private BuilderConfig() {}

    /** So tick cho moi lan dat block. 1 tick = 50ms. */
    public static int delayTicks = 2;
    /** So block toi da dat moi lan. */
    public static int blocksPerAction = 1;
    /** Tam voi (block). Vanilla la 4.5 (survival) / 5 (creative). */
    public static double reach = 4.5;
    /** Creative: tu cap block. Survival: lay tu inventory. */
    public static boolean autoSupply = true;
    /** Tu xoay huong ve block can dat: 0 = tat, 1 = xoay that (camera quay), 2 = xoay ngam (chi gui goi tin, camera khong quay). */
    public static int rotateMode = 1;
    public static final String[] ROTATE_NAMES = {"Tắt", "Xoay thật", "Xoay ngầm"};

    /** Cach lay do khi thieu: 0 = tat, 1 = /ah, 2 = /ah roi /order (AH khong co / qua dat thi sang order), 3 = /order. */
    public static int missingMode = 1;
    public static final String[] MODE_NAMES = {"Tắt", "/ah", "/ah + /order", "/order"};
    /** AH: gia toi da cho MOI 1 item (0 = khong gioi han). */
    public static long ahMaxPrice = 0;

    /** /order: slot ruong (cot 7, hang 6 -> (6-1)*9 + (7-1) = 51). */
    public static int orderChestSlot = 51;
    /** /order: slot nut "vut 1 stack" (cot 8, hang 2 -> (2-1)*9 + (8-1) = 16). -1 = tu tim theo ten nut. */
    public static int orderDropSlot = 16;
    /** So tick cho giua cac lan bam trong GUI. */
    public static int stepDelayTicks = 8;

    /** Buoc tang/giam gia theo do lon: 500 / 5k / 50k / 500k. */
    public static long priceStep(long v) {
        if (v < 10_000) return 500;
        if (v < 100_000) return 5_000;
        if (v < 1_000_000) return 50_000;
        return 500_000;
    }

    public static String formatPrice(long v) {
        if (v <= 0) return "Không giới hạn";
        if (v >= 1_000_000_000L && v % 1_000_000_000L == 0) return "$" + (v / 1_000_000_000L) + "b";
        if (v >= 1_000_000 && v % 1_000_000 == 0) return "$" + (v / 1_000_000) + "m";
        if (v >= 1_000 && v % 1_000 == 0) return "$" + (v / 1_000) + "k";
        return "$" + v;
    }
    /** Khoang cach toi thieu giua 2 lan go /ah (giay). */
    public static int ahCooldownSeconds = 15;
    /** Tu dong dung khi het vat lieu. */
    public static boolean stopWhenOutOfItems = false;
}
