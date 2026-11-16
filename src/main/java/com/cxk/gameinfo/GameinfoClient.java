package com.cxk.gameinfo;

import com.cxk.gameinfo.config.GameInfoConfig;
import com.cxk.gameinfo.hud.HudOverlay;
import com.cxk.gameinfo.keybind.KeybindHandler;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.minecraft.resources.Identifier;


public class GameinfoClient implements ClientModInitializer {
    public static String modName = "gameinfo";
    public static GameInfoConfig config = new GameInfoConfig(); // 初始化配置
    public static HudOverlay hudOverlay = new HudOverlay(); // 创建HUD覆盖层

    @Override
    public void onInitializeClient() {
        KeybindHandler.register(); // 注册按键绑定
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(modName, "custom_text"), hudOverlay); // 注册HUD元素
    }

    /**
     * 读取界面显示的模组版本号。
     * <p>
     * 构建时会把 gradle.properties 中 mod_version 末尾的“-游戏版本”去掉
     * （如 1.16.6-26.2 -> 1.16.6），写入 fabric.mod.json 的
     * custom."gameinfo:mod_version" 字段。这里直接读取该字段，
     * 与运行时实际游戏版本无关，所以模组放在任意游戏版本上都只显示模组版本。
     * <p>
     * 如果旧构建产物里没有这个自定义字段，则退回显示完整版本号。
     */
    public static String getModVersion() {
        return FabricLoader.getInstance()
                .getModContainer(modName)
                .map(container -> container.getMetadata())
                .map(metadata -> {
                    CustomValue customVersion = metadata.getCustomValue("gameinfo:mod_version");
                    if (customVersion != null && customVersion.getType() == CustomValue.CvType.STRING) {
                        return customVersion.getAsString();
                    }
                    return metadata.getVersion().getFriendlyString();
                })
                .orElse("unknown");
    }

    public static void logger(String message) {
        System.out.println("[DEBUG]： " + message);
    }

}
