package com.cxk.gameinfo.gui;

import org.joml.Matrix3x2fStack;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 颜色选择界面（MC 现代扁平风格）。
 * <p>
 * 输入格式为 6 位 RGB（如 55FFFF），配置文件中也以 6 位 RGB 保存，
 * 内部渲染仍按 ARGB 使用（不透明度固定为 FF）。
 */
public class ColorPickerScreen extends CompatScreen {
    private final Screen parent;
    private final ColorSelectedCallback callback;

    // 颜色网格 4x8（最后一行 5 个），共 29 种预设颜色
    private final int[] colorPalette = {
            // 第一行
            0xFF0000AA, 0xFFAA00AA, 0xFFFF55FF, 0xFFB66CDD, 0xFF577BFF, 0xFF447FFF, 0xFF8CB3FF, 0xFFA9B4B7,
            // 第二行
            0xFFAAAAAA, 0xFFD9CCB8, 0xFFFFFFFF, 0xFF5FECFF, 0xFF55FFFF, 0xFF00AAAA, 0xFF555555, 0xFF8F727D,
            // 第三行
            0xFFC87363, 0xFFFF5555, 0xFFEE222C, 0xFFAA0000, 0xFFFF6A00, 0xFFFFAA00, 0xFFFFBF1E, 0xFFDDD605,
            // 第四行
            0xFFFFFF55, 0xFF55FF55, 0xFF00AA00, 0xFF13A045, 0xFF000000
    };

    // 与 colorPalette 一一对应的颜色名称（鼠标悬浮提示用）
    private static final String[] colorNames = {
            "深蓝色", "深紫色", "淡紫色", "紫水晶色", "青金石色", "蓝色", "组队蓝色", "铁锭色",
            "灰色", "石英色", "白色", "钻石色", "水蓝色 - 默认颜色", "暗水蓝色", "深灰色", "下界合金色",
            "铜锭色", "红色", "红石色", "深红色", "树脂色", "金色", "金锭色", "Minecoin金色",
            "黄色", "绿色", "深绿色", "绿宝石色", "黑色"
    };

    // ---- 布局常量 ----
    private static final int CARD_WIDTH = 320;
    private static final int CARD_HEIGHT = 242;
    private static final int PAD = 18;
    private static final int SWATCH_SIZE = 28;
    private static final int SWATCH_GAP = 6;
    private static final int GRID_COLS = 8;
    private static final int GRID_ROWS = 4;
    private static final int ROW_HEIGHT = 24;
    private static final int PREVIEW_SIZE = 24;
    private static final int FIELD_WIDTH = 132;
    private static final int SMALL_BTN_W = 52;
    private static final int INNER_GAP = 8;

    // ---- 配色（MC 现代扁平）----
    private static final int COLOR_OVERLAY = 0x80000000;
    private static final int COLOR_BLACK = 0xFF000000;
    private static final int COLOR_CARD_BG = 0xFF2B2B2B;
    private static final int COLOR_CARD_HIGHLIGHT = 0xFF4A4A4A;
    private static final int COLOR_CARD_SHADOW = 0xFF151515;
    private static final int COLOR_GOLD = 0xFFFFD700;
    private static final int COLOR_SUBTITLE = 0xFFA0A0A0;
    private static final int COLOR_LABEL = 0xFFB0B0B0;
    private static final int COLOR_DIVIDER = 0xFF1F1F1F;
    private static final int COLOR_INPUT_BG = 0xFF141414;
    private static final int COLOR_INPUT_HIGHLIGHT = 0xFF3A3A3A;
    private static final int COLOR_SWATCH_HIGHLIGHT = 0xFF4A4A4A;
    private static final int COLOR_BTN_PRIMARY = 0xFF5C8A3C;
    private static final int COLOR_BTN_PRIMARY_HIGHLIGHT = 0xFF7BB357;
    private static final int COLOR_BTN_GHOST = 0xFF4A4A4A;
    private static final int COLOR_BTN_GHOST_HIGHLIGHT = 0xFF6A6A6A;
    private static final int COLOR_BTN_TEXT = 0xFFFFFFFF;
    private static final int COLOR_BTN_GHOST_TEXT = 0xFFE0E0E0;

