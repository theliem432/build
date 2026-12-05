package com.builder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Quy trinh mua do tu /ah:
 *  1. go /ah <ten mon>
 *  2. quet GUI, doc gia tu lore, chon listing re nhat co gia/item <= BuilderConfig.ahMaxPrice
 *  3. bam listing, neu co GUI xac nhan thi bam nut xac nhan
 *  4. dong GUI, quay lai xay
 * Neu khong co listing hop le -> abort (va neu che do AH+Order thi chuyen sang /order).
 */
public final class AhFlow {
    private AhFlow() {}

    private enum State { IDLE, WAIT_LIST, WAIT_CONFIRM, DONE }

    private static final Pattern PRICE = Pattern.compile("(?<![\\w.,])([0-9]+(?:[.,][0-9]+)*)\\s*([kKmMbB])?(?![\\w])");

    private static State state = State.IDLE;
    private static Item target;
    private static boolean fallbackToOrder;
    private static int timer;
    private static int timeout;
    private static int lastSyncId;

    public static boolean active() {
        return state != State.IDLE;
    }

    public static void start(MinecraftClient client, Item item, String searchName, boolean fallback) {
        if (active() || client.getNetworkHandler() == null) return;
        target = item;
        fallbackToOrder = fallback;
        state = State.WAIT_LIST;
        timer = 0;
        timeout = 0;
        lastSyncId = -1;
        client.getNetworkHandler().sendChatCommand("ah " + searchName);
    }

    public static void cancel(MinecraftClient client) {
        if (active()) {
            state = State.IDLE;
            fallbackToOrder = false;
            if (client.player != null) client.player.closeHandledScreen();
            AutoBuilder.status = "Da huy mua /ah";
        }
    }

    public static void tick(MinecraftClient client) {
        if (state == State.IDLE) return;
        if (client.player == null || client.interactionManager == null) {
            state = State.IDLE;
            return;
        }
        if (++timeout > 20 * 20) {
            fail(client, "Het gio khi mua tu /ah");
            return;
        }

        if (state == State.DONE) {
            if (++timer >= BuilderConfig.stepDelayTicks) {
                client.player.closeHandledScreen();
                state = State.IDLE;
                AutoBuilder.status = "Da mua tu /ah, tiep tuc xay";
            }
            return;
        }

        if (!(client.currentScreen instanceof HandledScreen<?> screen)) return;
        ScreenHandler h = screen.getScreenHandler();
        if (h.syncId == lastSyncId) return;          // van la GUI cu
        int containerSize = h.slots.size() - 36;
        if (containerSize <= 0 || !hasAnyItem(h, containerSize)) {
            timer = 0;                                // chua load xong
            return;
        }
        if (++timer < BuilderConfig.stepDelayTicks) return;
        timer = 0;

        switch (state) {
            case WAIT_LIST -> {
                int slot = findCheapest(h, containerSize, target);
                if (slot < 0) {
                    String why = BuilderConfig.ahMaxPrice > 0
                            ? "Khong co listing " + target.getName().getString() + " gia <= " + BuilderConfig.formatPrice(BuilderConfig.ahMaxPrice) + "/cai"
                            : "Khong co listing " + target.getName().getString() + " tren /ah";
                    fail(client, why);
                    return;
                }
                click(client, h, slot);
                state = State.WAIT_CONFIRM;
            }
            case WAIT_CONFIRM -> {
                // GUI moi (xac nhan) vua mo: tim nut xac nhan.
                int slot = findConfirm(h, containerSize);
                if (slot < 0) {
                    fail(client, "Khong tim thay nut xac nhan mua /ah");
                    return;
                }
                click(client, h, slot);
                state = State.DONE;
            }
            default -> { }
        }
    }

    /** Chon listing re nhat (gia/item) thoa gia toi da. Tra ve -1 neu khong co. */
    private static int findCheapest(ScreenHandler h, int containerSize, Item item) {
        int best = -1;
        double bestUnit = Double.MAX_VALUE;
        for (int i = 0; i < containerSize; i++) {
            ItemStack s = h.getSlot(i).getStack();
            if (s.isEmpty() || !s.isOf(item)) continue;
            double price = parsePrice(s);
            if (price < 0) continue;                  // khong doc duoc gia -> bo qua cho an toan
            double unit = price / Math.max(1, s.getCount());
            if (BuilderConfig.ahMaxPrice > 0 && unit > BuilderConfig.ahMaxPrice) continue;
            if (unit < bestUnit) {
                bestUnit = unit;
                best = i;
            }
        }
        return best;
    }

