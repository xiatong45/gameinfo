package com.cxk.gameinfo.gui;

import com.cxk.gameinfo.GameinfoClient;
import com.cxk.gameinfo.config.GameInfoConfig;
import com.cxk.gameinfo.keybind.KeybindHandler;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * 游戏信息配置界面。
 * <p>
 * 单页布局：上方「信息开关」为两列开关，下方「其他设置」为位置、颜色、版本和快捷键。
 * 界面里没有「保存 / 取消」按钮：任何改动都会立刻写进配置文件，ESC 只是退出界面。
 * 当窗口高度不足以显示全部内容时，可以用鼠标滚轮上下滚动，右侧会显示滚动条。
 */
public class GameInfoConfigScreen extends CompatScreen {
    private final Screen parent;
    private GameInfoConfig config;

    // 布局常量
    private static final int CONTENT_TOP = 46;
    private static final int CONTENT_BOTTOM_MARGIN = 16;
    private static final int COLUMN_WIDTH = 100;
    private static final int COLUMN_GAP = 24;
    private static final int ROW_HEIGHT = 24;
    private static final int SECTION_TITLE_H = 22;
    private static final int SECTION_GAP = 16;
    private static final int SCROLL_STEP = 18;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BOTTOM_PADDING = 16;

    /** 「其他设置」区共 3 行（X/颜色、Y/版本、快捷键） */
    private static final int BASIC_ROWS = 3;
    /** 分区标题在标题区内的下移量（文字顶部相对 baseY） */
    private static final int SECTION_TITLE_TEXT_OFFSET = 6;
    /**
     * 分隔线上下留出的空白。
     * <p>
     * 行距是 {@code ROW_HEIGHT}，按钮只有 {@code BUTTON_HEIGHT} 高，
     * 所以按钮下方本来就有 {@code ROW_HEIGHT - BUTTON_HEIGHT} 的余量；
     * 把它一起算进去，横线上下看起来才一样长。
     */
    private static final int DIVIDER_GAP = SECTION_GAP + (ROW_HEIGHT - BUTTON_HEIGHT);

    // 配色
    private static final int BG_COLOR = 0xA0000000;
    private static final int TITLE_COLOR = 0xFFFFD700;
    private static final int SECTION_COLOR = 0xFFAAFFAA;
    private static final int LABEL_COLOR = 0xFFFFFFFF;
    private static final int DIVIDER_COLOR = 0x60FFD700;
    private static final int SUB_DIVIDER_COLOR = 0x40FFFFFF;
    private static final int SCROLLBAR_TRACK = 0x40000000;
    private static final int SCROLLBAR_THUMB = 0xFFFFD700;

    // 「其他设置」区布局
    private static final int LABEL_GAP = 5;
    private static final int FIELD_WIDTH_SMALL = 60;
    private static final int SECOND_GROUP_GAP = 10;
    private static final int COLOR_BOX_SIZE = 20;
    private static final int COLOR_BOX_GAP = 4;
    private static final int COLOR_BTN_W = 100;
    private static final int KEY_BTN_W = 100;
    private static final int KEY_RESET_GAP = 6;
    private static final int RESET_BTN_W = 50;
    /** 快捷键那一行说明文字与按键按钮之间的间距 */
    private static final int KEY_LABEL_GAP = 8;
    /** 快捷键那一行左边的说明文字 */
    private static final Component OPEN_GUI_LABEL = Component.literal("打开游戏信息GUI");

    /**
     * 鼠标左键的按键编号。
     * <p>
     * 26.4 起客户端 classpath 里不再有 {@code org.lwjgl.glfw}，{@code GLFW_MOUSE_BUTTON_LEFT}
     * 用不了；而 {@code MouseButtonEvent.isLeftMouse()} 是 26.4 才有的方法，26.2 / 26.3 上没有，
     * 直接调用会在旧版本上崩。GLFW 里左键的编号恒为 0，所以这里自己声明，三个版本通用。
     */
    private static final int LEFT_MOUSE_BUTTON = 0;