    private EditBox colorInputField;
    private int previewColor = 0xFFFFFFFF;
    private boolean updatingInput = false;

    public interface ColorSelectedCallback {
        void onColorSelected(int color, String colorName);
    }

    public ColorPickerScreen(Screen parent, int initialColor, ColorSelectedCallback callback) {
        super(Component.literal("选择颜色"));
        this.parent = parent;
        this.callback = callback;
        // 预览只保留 RGB，不透明度固定为 FF
        this.previewColor = 0xFF000000 | (initialColor & 0xFFFFFF);
    }

    // ---- 坐标计算 ----
    private int cardX() {
        return (this.width - CARD_WIDTH) / 2;
    }

    private int cardY() {
        return (this.height - CARD_HEIGHT) / 2;
    }

    private int innerLeft() {
        return cardX() + PAD;
    }

    private int innerWidth() {
        return CARD_WIDTH - PAD * 2;
    }

    private int gridWidth() {
        return GRID_COLS * SWATCH_SIZE + (GRID_COLS - 1) * SWATCH_GAP;
    }

    private int gridHeight() {
        return GRID_ROWS * SWATCH_SIZE + (GRID_ROWS - 1) * SWATCH_GAP;
    }

    private int gridX() {
        return cardX() + (CARD_WIDTH - gridWidth()) / 2;
    }

    private int gridY() {
        return cardY() + 40;
    }

    private int dividerY() {
        return cardY() + 180;
    }

    private int labelY() {
        return cardY() + 190;
    }

    private int rowY() {
        return cardY() + 204;
    }

    private int previewX() {
        return innerLeft() + FIELD_WIDTH + INNER_GAP;
    }

    private int useBtnX() {
        return previewX() + PREVIEW_SIZE + INNER_GAP;
    }

    private int cancelBtnX() {
        return useBtnX() + SMALL_BTN_W + INNER_GAP;
    }

    @Override
    protected void init() {
        // 预设颜色网格：按行从左到右、从上到下正常排列
        for (int i = 0; i < colorPalette.length; i++) {
            int row = i / GRID_COLS;
            int col = i % GRID_COLS;
            int x = gridX() + col * (SWATCH_SIZE + SWATCH_GAP);
            int y = gridY() + row * (SWATCH_SIZE + SWATCH_GAP);

            final int colorIndex = i;
            ColorButton colorButton = new ColorButton(x, y, SWATCH_SIZE, SWATCH_SIZE, colorPalette[i],
                    button -> {
                        // 选择预设颜色只更新预览与输入框，需点击“保存”才会写入配置
                        this.previewColor = 0xFF000000 | (colorPalette[colorIndex] & 0xFFFFFF);
                        this.setInputValue(String.format("%06X", colorPalette[colorIndex] & 0xFFFFFF));
                    });
            colorButton.setTooltip(Tooltip.create(Component.literal(colorNames[i])));
            this.addRenderableWidget(colorButton);
        }

        // RGB 输入框（隐藏默认边框，由界面自绘底板；文字放大 2 倍并垂直居中）
        this.colorInputField = new ScaledEditBox(
                innerLeft() + 6, rowY(), FIELD_WIDTH - 12, ROW_HEIGHT,
                Component.literal("RGB颜色"));
        this.colorInputField.setBordered(false);
        this.colorInputField.setTextColor(0xFFFFFFFF);
        this.colorInputField.setTextShadow(false);
        this.colorInputField.setMaxLength(6);
        this.colorInputField.setHint(Component.literal("55FFFF"));
        this.colorInputField.setResponder(this::onColorInputChanged);
        this.setInputValue(String.format("%06X", this.previewColor & 0xFFFFFF));
        this.addRenderableWidget(this.colorInputField);

        // 保存自定义颜色按钮
        this.addRenderableWidget(new FlatButton(useBtnX(), rowY(), SMALL_BTN_W, ROW_HEIGHT,
                Component.literal("保存"),
                COLOR_BTN_PRIMARY, COLOR_BTN_PRIMARY_HIGHLIGHT, COLOR_BTN_TEXT,
                button -> {
                    int rgb = parseRgb(this.colorInputField.getValue());
                    if (rgb >= 0) {
                        callback.onColorSelected(0xFF000000 | rgb, "");
                        this.onClose();
                    }
                }));

        // 取消按钮
        this.addRenderableWidget(new FlatButton(cancelBtnX(), rowY(), SMALL_BTN_W, ROW_HEIGHT,
                Component.literal("取消"),
                COLOR_BTN_GHOST, COLOR_BTN_GHOST_HIGHLIGHT, COLOR_BTN_GHOST_TEXT,
                button -> this.onClose()));
    }

