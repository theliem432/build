package com.builder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;

import java.util.Locale;

/**
 * Quy trinh nhan do tu /order:
 *  1. go /order
 *  2. bam o ruong (cot 7, hang 6 -> slot 51)
 *  3. bam vao vat pham dang can trong danh sach don
 *  4. bam nut "vut 1 stack"
 *  5. dong GUI, quay lai xay
 */
public final class OrderFlow {
    private OrderFlow() {}

    private enum State { IDLE, WAIT_MAIN, WAIT_LIST, WAIT_DETAIL, DONE }

    private static State state = State.IDLE;
    private static Item target;
    private static int timer;
    private static int timeout;
    private static int lastSyncId;

    public static boolean active() {
        return state != State.IDLE;
    }

    public static void start(MinecraftClient client, Item item) {
        if (active() || client.getNetworkHandler() == null) return;
        target = item;
        state = State.WAIT_MAIN;
        timer = 0;
        timeout = 0;
        lastSyncId = -1;
        client.getNetworkHandler().sendChatCommand("order");
    }

    public static void cancel(MinecraftClient client) {
        if (active()) abort(client, "Da huy nhan do");
    }

    public static void tick(MinecraftClient client) {
        if (state == State.IDLE) return;
        if (client.player == null || client.interactionManager == null) {
            state = State.IDLE;
            return;
        }
        if (++timeout > 20 * 20) {
            abort(client, "Het gio khi nhan do tu /order");
            return;
        }

        if (state == State.DONE) {
            if (++timer >= BuilderConfig.stepDelayTicks) {
                client.player.closeHandledScreen();
                state = State.IDLE;
                AutoBuilder.status = "Da nhan do, tiep tuc xay";
            }
            return;
        }

        if (!(client.currentScreen instanceof HandledScreen<?> screen)) return;
        ScreenHandler h = screen.getScreenHandler();
        if (h.syncId == lastSyncId) return;          // van la GUI cu
        int containerSize = h.slots.size() - 36;     // tru inventory nguoi choi
        if (containerSize <= 0 || !hasAnyItem(h, containerSize)) {
            timer = 0;                                // chua load xong
            return;
        }
        if (++timer < BuilderConfig.stepDelayTicks) return;
        timer = 0;

        switch (state) {
            case WAIT_MAIN -> {
                if (BuilderConfig.orderChestSlot >= containerSize) {
                    abort(client, "Slot ruong " + BuilderConfig.orderChestSlot + " ngoai GUI");
                    return;
                }
                click(client, h, BuilderConfig.orderChestSlot);
                state = State.WAIT_LIST;
            }
            case WAIT_LIST -> {
                int slot = findItem(h, containerSize, target);
                if (slot < 0) {
                    abort(client, "Khong thay don cho " + target.getName().getString());
                    return;
                }
                click(client, h, slot);
                state = State.WAIT_DETAIL;
            }
            case WAIT_DETAIL -> {
                int slot = findDropButton(h, containerSize);
                if (slot < 0) {
                    abort(client, "Khong tim thay nut vut 1 stack (dat 'Slot vut' trong Cai dat)");
                    return;
                }
                click(client, h, slot);
                state = State.DONE;
            }
            default -> { }
        }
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

    private static int findItem(ScreenHandler h, int containerSize, Item item) {
        for (int i = 0; i < containerSize; i++) {
            if (h.getSlot(i).getStack().isOf(item)) return i;
        }
        return -1;
    }

    /** Uu tien slot cau hinh; neu khong thi tim nut co ten chua "stack" / "vut" / "drop". */
    private static int findDropButton(ScreenHandler h, int containerSize) {
        if (BuilderConfig.orderDropSlot >= 0 && BuilderConfig.orderDropSlot < containerSize) {
            return BuilderConfig.orderDropSlot;
        }
        for (int i = 0; i < containerSize; i++) {
            ItemStack s = h.getSlot(i).getStack();
            if (s.isEmpty()) continue;
            String name = s.getName().getString().toLowerCase(Locale.ROOT);
            if (name.contains("stack") || name.contains("vứt") || name.contains("vut") || name.contains("drop")) {
                return i;
            }
        }
        return -1;
    }

    private static void abort(MinecraftClient client, String reason) {
        state = State.IDLE;
        AutoBuilder.status = reason;
        if (client.player != null) {
            client.player.closeHandledScreen();
            client.player.sendMessage(net.minecraft.text.Text.literal("[Builder] " + reason), true);
        }
    }
}