    // 滚动状态
    private int scrollOffset = 0;
    private int contentHeight = 0;
    private int maxScroll = 0;

    // 控件的基准 Y（未滚动时相对内容顶部的位置）
    private final Map<AbstractWidget, Integer> widgetBaseY = new HashMap<>();

    private EditBox xPosField;
    private EditBox yPosField;
    private EditBox versionField;
    private Button colorButton;
    private Button keyBindButton;
    private Button resetKeyButton;

    /** 是否正在等待玩家按下新的快捷键 */
    private boolean listeningForKey = false;

    public GameInfoConfigScreen(Screen parent) {
        super(Component.literal("游戏信息配置 | 版本：" + GameinfoClient.getModVersion()));
        this.parent = parent;
        this.config = GameinfoClient.config;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        this.widgetBaseY.clear();
        this.scrollOffset = 0;
        this.listeningForKey = false;

        this.contentHeight = computeContentHeight();
        int viewHeight = Math.max(0, this.height - CONTENT_TOP - CONTENT_BOTTOM_MARGIN);
        this.maxScroll = Math.max(0, this.contentHeight - viewHeight);

        createContent();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (maxScroll > 0) {
            int newOffset = scrollOffset - (int) (vertical * SCROLL_STEP);
            newOffset = Math.max(0, Math.min(maxScroll, newOffset));
            if (newOffset != scrollOffset) {
                scrollOffset = newOffset;
                applyScroll();
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    /** 修改后立刻写盘：界面里没有「保存」按钮 */
    private void saveConfigNow() {
        config.saveConfig();
    }

    // ==================== 布局计算 ====================

    /** 「信息开关」区共 5 行（左列 5 个、右列 4 个开关） */
    private static final int TOGGLE_ROWS = 5;

    private int computeContentHeight() {
        return basicSectionContentBaseY() + (BASIC_ROWS - 1) * ROW_HEIGHT + BUTTON_HEIGHT + BOTTOM_PADDING;
    }

    private int toggleSectionTitleBaseY() {
        return 0;
    }

    private int toggleSectionContentBaseY() {
        return SECTION_TITLE_H;
    }

    /** 「信息开关」区最后一行按钮的底部（相对内容顶部） */
    private int toggleSectionContentBottom() {
        return toggleSectionContentBaseY() + (TOGGLE_ROWS - 1) * ROW_HEIGHT + BUTTON_HEIGHT;
    }

    /** 分隔线位置：横线上方的留空与下方一致 */
    private int basicSectionDividerBaseY() {
        return toggleSectionContentBottom() + DIVIDER_GAP;
    }

    /** 分区标题文字顶部：横线下方留出与上方一样长的空白 */
    private int basicSectionTitleTextBaseY() {
        return basicSectionDividerBaseY() + 1 + DIVIDER_GAP;
    }

    private int basicSectionTitleBaseY() {
        return basicSectionTitleTextBaseY() - SECTION_TITLE_TEXT_OFFSET;
    }

    private int basicSectionContentBaseY() {
        return basicSectionTitleBaseY() + SECTION_TITLE_H;
    }

    private int basicSectionTotalWidth() {
        int versionLabelWidth = this.font.width(versionLabel());
        return FIELD_WIDTH_SMALL + SECOND_GROUP_GAP + versionLabelWidth + LABEL_GAP + COLOR_BTN_W;
    }

    private int basicSectionFieldLeft() {
        return this.width / 2 - basicSectionTotalWidth() / 2;
    }

    private int basicSectionSecondGroupLeft() {
        return basicSectionFieldLeft() + FIELD_WIDTH_SMALL + SECOND_GROUP_GAP;
    }

    /** 快捷键那一行的总宽度（说明文字 + 按键按钮 + 重置按钮） */
    private int keyRowWidth() {
        return this.font.width(OPEN_GUI_LABEL) + KEY_LABEL_GAP + KEY_BTN_W + KEY_RESET_GAP + RESET_BTN_W;
    }

    /** 快捷键那一行整行居中，窄窗口下也不会跑到屏幕外 */
    private int keyRowLeft() {
        return this.width / 2 - keyRowWidth() / 2;
    }

    private static Component versionLabel() {
        return Component.literal("版本:");
    }

    // ==================== 控件创建 ====================

    private void addScrolled(AbstractWidget widget, int baseY) {
        widgetBaseY.put(widget, baseY);
        widget.setY(CONTENT_TOP + baseY - scrollOffset);
        this.addRenderableWidget(widget);
    }

    private void addToggle(String label, Supplier<Boolean> getter, Consumer<Boolean> setter, int x, int baseY) {
        Button button = GuiHelper.createToggleButton(label, getter, value -> {
            setter.accept(value);
            saveConfigNow();
        }, x, baseY, COLUMN_WIDTH, BUTTON_HEIGHT);
        addScrolled(button, baseY);
    }

    private void createContent() {
        int centerX = this.width / 2;
        int leftX = centerX - COLUMN_WIDTH - COLUMN_GAP / 2;
        int rightX = centerX + COLUMN_GAP / 2;

        int rowY = toggleSectionContentBaseY();

        addToggle("帧数显示", () -> config.showFPS, value -> config.showFPS = value, leftX, rowY);
        addToggle("群系显示", () -> config.showBiome, value -> config.showBiome = value, rightX, rowY);

        rowY += ROW_HEIGHT;
        addToggle("时间显示", () -> config.showTimeAndDays, value -> config.showTimeAndDays = value, leftX, rowY);
        addToggle("装备显示", () -> config.showEquipment, value -> config.showEquipment = value, rightX, rowY);

        rowY += ROW_HEIGHT;
        addToggle("坐标显示", () -> config.showCoordinates, value -> config.showCoordinates = value, leftX, rowY);
        addToggle("版本显示", () -> config.remark, value -> config.remark = value, rightX, rowY);

        rowY += ROW_HEIGHT;
        addToggle("下界坐标", () -> config.showNetherCoordinates, value -> config.showNetherCoordinates = value, leftX, rowY);
        addToggle("现实时间", () -> config.showRealTime, value -> config.showRealTime = value, rightX, rowY);

        rowY += ROW_HEIGHT;
        addToggle("全局显示", () -> config.enabled, value -> config.enabled = value, leftX, rowY);

        // 其他设置
        int basicTop = basicSectionContentBaseY();
        int fieldLeft = basicSectionFieldLeft();
        int secondGroupLeft = basicSectionSecondGroupLeft();

        this.xPosField = GuiHelper.createNumberField(
                this.font, "X位置", () -> config.xPos, value -> {
                    config.xPos = value;
                    saveConfigNow();
                },
                fieldLeft, basicTop, FIELD_WIDTH_SMALL, BUTTON_HEIGHT);
        addScrolled(this.xPosField, basicTop);

        int colorBtnX = secondGroupLeft + COLOR_BOX_SIZE + COLOR_BOX_GAP;
        this.colorButton = Button.builder(
                        Component.literal("修改颜色"),
                        button -> this.minecraft.gui.setScreen(new ColorPickerScreen(this, config.color, (color, colorName) -> {
                            config.color = color;
                            saveConfigNow();
                        })))
                .bounds(colorBtnX, basicTop, COLOR_BTN_W, BUTTON_HEIGHT)
                .build();
        addScrolled(this.colorButton, basicTop);

        int secondRowY = basicTop + ROW_HEIGHT;
        this.yPosField = GuiHelper.createNumberField(
                this.font, "Y位置", () -> config.yPos, value -> {
                    config.yPos = value;
                    saveConfigNow();
                },
                fieldLeft, secondRowY, FIELD_WIDTH_SMALL, BUTTON_HEIGHT);
        addScrolled(this.yPosField, secondRowY);

        int versionFieldX = secondGroupLeft + this.font.width(versionLabel()) + LABEL_GAP;
        this.versionField = GuiHelper.createTextField(
                this.font, "版本号", () -> config.version == null ? "" : config.version, value -> {
                    config.version = value;
                    saveConfigNow();
                },
                versionFieldX, secondRowY, COLOR_BTN_W, BUTTON_HEIGHT);
        addScrolled(this.versionField, secondRowY);

        // 第三行：打开配置菜单的快捷键 + 重置（整行居中，说明文字 + 按键按钮 + 重置）
        int keyRowY = basicTop + ROW_HEIGHT * 2;
        int rowLeft = keyRowLeft();
        int keyBtnX = rowLeft + this.font.width(OPEN_GUI_LABEL) + KEY_LABEL_GAP;
        this.keyBindButton = Button.builder(Component.empty(), button -> startListeningForKey())
                .bounds(keyBtnX, keyRowY, KEY_BTN_W, BUTTON_HEIGHT)
                .build();
        addScrolled(this.keyBindButton, keyRowY);

        this.resetKeyButton = GuiHelper.createButton("重置", () -> {
            // 恢复默认快捷键 U：改的是原版那个 KeyMapping，所以原版按键设置里也会同步变回 U
            KeybindHandler.resetOpenGuiKey();
            this.minecraft.options.save();
            this.listeningForKey = false;
            updateKeyBindButton();
        }, keyBtnX + KEY_BTN_W + KEY_RESET_GAP, keyRowY, RESET_BTN_W, BUTTON_HEIGHT);
        addScrolled(this.resetKeyButton, keyRowY);

        updateKeyBindButton();
    }

    // ==================== 快捷键绑定 ====================

    /** 点快捷键按钮：进入「等待按键」状态，并让输入框失去焦点，免得按字母时又被输入框吃掉 */
    private void startListeningForKey() {
        this.listeningForKey = true;
        this.clearFocus();
        updateKeyBindButton();
    }

    /** 刷新快捷键按钮上的按键名：等待按键时像原版那样用 > 键名 < 包起来 */
    private void updateKeyBindButton() {
        if (this.keyBindButton == null) {
            return;
        }
        Component keyName = KeybindHandler.openGuiKeyBinding.getTranslatedKeyMessage();
        this.keyBindButton.setMessage(this.listeningForKey
                ? Component.literal("> ").append(keyName).append(" <")
                : keyName);
        if (this.resetKeyButton != null) {
            // 和原版按键设置一致：当前键位就是默认的 U 时，「重置」变灰不可点
            this.resetKeyButton.active = !KeybindHandler.isDefaultOpenGuiKey();
        }
    }

    private void applyKeyBinding(InputConstants.Key key) {
        KeybindHandler.openGuiKeyBinding.setKey(key);
        KeyMapping.resetMapping();
        this.minecraft.options.save();
        this.listeningForKey = false;
        updateKeyBindButton();
    }

    @Override
    public boolean keyPressed(KeyEvent keyEvent) {
        if (this.listeningForKey) {
            if (keyEvent.isEscape()) {
                // ESC 只取消这次绑定，不会退出界面
                this.listeningForKey = false;
                updateKeyBindButton();
                return true;
            }
            applyKeyBinding(InputConstants.getKey(keyEvent));
            return true;
        }
        return super.keyPressed(keyEvent);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.listeningForKey) {
            if (event.button() == LEFT_MOUSE_BUTTON) {
                // 左键取消绑定，和原版一样
                this.listeningForKey = false;
                updateKeyBindButton();
                return true;
            }
            applyKeyBinding(InputConstants.Type.MOUSE.getOrCreate(event.button()));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void applyScroll() {
        for (Map.Entry<AbstractWidget, Integer> entry : widgetBaseY.entrySet()) {
            entry.getKey().setY(CONTENT_TOP + entry.getValue() - scrollOffset);
        }
    }

    // ==================== 渲染 ====================

    /** 内容区域的底部：裁剪区和滚动条共用 */
    private int contentBottom() {
        return Math.max(CONTENT_TOP, this.height - CONTENT_BOTTOM_MARGIN);
    }

    @Override
    protected void renderBeforeWidgets(GuiGraphicsExtractor context) {
        context.fill(0, 0, this.width, this.height, BG_COLOR);

        int centerX = this.width / 2;
        context.centeredText(this.font, this.title, centerX, 18, TITLE_COLOR);
        context.fill(centerX - 100, 34, centerX + 100, 35, DIVIDER_COLOR);

        // 内容区域裁剪，滚动时控件不会画到标题上（在 renderAfterWidgets 里关掉）
        context.enableScissor(0, CONTENT_TOP - 4, this.width, contentBottom());
    }

    @Override
    protected void renderAfterWidgets(GuiGraphicsExtractor context) {
        int centerX = this.width / 2;
        int contentBottom = contentBottom();

        int toggleTitleY = CONTENT_TOP + toggleSectionTitleBaseY() + SECTION_TITLE_TEXT_OFFSET - scrollOffset;
        context.centeredText(this.font, Component.literal("信息开关"), centerX, toggleTitleY, SECTION_COLOR);

        // 其他设置：横线上下留出一样长的空白
        int dividerY = CONTENT_TOP + basicSectionDividerBaseY() - scrollOffset;
        int basicTitleY = CONTENT_TOP + basicSectionTitleBaseY() + SECTION_TITLE_TEXT_OFFSET - scrollOffset;
        context.fill(centerX - 120, dividerY, centerX + 120, dividerY + 1, SUB_DIVIDER_COLOR);
        context.centeredText(this.font, Component.literal("其他设置"), centerX, basicTitleY, SECTION_COLOR);

        int basicTop = CONTENT_TOP + basicSectionContentBaseY() - scrollOffset;
        int fieldLeft = basicSectionFieldLeft();
        int secondGroupLeft = basicSectionSecondGroupLeft();

        // X 标签挨在输入框左边，颜色预览夹在两组控件中间
        Component xLabel = Component.literal("X:");
        context.text(this.font, xLabel, fieldLeft - LABEL_GAP - this.font.width(xLabel), basicTop + 6, LABEL_COLOR);

        context.fill(secondGroupLeft - 1, basicTop - 1,
                secondGroupLeft + COLOR_BOX_SIZE + 1, basicTop + COLOR_BOX_SIZE + 1, 0xFF000000);
        context.fill(secondGroupLeft, basicTop,
                secondGroupLeft + COLOR_BOX_SIZE, basicTop + COLOR_BOX_SIZE, config.color);

        int secondRowY = basicTop + ROW_HEIGHT;

        Component yLabel = Component.literal("Y:");
        context.text(this.font, yLabel, fieldLeft - LABEL_GAP - this.font.width(yLabel), secondRowY + 6, LABEL_COLOR);

        context.text(this.font, versionLabel(), secondGroupLeft, secondRowY + 6, LABEL_COLOR);

        int keyRowY = basicTop + ROW_HEIGHT * 2;
        context.text(this.font, OPEN_GUI_LABEL, keyRowLeft(), keyRowY + 6, LABEL_COLOR);

        if (maxScroll > 0) {
            int barX = this.width - 10;
            int barTop = CONTENT_TOP;
            int barHeight = contentBottom - barTop;
            context.fill(barX, barTop, barX + 4, contentBottom, SCROLLBAR_TRACK);
            int thumbHeight = Math.max(20, barHeight * barHeight / (barHeight + maxScroll));
            int thumbTop = barTop + (barHeight - thumbHeight) * scrollOffset / maxScroll;
            context.fill(barX, thumbTop, barX + 4, thumbTop + thumbHeight, SCROLLBAR_THUMB);
        }

        context.disableScissor();
    }

    /**
     * 关闭界面。
     * <p>
     * 界面里的改动都是即时保存的，所以 ESC / 退出只是回到上一界面，不会撤销任何东西。
     */
    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