    /**
     * Doc gia tu lore, vi du "$1,500", "2.5k", "1m", "3b".
     * Uu tien dong co chu "price"/"gia"/"$"; neu khong co thi lay dong co hau to k/m/b.
     */
    static double parsePrice(ItemStack stack) {
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore == null) return -1;
        double fallback = -1;
        for (Text line : lore.lines()) {
            String str = line.getString();
            String low = str.toLowerCase(Locale.ROOT);
            boolean labeled = low.contains("$") || low.contains("price") || low.contains("giá")
                    || low.contains("gia") || low.contains("cost");
            Matcher m = PRICE.matcher(str);
            while (m.find()) {
                String suf = m.group(2);
                if (!labeled && suf == null) continue;
                double v = toNumber(m.group(1), suf);
                if (v < 0) continue;
                if (labeled) return v;
                if (fallback < 0) fallback = v;
            }
        }
        return fallback;
    }

    private static double toNumber(String num, String suf) {
        try {
            double mult = 1;
            if (suf != null) {
                switch (suf.toLowerCase(Locale.ROOT)) {
                    case "k" -> mult = 1_000;
                    case "m" -> mult = 1_000_000;
                    case "b" -> mult = 1_000_000_000;
                    default -> { }
                }
                num = num.replace(',', '.');          // "2,5k" = 2.5k
            } else {
                num = num.replace(",", "");           // "1,500" = 1500
            }
            return Double.parseDouble(num) * mult;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Nut xac nhan: ten chua "dong y"/"confirm"/"xac nhan"/"mua", hoac kinh xanh la/xanh luc. */
    private static int findConfirm(ScreenHandler h, int containerSize) {
        for (int i = 0; i < containerSize; i++) {
            ItemStack s = h.getSlot(i).getStack();
            if (s.isEmpty()) continue;
            String name = s.getName().getString().toLowerCase(Locale.ROOT);
            if (name.contains("confirm") || name.contains("xác nhận") || name.contains("xac nhan")
                    || name.contains("đồng ý") || name.contains("dong y") || name.contains("agree")
                    || name.contains("accept") || name.contains("yes") || name.contains("buy") || name.contains("mua")) {
                return i;
            }
        }
        for (int i = 0; i < containerSize; i++) {
            ItemStack s = h.getSlot(i).getStack();
            if (s.isOf(Items.LIME_STAINED_GLASS_PANE) || s.isOf(Items.GREEN_STAINED_GLASS_PANE)
                    || s.isOf(Items.LIME_CONCRETE) || s.isOf(Items.GREEN_CONCRETE)) {
                return i;
            }
        }
        return -1;
    }

    private static void click(MinecraftClient client, ScreenHandler h, int slot) {
        lastSyncId = h.syncId;
        client.interactionManager.clickSlot(h.syncId, slot, 0, SlotActionType.PICKUP, client.player);
    }

    private static boolean hasAnyItem(ScreenHandler h, int containerSize) {
        for (int i = 0; i < containerSize; i++) {
            if (!h.getSlot(i).getStack().isEmpty()) return true;
        }
        return false;
    }

    /** Loi: AH+Order thi chuyen sang /order, con lai thi bao loi va dong GUI. */
    private static void fail(MinecraftClient client, String reason) {
        state = State.IDLE;
        if (client.player != null) client.player.closeHandledScreen();
        if (fallbackToOrder) {
            fallbackToOrder = false;
            AutoBuilder.status = reason + " -> chuyen sang /order";
            if (client.player != null) {
                client.player.sendMessage(Text.literal("[Builder] " + reason + " -> /order"), true);
            }
            OrderFlow.start(client, target);
            return;
        }
        AutoBuilder.status = reason;
        if (client.player != null) {
            client.player.sendMessage(Text.literal("[Builder] " + reason), true);
        }
    }
}
