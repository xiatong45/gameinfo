package com.cxk.gameinfo.keybind;

import com.cxk.gameinfo.GameinfoClient;
import com.cxk.gameinfo.gui.GameInfoConfigScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** 按键绑定：按快捷键打开配置界面 */
public class KeybindHandler {

    /**
     * 打开配置菜单的默认按键：字母 U。
     *
     * 这里存的是「按键名」而不是数字键码（以前的 GLFW.GLFW_KEY_U = 85）：
     * 26.3 换了一套键盘键码编号，写死的 85 在 26.3 上会被解释成「小键盘 *」，
     * 用按键名在运行时解析，26.2 和 26.3 拿到的都是真正的 U。
     */
    public static final String DEFAULT_OPEN_GUI_KEY_NAME = "key.keyboard.u";

    /** 打开配置菜单的快捷键，配置界面里的「重置」会把它改回默认值 */
    public static KeyMapping openGuiKeyBinding;

    public static void register() {
        registerOpenGui();
    }

    /** 默认按键（字母 U），按当前游戏版本的键码表解析出来 */
    public static InputConstants.Key defaultOpenGuiKey() {
        return InputConstants.getKey(DEFAULT_OPEN_GUI_KEY_NAME);
    }

    /** 当前按键是不是默认的 U（配置界面里用它决定「重置」按钮能不能点） */
    public static boolean isDefaultOpenGuiKey() {
        return openGuiKeyBinding != null
                && DEFAULT_OPEN_GUI_KEY_NAME.equals(openGuiKeyBinding.saveString());
    }

    /** 把快捷键恢复成默认的 U（配置界面里的「重置」按钮），写法和原版按键设置里的重置按钮一致 */
    public static void resetOpenGuiKey() {
        if (openGuiKeyBinding == null) {
            return;
        }
        openGuiKeyBinding.setKey(defaultOpenGuiKey());
        KeyMapping.resetMapping();
    }

    public static void registerOpenGui() {
        // 用解析出来的 U 键（类型 + 键码）注册，这样默认键在任何版本里都是 U
        InputConstants.Key defaultKey = defaultOpenGuiKey();
        openGuiKeyBinding = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.gameinfo.open_gui", // 翻译键
                defaultKey.getType(),
                defaultKey.getValue(),
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(GameinfoClient.modName, "keybindings"))
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGuiKeyBinding.consumeClick()) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.gui.screen() == null) {
                    mc.gui.setScreen(new GameInfoConfigScreen(null));
                }
            }
        });
    }
}
