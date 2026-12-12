package com.cxk.gameinfo.gui;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 同时兼容 Minecraft 26.2 / 26.3 / 26.4 的界面基类。
 * <p>
 * 26.4 把界面的渲染入口从
 * {@code extractRenderState(GuiGraphicsExtractor, int mouseX, int mouseY, float partialTick)}
 * 改成了只有 {@code extractRenderState(GuiGraphicsExtractor)} 一个参数，而且鼠标坐标改从
 * extractor 里取。为了让同一个 jar 在三个版本上都能跑，这里把两条入口都声明出来：
 * <ul>
 *   <li>单参版本：26.4 走这条路；</li>
 *   <li>四参版本：26.2 / 26.3 走这条路。</li>
 * </ul>
 * 两个入口都按「画背景 → 原版画控件 → 画前景」的顺序执行，子类只需要实现
 * {@link #renderBeforeWidgets} 和 {@link #renderAfterWidgets}。
 * <p>
 * 两个入口调用父类实现时都用 {@link MethodHandle}（{@code findSpecial}）而不是 {@code super.xxx(...)}：
 * 26.4 的 {@code Screen} 里没有四参方法、26.2/26.3 里没有单参方法，直接写 {@code super} 会编译不过；
 * 而且用句柄还能保证字节码里不残留「指向当前版本不存在的父类方法」的常量池引用。
 * 找不到方法时句柄为 {@code null}——那时对应的入口本来就不会被原版调用，所以不会有影响。
 */
public abstract class CompatScreen extends Screen {
    /**
     * 26.4 的 {@code Screen.extractRenderState(GuiGraphicsExtractor)}。
     * 26.2 / 26.3 上不存在，为 {@code null}。
     */
    private static final MethodHandle CURRENT_EXTRACT_RENDER_STATE = findScreenExtractRenderState(
            MethodType.methodType(void.class, GuiGraphicsExtractor.class));

    /**
     * 26.2 / 26.3 的 {@code Screen.extractRenderState(GuiGraphicsExtractor, int, int, float)}。
     * 26.4 上不存在，为 {@code null}。
     */
    private static final MethodHandle LEGACY_EXTRACT_RENDER_STATE = findScreenExtractRenderState(
            MethodType.methodType(void.class, GuiGraphicsExtractor.class, int.class, int.class, float.class));

    private static MethodHandle findScreenExtractRenderState(MethodType type) {
        try {
            // findSpecial 要求 specialCaller 等于 lookup 所在的类，所以只能放在本类里找
            return MethodHandles.lookup().findSpecial(Screen.class, "extractRenderState", type, CompatScreen.class);
        } catch (NoSuchMethodException | IllegalAccessException e) {
            // 当前版本没有这个签名，正常情况，对应的入口不会被原版调用
            return null;
        }
    }

    protected CompatScreen(Component title) {
        super(title);
    }

    /** 26.4 的渲染入口。 */
    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        renderBeforeWidgets(context);
        callSuper(CURRENT_EXTRACT_RENDER_STATE, context);
        renderAfterWidgets(context);
    }

    /**
     * 26.2 / 26.3 的渲染入口。
     * <p>
     * 26.4 的父类没有这个方法，所以这里不能加 {@code @Override}；反过来，在 26.2 / 26.3 上
     * 它就是父类抽象/虚方法的实现，原版会主动调到这里。
     */
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTick) {
        renderBeforeWidgets(context);
        callSuper(LEGACY_EXTRACT_RENDER_STATE, context, mouseX, mouseY, partialTick);
        renderAfterWidgets(context);
    }

    /**
     * 调用父类的同名实现。
     * <p>
     * 这里用 {@link MethodHandle} 而不是直接写 {@code super.xxx(...)}，是为了让字节码里不留下
     * 任何指向「当前版本不存在的父类方法」的常量池引用——否则旧版本加载本类时虽然不会立刻报错，
     * 但一旦有人调到那条分支就会 {@link NoSuchMethodError}。
     */
    private void callSuper(MethodHandle handle, GuiGraphicsExtractor context) {
        if (handle == null) {
            return;
        }
        try {
            handle.invoke(this, context);
        } catch (Throwable t) {
            throw new IllegalStateException("无法调用 Screen.extractRenderState，界面渲染已中止", t);
        }
    }

    private void callSuper(MethodHandle handle, GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTick) {
        if (handle == null) {
            return;
        }
        try {
            handle.invoke(this, context, mouseX, mouseY, partialTick);
        } catch (Throwable t) {
            throw new IllegalStateException("无法调用 Screen.extractRenderState，界面渲染已中止", t);
        }
    }

    /** 原版绘制控件之前：背景、标题、裁剪区等。 */
    protected void renderBeforeWidgets(GuiGraphicsExtractor context) {
    }

    /** 原版绘制控件之后：标签、滚动条、说明文字等（仍在裁剪区内）。 */
    protected void renderAfterWidgets(GuiGraphicsExtractor context) {
    }
}
