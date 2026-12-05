package com.builder;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** GUI "Builder": sidebar + panel, ve bang DrawContext (khong dung widget vanilla). */
public class BuilderScreen extends Screen {
    private static final int W = 440;
    private static final int H = 250;
    private static final int SIDEBAR = 112;

    private static final int BG = 0xF00B1110;
    private static final int SIDE_BG = 0xFF0F1A16;
    private static final int PANEL = 0xFF12201B;
    private static final int BORDER = 0xFF24413A;
    private static final int ACCENT = 0xFF3DDC97;
    private static final int TEXT = 0xFFE6F2EC;
    private static final int MUTED = 0xFF7FA095;

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private int tab = 0;
    private static final String[] TABS = {"Bot", "AutoBuild", "Cài đặt"};

    public BuilderScreen() {
        super(Text.literal("Builder"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        hits.clear();
        int x0 = (this.width - W) / 2;
        int y0 = (this.height - H) / 2;

        // Khung chinh
        box(ctx, x0, y0, W, H, BG, BORDER);
        ctx.fill(x0 + 1, y0 + 1, x0 + SIDEBAR, y0 + H - 1, SIDE_BG);

        // Logo
        ctx.fill(x0 + 10, y0 + 10, x0 + 28, y0 + 28, ACCENT);
        ctx.drawText(textRenderer, "B", x0 + 16, y0 + 15, 0xFF08100C, false);
        ctx.drawText(textRenderer, "BUILDER", x0 + 34, y0 + 12, TEXT, true);
        ctx.drawText(textRenderer, "v" + "1.0.0", x0 + 34, y0 + 22, MUTED, false);

        ctx.drawText(textRenderer, "CHỨC NĂNG", x0 + 12, y0 + 44, MUTED, false);
        for (int i = 0; i < TABS.length; i++) {
            int ty = y0 + 56 + i * 20;
            boolean active = i == tab;
            boolean hover = inside(mouseX, mouseY, x0 + 6, ty, SIDEBAR - 12, 18);
            if (active) {
                ctx.fill(x0 + 6, ty, x0 + SIDEBAR - 6, ty + 18, 0xFF183128);
                ctx.fill(x0 + 6, ty, x0 + 8, ty + 18, ACCENT);
            } else if (hover) {
                ctx.fill(x0 + 6, ty, x0 + SIDEBAR - 6, ty + 18, 0xFF14231D);
            }
            ctx.drawText(textRenderer, TABS[i], x0 + 16, ty + 5, active ? ACCENT : TEXT, false);
            final int idx = i;
            hits.add(new Hit(x0 + 6, ty, SIDEBAR - 12, 18, () -> tab = idx));
        }

        // Footer sidebar
        ctx.drawText(textRenderer, "BUILDER", x0 + 12, y0 + H - 16, MUTED, false);

        // Panel
        int px = x0 + SIDEBAR + 8;
        int py = y0 + 8;
        int pw = W - SIDEBAR - 16;
        int ph = H - 16;
        box(ctx, px, py, pw, ph, PANEL, BORDER);

        switch (tab) {
            case 0 -> drawBotTab(ctx, px, py, pw, ph, mouseX, mouseY);
            case 1 -> drawAutoBuildTab(ctx, px, py, pw, ph, mouseX, mouseY);
            default -> drawSettingsTab(ctx, px, py, pw, ph, mouseX, mouseY);
        }
    }

    private void drawBotTab(DrawContext ctx, int px, int py, int pw, int ph, int mx, int my) {
        ctx.drawText(textRenderer, "BOT TIỆN ÍCH", px + 12, py + 10, MUTED, false);
        ctx.drawText(textRenderer, "Xây tự động", px + 12, py + 24, ACCENT, true);
        ctx.drawText(textRenderer, "Tự động xây lần lượt từng block của schematic.", px + 12, py + 38, MUTED, false);

        // Toggle
        toggle(ctx, px + pw - 44, py + 22, AutoBuilder.enabled, mx, my, () -> AutoBuilder.toggle(client));

        LitematicaBridge.Region r = LitematicaBridge.getSelectedRegion();
        String name = r == null ? "(chưa chọn)" : r.name();
        row(ctx, px + 12, py + 60, "Schematic", name);
        row(ctx, px + 12, py + 76, "Phím gán", "B");
        row(ctx, px + 12, py + 92, "Trạng thái", AutoBuilder.status);

        // Tien do
        int total = Math.max(AutoBuilder.total, 1);
        float pct = Math.min(1f, AutoBuilder.placed / (float) total);
        ctx.drawText(textRenderer, AutoBuilder.placed + " đã đặt · còn " + AutoBuilder.remaining(), px + 12, py + 114, TEXT, false);
        int bx = px + 12, by = py + 128, bw = pw - 24;
        ctx.fill(bx, by, bx + bw, by + 6, 0xFF0B1511);
        ctx.fill(bx, by, bx + (int) (bw * pct), by + 6, ACCENT);

        button(ctx, px + 12, py + 148, 110, 20, AutoBuilder.enabled ? "Dừng xây" : "Bắt đầu xây", mx, my,
                () -> AutoBuilder.toggle(client));
        button(ctx, px + 130, py + 148, 110, 20, "Quét lại", mx, my, () -> AutoBuilder.rescan(client));
    }

    private void drawAutoBuildTab(DrawContext ctx, int px, int py, int pw, int ph, int mx, int my) {
        ctx.drawText(textRenderer, "AUTOBUILD", px + 12, py + 10, MUTED, false);
        ctx.drawText(textRenderer, "Schematic Litematica", px + 12, py + 24, ACCENT, true);

        int oy;
        LitematicaBridge.Region r = LitematicaBridge.getSelectedRegion();
        if (r == null) {
            ctx.drawText(textRenderer, "Chưa có placement nào được chọn.", px + 12, py + 46, TEXT, false);
            ctx.drawText(textRenderer, "Mở Litematica (M) → Load schematic → chọn placement.", px + 12, py + 60, MUTED, false);
            oy = py + 90;
        } else {
            row(ctx, px + 12, py + 46, "Tên", r.name());
            row(ctx, px + 12, py + 62, "Góc min", r.minX() + ", " + r.minY() + ", " + r.minZ());
            row(ctx, px + 12, py + 78, "Góc max", r.maxX() + ", " + r.maxY() + ", " + r.maxZ());
            row(ctx, px + 12, py + 94, "Kích thước",
                    (r.maxX() - r.minX() + 1) + " x " + (r.maxY() - r.minY() + 1) + " x " + (r.maxZ() - r.minZ() + 1));
            row(ctx, px + 12, py + 110, "Cần xây", String.valueOf(AutoBuilder.total));
            button(ctx, px + 12, py + 128, 110, 20, "Quét lại", mx, my, () -> AutoBuilder.rescan(client));
            oy = py + 160;
        }

        // Cach lay do + gia toi da AH
        ctx.fill(px + 12, oy - 6, px + pw - 12, oy - 5, BORDER);
        ctx.drawText(textRenderer, "Cách lấy đồ", px + 12, oy + 5, TEXT, false);
        button(ctx, px + pw - 112, oy, 100, 18, BuilderConfig.MODE_NAMES[BuilderConfig.missingMode], mx, my,
                () -> BuilderConfig.missingMode = (BuilderConfig.missingMode + 1) % BuilderConfig.MODE_NAMES.length);
        boolean ahUsed = BuilderConfig.missingMode == 1 || BuilderConfig.missingMode == 2;
        if (ahUsed) {
            stepper(ctx, px + 12, oy + 24, pw - 24, "Giá tối đa /item (AH)",
                    BuilderConfig.formatPrice(BuilderConfig.ahMaxPrice), mx, my,
                    () -> BuilderConfig.ahMaxPrice = Math.max(0, BuilderConfig.ahMaxPrice - BuilderConfig.priceStep(BuilderConfig.ahMaxPrice - 1)),
                    () -> BuilderConfig.ahMaxPrice = BuilderConfig.ahMaxPrice + BuilderConfig.priceStep(BuilderConfig.ahMaxPrice));
        } else {
            ctx.drawText(textRenderer, BuilderConfig.missingMode == 3 ? "Chỉ nhận đồ từ /order." : "Không tự lấy đồ.", px + 12, oy + 28, MUTED, false);
        }
    }

    private void drawSettingsTab(DrawContext ctx, int px, int py, int pw, int ph, int mx, int my) {
        ctx.drawText(textRenderer, "CÀI ĐẶT", px + 12, py + 10, MUTED, false);

        stepper(ctx, px + 12, py + 30, pw - 24, "Delay (tick)", String.valueOf(BuilderConfig.delayTicks), mx, my,
                () -> BuilderConfig.delayTicks = Math.max(1, BuilderConfig.delayTicks - 1),
                () -> BuilderConfig.delayTicks = Math.min(40, BuilderConfig.delayTicks + 1));
        stepper(ctx, px + 12, py + 56, pw - 24, "Block / lần", String.valueOf(BuilderConfig.blocksPerAction), mx, my,
                () -> BuilderConfig.blocksPerAction = Math.max(1, BuilderConfig.blocksPerAction - 1),
                () -> BuilderConfig.blocksPerAction = Math.min(10, BuilderConfig.blocksPerAction + 1));
        stepper(ctx, px + 12, py + 82, pw - 24, "Tầm với", String.format("%.1f", BuilderConfig.reach), mx, my,
                () -> BuilderConfig.reach = Math.max(1.0, Math.round((BuilderConfig.reach - 0.5) * 10) / 10.0),
                () -> BuilderConfig.reach = Math.min(5.0, Math.round((BuilderConfig.reach + 0.5) * 10) / 10.0));

        ctx.drawText(textRenderer, "Tự lấy vật liệu (creative / inventory)", px + 12, py + 112, TEXT, false);
        toggle(ctx, px + pw - 44, py + 108, BuilderConfig.autoSupply, mx, my,
                () -> BuilderConfig.autoSupply = !BuilderConfig.autoSupply);
        ctx.drawText(textRenderer, "Dừng khi hết vật liệu", px + 12, py + 134, TEXT, false);
        toggle(ctx, px + pw - 44, py + 130, BuilderConfig.stopWhenOutOfItems, mx, my,
                () -> BuilderConfig.stopWhenOutOfItems = !BuilderConfig.stopWhenOutOfItems);
        stepper(ctx, px + 12, py + 156, pw - 24, "Chờ giữa 2 lần lấy đồ (giây)",
                String.valueOf(BuilderConfig.ahCooldownSeconds), mx, my,
                () -> BuilderConfig.ahCooldownSeconds = Math.max(5, BuilderConfig.ahCooldownSeconds - 5),
                () -> BuilderConfig.ahCooldownSeconds = Math.min(120, BuilderConfig.ahCooldownSeconds + 5));
        stepper(ctx, px + 12, py + 180, pw - 24, "Slot vứt 1 stack (-1 = tự tìm)",
                String.valueOf(BuilderConfig.orderDropSlot), mx, my,
                () -> BuilderConfig.orderDropSlot = Math.max(-1, BuilderConfig.orderDropSlot - 1),
                () -> BuilderConfig.orderDropSlot = Math.min(53, BuilderConfig.orderDropSlot + 1));
        ctx.drawText(textRenderer, "Tự xoay hướng (auto rotate)", px + 12, py + 209, TEXT, false);
        button(ctx, px + pw - 86, py + 204, 74, 18, BuilderConfig.ROTATE_NAMES[BuilderConfig.rotateMode], mx, my,
                () -> BuilderConfig.rotateMode = (BuilderConfig.rotateMode + 1) % BuilderConfig.ROTATE_NAMES.length);
    }

    // ---------- helpers ----------

    private void row(DrawContext ctx, int x, int y, String label, String value) {
        ctx.drawText(textRenderer, label, x, y, MUTED, false);
        ctx.drawText(textRenderer, value, x + 80, y, TEXT, false);
    }

    private void stepper(DrawContext ctx, int x, int y, int w, String label, String value, int mx, int my,
                         Runnable dec, Runnable inc) {
        ctx.drawText(textRenderer, label, x, y + 5, TEXT, false);
        int right = x + w;
        button(ctx, right - 90, y, 18, 18, "-", mx, my, dec);
        int vw = textRenderer.getWidth(value);
        ctx.drawText(textRenderer, value, right - 63 + (36 - vw) / 2, y + 5, ACCENT, false);
        button(ctx, right - 18, y, 18, 18, "+", mx, my, inc);
    }

    private void toggle(DrawContext ctx, int x, int y, boolean on, int mx, int my, Runnable action) {
        ctx.fill(x, y, x + 32, y + 14, on ? ACCENT : 0xFF2A3A34);
        int kx = on ? x + 18 : x + 2;
        ctx.fill(kx, y + 2, kx + 12, y + 12, on ? 0xFF08100C : 0xFF7FA095);
        hits.add(new Hit(x, y, 32, 14, action));
    }

    private void button(DrawContext ctx, int x, int y, int w, int h, String label, int mx, int my, Runnable action) {
        boolean hover = inside(mx, my, x, y, w, h);
        box(ctx, x, y, w, h, hover ? 0xFF1B3329 : 0xFF14241D, hover ? ACCENT : BORDER);
        int tw = textRenderer.getWidth(label);
        ctx.drawText(textRenderer, label, x + (w - tw) / 2, y + (h - 8) / 2, TEXT, false);
        hits.add(new Hit(x, y, w, h, action));
    }

    private static void box(DrawContext ctx, int x, int y, int w, int h, int fill, int border) {
        ctx.fill(x, y, x + w, y + h, border);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            for (Hit h : hits) {
                if (h.contains(click.x(), click.y())) {
                    h.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }
}