    private void onColorInputChanged(String input) {
        if (this.updatingInput) {
            return;
        }
        // 小写字母自动转为大写
        String upper = input.toUpperCase(Locale.ROOT);
        if (!upper.equals(input)) {
            this.updatingInput = true;
            try {
                this.colorInputField.setValue(upper);
            } finally {
                this.updatingInput = false;
            }
            input = upper;
        }
        int rgb = parseRgb(input);
        if (rgb >= 0) {
            this.previewColor = 0xFF000000 | rgb;
        }
    }

    /**
     * 设置输入框内容（不触发响应器递归）。
     */
    private void setInputValue(String value) {
        this.updatingInput = true;
        try {
            this.colorInputField.setValue(value);
        } finally {
            this.updatingInput = false;
        }
    }

    /**
     * 解析 6 位 RGB 字符串（允许可选的 # 前缀），非法时返回 -1。
     */
    private static int parseRgb(String raw) {
        if (raw == null) {
            return -1;
        }
        String s = raw.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        if (s.length() != 6) {
            return -1;
        }
        for (int i = 0; i < s.length(); i++) {
            if (Character.digit(s.charAt(i), 16) < 0) {
                return -1;
            }
        }
        try {
            return Integer.parseInt(s, 16);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private boolean isPreviewColor(int color) {
        return (color & 0xFFFFFF) == (this.previewColor & 0xFFFFFF);
    }

    @Override
    protected void renderBeforeWidgets(GuiGraphicsExtractor context) {
        // 半透明遮罩
        context.fill(0, 0, this.width, this.height, COLOR_OVERLAY);

        // 卡片：黑边 -> 高光 -> 暗边 -> 底色
        int x = cardX();
        int y = cardY();
        int w = CARD_WIDTH;
        int h = CARD_HEIGHT;
        context.fill(x - 1, y - 1, x + w + 1, y + h + 1, COLOR_BLACK);
        context.fill(x, y, x + w, y + h, COLOR_CARD_HIGHLIGHT);
        context.fill(x + 1, y + 1, x + w - 1, y + h - 1, COLOR_CARD_SHADOW);
        context.fill(x + 3, y + 3, x + w - 3, y + h - 3, COLOR_CARD_BG);

        // 分隔线
        context.fill(innerLeft(), dividerY(), innerLeft() + innerWidth(), dividerY() + 2, COLOR_DIVIDER);

        // RGB 输入框底板
        int fx = innerLeft();
        int fy = rowY();
        context.fill(fx - 1, fy - 1, fx + FIELD_WIDTH + 1, fy + ROW_HEIGHT + 1, COLOR_BLACK);
        context.fill(fx, fy, fx + FIELD_WIDTH, fy + ROW_HEIGHT, COLOR_INPUT_HIGHLIGHT);
        context.fill(fx + 1, fy + 1, fx + FIELD_WIDTH - 1, fy + ROW_HEIGHT - 1, COLOR_INPUT_BG);

        // 颜色预览框
        int px = previewX();
        int py = rowY();
        context.fill(px - 1, py - 1, px + PREVIEW_SIZE + 1, py + PREVIEW_SIZE + 1, COLOR_BLACK);
        context.fill(px, py, px + PREVIEW_SIZE, py + PREVIEW_SIZE, COLOR_SWATCH_HIGHLIGHT);
        context.fill(px + 1, py + 1, px + PREVIEW_SIZE - 1, py + PREVIEW_SIZE - 1, this.previewColor);
    }

    @Override
    protected void renderAfterWidgets(GuiGraphicsExtractor context) {
        int centerX = this.width / 2;

        // 标题（金色，使用原版单层阴影）
        context.centeredText(this.font, this.title, centerX, cardY() + 10, COLOR_GOLD);

        // 副标题
        context.centeredText(this.font, "预设颜色", centerX, cardY() + 24, COLOR_SUBTITLE);

        // 底部说明文字
        String label = "自定义颜色 - RGB格式 - 例如：55FFFF";
        context.text(this.font, label, innerLeft(), labelY(), COLOR_LABEL);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private static int brighten(int color, int delta) {
        int r = Math.min(255, ((color >> 16) & 0xFF) + delta);
        int g = Math.min(255, ((color >> 8) & 0xFF) + delta);
        int b = Math.min(255, (color & 0xFF) + delta);
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    /**
     * 预设颜色按钮（MC 现代扁平：黑边 + 内高光 + 色块，选中时金色外框）。
     */
    private class ColorButton extends Button {
        private final int color;

        ColorButton(int x, int y, int width, int height, int color, OnPress onPress) {
            super(x, y, width, height, Component.empty(), onPress, DEFAULT_NARRATION);
            this.color = color;
        }

        /** 26.4 的单参版本 */
        @Override
        protected void extractContents(GuiGraphicsExtractor context) {
            renderColorBox(context);
        }

        /**
         * 26.2 / 26.3 的四参版本。
         * <p>
         * 旧版本里 {@code AbstractButton.extractContents(GuiGraphicsExtractor, int, int, float)}
         * 才是抽象方法，必须实现它，按钮才会画出颜色；26.4 上没有这个方法，不会被调用。
         */
        protected void extractContents(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTick) {
            renderColorBox(context);
        }

        private void renderColorBox(GuiGraphicsExtractor context) {
            int x = this.getX();
            int y = this.getY();
            int w = this.width;
            int h = this.height;

            // 黑边 + 内高光 + 色块
            context.fill(x - 1, y - 1, x + w + 1, y + h + 1, COLOR_BLACK);
            int fillColor = this.isHovered() ? brighten(this.color, 24) : this.color;
            context.fill(x, y, x + w, y + h, COLOR_SWATCH_HIGHLIGHT);
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, fillColor);

            // 选中外框：2px 金色，与黑边隔 1px
            if (ColorPickerScreen.this.isPreviewColor(this.color)) {
                context.fill(x - 4, y - 4, x - 2, y + h + 4, COLOR_GOLD);
                context.fill(x + w + 2, y - 4, x + w + 4, y + h + 4, COLOR_GOLD);
                context.fill(x - 4, y - 4, x + w + 4, y - 2, COLOR_GOLD);
                context.fill(x - 4, y + h + 2, x + w + 4, y + h + 4, COLOR_GOLD);
            }
        }
    }

    /**
     * 扁平按钮（黑边 + 内高光 + 底色 + 阴影文字）。
     */
    private class FlatButton extends Button {
        private final int bgColor;
        private final int highlightColor;
        private final int textColor;

        FlatButton(int x, int y, int width, int height, Component message,
                   int bgColor, int highlightColor, int textColor, OnPress onPress) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
            this.bgColor = bgColor;
            this.highlightColor = highlightColor;
            this.textColor = textColor;
        }

        /** 26.4 的单参版本 */
        @Override
        protected void extractContents(GuiGraphicsExtractor context) {
            renderFlat(context);
        }

        /** 26.2 / 26.3 的四参版本（26.4 上不存在此方法，不会被调用） */
        protected void extractContents(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTick) {
            renderFlat(context);
        }

        private void renderFlat(GuiGraphicsExtractor context) {
            int x = this.getX();
            int y = this.getY();
            int w = this.width;
            int h = this.height;

            int bg = this.isHovered() ? brighten(this.bgColor, 20) : this.bgColor;

            // 黑边 + 内高光 + 底色
            context.fill(x - 1, y - 1, x + w + 1, y + h + 1, COLOR_BLACK);
            context.fill(x, y, x + w, y + h, this.highlightColor);
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

            // 居中文字（原版单层阴影）
            int textY = y + (h - 8) / 2;
            int centerX = x + w / 2;
            context.centeredText(ColorPickerScreen.this.font, this.getMessage(), centerX, textY, this.textColor);
        }
    }

    /**
     * 放大显示的输入框。
     * <p>
     * 在不改动 {@link EditBox} 逻辑的前提下，用 pose 变换把自带的文字、光标、选区整体放大 2 倍，
     * 再下移 4px 使其在 24px 高的输入框里上下居中。
     * 26.4 的渲染入口是单参版本，26.2 / 26.3 是四参版本，两者都重写并通过 MethodHandle 调用父类实现。
     */
    private class ScaledEditBox extends EditBox {
        private static final MethodHandle SUPER_RENDER_1;
        private static final MethodHandle SUPER_RENDER_4;

        static {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            MethodHandle h1 = null;
            MethodHandle h4 = null;
            try {
                h1 = lookup.findSpecial(EditBox.class, "extractWidgetRenderState",
                        MethodType.methodType(void.class, GuiGraphicsExtractor.class),
                        ScaledEditBox.class);
            } catch (ReflectiveOperationException ignored) {
                // 26.2 / 26.3 上没有单参版本
            }
            try {
                h4 = lookup.findSpecial(EditBox.class, "extractWidgetRenderState",
                        MethodType.methodType(void.class, GuiGraphicsExtractor.class,
                                int.class, int.class, float.class),
                        ScaledEditBox.class);
            } catch (ReflectiveOperationException ignored) {
                // 26.4 上没有四参版本
            }
            SUPER_RENDER_1 = h1;
            SUPER_RENDER_4 = h4;
        }

        ScaledEditBox(int x, int y, int width, int height, Component title) {
            super(ColorPickerScreen.this.font, x, y, width, height, title);
        }

        /** 26.4 */
        @Override
        public void extractWidgetRenderState(GuiGraphicsExtractor context) {
            Matrix3x2fStack pose = context.pose();
            pose.pushMatrix();
            applyScale(pose);
            try {
                if (SUPER_RENDER_1 != null) {
                    SUPER_RENDER_1.invokeExact((ScaledEditBox) this, context);
                }
            } catch (Throwable t) {
                throw new RuntimeException(t);
            } finally {
                pose.popMatrix();
            }
        }

        /** 26.2 / 26.3（26.4 上不存在此方法，不会被调用） */
        public void extractWidgetRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTick) {
            Matrix3x2fStack pose = context.pose();
            pose.pushMatrix();
            applyScale(pose);
            try {
                if (SUPER_RENDER_4 != null) {
                    SUPER_RENDER_4.invokeExact((ScaledEditBox) this, context, mouseX, mouseY, partialTick);
                }
            } catch (Throwable t) {
                throw new RuntimeException(t);
            } finally {
                pose.popMatrix();
            }
        }

        private void applyScale(Matrix3x2fStack pose) {
            // 以控件左上角为基准缩放 2 倍，再整体下移 4px
            pose.translate(0.0f, 4.0f);
            pose.translate(this.getX(), this.getY());
            pose.scale(2.0f, 2.0f);
            pose.translate(-this.getX(), -this.getY());
        }
    }
}
