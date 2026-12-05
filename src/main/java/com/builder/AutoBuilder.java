package com.builder;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.CreativeInventoryActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public final class AutoBuilder {
    private AutoBuilder() {}

    public static boolean enabled = false;
    public static int total = 0;
    public static int placed = 0;
    public static String status = "San sang";

    private static int cooldown = 0;
    private static int ahCooldown = 0;
    public static String lastMissing = "";

    public static int remaining() {
        return Math.max(0, total - placed);
    }

    public static void toggle(MinecraftClient client) {
        if (enabled) {
            stop("Da dung");
        } else {
            start(client);
        }
    }

    public static void start(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            return;
        }
        LitematicaBridge.Region region = LitematicaBridge.getSelectedRegion();
        if (region == null || LitematicaBridge.getSchematicWorld() == null) {
            status = "Chua chon schematic trong Litematica";
            message(client, status);
            return;
        }
        rescan(client);
        placed = 0;
        enabled = true;
        cooldown = 0;
        status = "Dang xay";
        message(client, "Bat dau xay: " + region.name());
    }

    public static void stop(String reason) {
        enabled = false;
        status = reason;
    }

    /** Dem so block can xay (quet toan bo vung, chi goi khi bam nut). */
    public static void rescan(MinecraftClient client) {
        LitematicaBridge.Region r = LitematicaBridge.getSelectedRegion();
        var schem = LitematicaBridge.getSchematicWorld();
        if (r == null || schem == null || client.world == null) {
            total = 0;
            return;
        }
        int count = 0;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int y = r.minY(); y <= r.maxY(); y++) {
            for (int z = r.minZ(); z <= r.maxZ(); z++) {
                for (int x = r.minX(); x <= r.maxX(); x++) {
                    pos.set(x, y, z);
                    BlockState want = LitematicaBridge.getSchematicState(schem, pos);
                    if (want.isAir()) continue;
                    if (client.world.getBlockState(pos).equals(want)) continue;
                    count++;
                }
            }
        }
        total = count;
        placed = 0;
    }

    public static void tick(MinecraftClient client) {
        if (!enabled) return;
        if (OrderFlow.active() || AhFlow.active()) return; // dang lay do tu /ah hoac /order
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null || client.interactionManager == null) {
            stop("Mat ket noi");
            return;
        }
        if (ahCooldown > 0) {
            ahCooldown--;
        }
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        cooldown = Math.max(0, BuilderConfig.delayTicks - 1);

        LitematicaBridge.Region r = LitematicaBridge.getSelectedRegion();
        var schem = LitematicaBridge.getSchematicWorld();
        if (r == null || schem == null) {
            stop("Mat schematic");
            return;
        }

        int done = 0;
        int radius = (int) Math.ceil(BuilderConfig.reach);
        BlockPos center = player.getBlockPos();
        Vec3d eye = player.getEyePos();
        double reachSq = BuilderConfig.reach * BuilderConfig.reach;

        int x0 = Math.max(r.minX(), center.getX() - radius);
        int x1 = Math.min(r.maxX(), center.getX() + radius);
        int y0 = Math.max(r.minY(), center.getY() - radius);
        int y1 = Math.min(r.maxY(), center.getY() + radius);
        int z0 = Math.max(r.minZ(), center.getZ() - radius);
        int z1 = Math.min(r.maxZ(), center.getZ() + radius);

        boolean sawNeeded = false;
        boolean missingItem = false;
        Item missingItemRef = null;
        BlockPos.Mutable pos = new BlockPos.Mutable();

        // Xay tu duoi len de co block de tua vao.
        for (int y = y0; y <= y1 && done < BuilderConfig.blocksPerAction; y++) {
            for (int z = z0; z <= z1 && done < BuilderConfig.blocksPerAction; z++) {
                for (int x = x0; x <= x1 && done < BuilderConfig.blocksPerAction; x++) {
                    pos.set(x, y, z);
                    BlockState want = LitematicaBridge.getSchematicState(schem, pos);
                    if (want.isAir()) continue;

                    BlockState have = world.getBlockState(pos);
                    if (have.equals(want)) continue;
                    if (!have.isAir() && !have.isReplaceable()) continue; // sai block: khong pha

                    sawNeeded = true;
                    if (pos.getSquaredDistance(eye) > reachSq) continue;

                    BlockHitResult hit = findPlacementFace(world, pos.toImmutable());
                    if (hit == null) continue;

                    Item item = want.getBlock().asItem();
                    if (item == net.minecraft.item.Items.AIR) continue;
                    if (!selectItem(client, player, item)) {
                        missingItem = true;
                        if (missingItemRef == null) missingItemRef = item;
                        continue;
                    }

                    rotateTo(client, player, hit.getPos());
                    client.interactionManager.interactBlock(player, Hand.MAIN_HAND, hit);
                    player.swingHand(Hand.MAIN_HAND);
                    placed++;
                    done++;
                }
            }
        }

        if (done == 0) {
            if (missingItem && BuilderConfig.stopWhenOutOfItems) {
                stop("Het vat lieu");
            } else if (missingItem) {
                status = "Thieu vat lieu";
                if (missingItemRef != null) {
                    lastMissing = searchName(missingItemRef);
                    if (BuilderConfig.missingMode != 0) {
                        requestAuctionHouse(client, missingItemRef);
                    }
                }
            } else if (sawNeeded) {
                status = "Dang cho (ngoai tam / chua co cho tua)";
            } else {
                status = "Khong con block nao trong tam";
            }
        } else {
            status = "Dang xay";
        }
    }

    /** Xoay ve diem dat block de khong can dung dung huong. Gui goi tin xoay truoc khi dat de server dung huong moi. */
    private static void rotateTo(MinecraftClient client, ClientPlayerEntity player, Vec3d target) {
        if (BuilderConfig.rotateMode == 0 || client.getNetworkHandler() == null) return;
        Vec3d eye = player.getEyePos();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horiz));
        pitch = Math.max(-90f, Math.min(90f, pitch));
        if (BuilderConfig.rotateMode == 1) {
            player.setYaw(yaw);
            player.setPitch(pitch);
        }
        client.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(
                yaw, pitch, player.isOnGround(), player.horizontalCollision));
    }

    /** Ten dung de tim tren /ah, vi du "oak planks". */
    private static String searchName(Item item) {
        return net.minecraft.registry.Registries.ITEM.getId(item).getPath().replace('_', ' ');
    }

    /** Lay do khi thieu theo BuilderConfig.missingMode (co cooldown, khong chay khi dang mo GUI). */
    public static void requestAuctionHouse(MinecraftClient client, Item missing) {
        if (ahCooldown > 0 || lastMissing.isEmpty()) return;
        if (client.currentScreen != null || client.getNetworkHandler() == null) return;
        ahCooldown = Math.max(20, BuilderConfig.ahCooldownSeconds * 20);
        switch (BuilderConfig.missingMode) {
            case 3 -> {
                status = "Dang nhan do tu /order";
                OrderFlow.start(client, missing);
            }
            case 2 -> {
                status = "Dang mua tu /ah (het thi /order)";
                AhFlow.start(client, missing, lastMissing, true);
            }
            default -> {
                status = "Dang mua tu /ah";
                AhFlow.start(client, missing, lastMissing, false);
            }
        }
        message(client, "Thieu " + lastMissing + " -> " + BuilderConfig.MODE_NAMES[BuilderConfig.missingMode]);
    }

    /** Tim mot mat ke ben co block de dat tua vao. */
    private static BlockHitResult findPlacementFace(ClientWorld world, BlockPos target) {
        for (Direction d : Direction.values()) {
            BlockPos neighbor = target.offset(d);
            BlockState ns = world.getBlockState(neighbor);
            if (ns.isAir() || ns.isReplaceable()) continue;
            Direction side = d.getOpposite();
            Vec3d hitVec = Vec3d.ofCenter(neighbor).add(side.getOffsetX() * 0.5, side.getOffsetY() * 0.5, side.getOffsetZ() * 0.5);
            return new BlockHitResult(hitVec, side, neighbor, false);
        }
        return null;
    }

    /** Dua item can dung len tay (hotbar). Tra ve false neu khong co. */
    private static boolean selectItem(MinecraftClient client, ClientPlayerEntity player, Item item) {
        var inv = player.getInventory();

        for (int i = 0; i < 9; i++) {
            if (inv.getStack(i).isOf(item)) {
                inv.setSelectedSlot(i);
                return true;
            }
        }

        if (player.isCreative() && BuilderConfig.autoSupply) {
            int slot = inv.getSelectedSlot();
            ItemStack stack = new ItemStack(item, item.getMaxCount());
            inv.setStack(slot, stack);
            client.getNetworkHandler().sendPacket(new CreativeInventoryActionC2SPacket(36 + slot, stack));
            return true;
        }

        for (int i = 9; i < 36; i++) {
            if (inv.getStack(i).isOf(item)) {
                int hotbar = inv.getSelectedSlot();
                client.interactionManager.clickSlot(player.playerScreenHandler.syncId, i, hotbar, SlotActionType.SWAP, player);
                return true;
            }
        }
        return false;
    }

    private static void message(MinecraftClient client, String text) {
        if (client.player != null) {
            client.player.sendMessage(Text.literal("[Builder] " + text), true);
        }
    }
}
