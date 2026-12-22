package lowa.charts;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Two switches next to one another on the second row, matching the original layout. */
final class Controls {
    private Controls() {}

    static void draw(GuiGraphics graphics, int mouseX, int mouseY, Options options) {
        int hover = Layout.hit(mouseX, mouseY);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, 0, 100);
            for (int i = 0; i < 2; i++) {
                int x = Layout.left(i), y = Layout.TOP;
                int right = x + Layout.WIDTH, bottom = y + Layout.HEIGHT;
                graphics.fill(x, y, right, bottom, i == hover ? 0xffeeeeee : 0xc0181818);
                graphics.fill(x + 1, y + 1, right - 1, bottom - 1, 0xe0121212);
                if (i == 0) aircraft(graphics, x, y);
                else tunnel(graphics, x, y);
                switchTrack(graphics, x, y, options.active(i));
            }
            if (hover >= 0) {
                String name = hover == 0 ? "structures" : "covered";
                String state = options.active(hover) ? "on" : "off";
                var text = Component.translatable("sablecharts.controls." + state,
                        Component.translatable("sablecharts.controls." + name));
                graphics.renderTooltip(Minecraft.getInstance().font, text, mouseX, Layout.TOOLTIP_Y);
            }
        } finally {
            graphics.pose().popPose();
        }
    }

    private static void aircraft(GuiGraphics g, int x, int y) {
        g.fill(x + 8, y + 2, x + 10, y + 12, 0xff64e5f4);
        g.fill(x + 3, y + 6, x + 15, y + 8, 0xff64e5f4);
        g.fill(x + 6, y + 10, x + 12, y + 11, 0xff64e5f4);
        g.fill(x + 6, y + 5, x + 12, y + 6, 0xff64e5f4);
    }

    private static void tunnel(GuiGraphics g, int x, int y) {
        g.fill(x + 3, y + 3, x + 15, y + 5, 0xff91bd65);
        g.fill(x + 3, y + 5, x + 15, y + 11, 0xffb98a59);
        g.fill(x + 6, y + 8, x + 12, y + 11, 0xff161616);
        g.fill(x + 7, y + 7, x + 11, y + 8, 0xff161616);
    }

    private static void switchTrack(GuiGraphics g, int x, int y, boolean on) {
        g.fill(x + 18, y + 4, x + 30, y + 10, 0xff050505);
        g.fill(x + 19, y + 5, x + 29, y + 9, on ? 0xff57bc81 : 0xffae4848);
        int k = x + (on ? 24 : 18);
        g.fill(k, y + 3, k + 6, y + 10, 0xff080808);
        g.fill(k + 1, y + 4, k + 5, y + 8, 0xffffffff);
        g.fill(k + 1, y + 8, k + 5, y + 9, 0xffbcbcbc);
    }
}
