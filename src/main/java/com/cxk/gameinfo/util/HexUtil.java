package com.cxk.gameinfo.util;

public class HexUtil {

    /**
     * 十进制转 16 进制字符串（带 0x 前缀，8位大写）
     */
    public static String toHex(int value) {
        return String.format("0x%08X", value);
    }

    /**
     * 转为 6 位 RGB 十六进制字符串（大写，不带前缀，如 55FFFF）
     */
    public static String toRgbHex(int value) {
        return String.format("%06X", value & 0xFFFFFF);
    }

    /**
     * 解析颜色字符串，兼容 RRGGBB、#RRGGBB、AARRGGBB、0xAARRGGBB 等写法。
     * 返回 ARGB int（6 位 RGB 会自动补上 FF 不透明度），非法时返回 fallback。
     */
    public static int parseColor(String value, int fallback) {
        if (value == null) {
            return fallback;
        }
        String s = value.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        if (s.startsWith("0x") || s.startsWith("0X")) {
            s = s.substring(2);
        }
        if (s.length() != 6 && s.length() != 8) {
            return fallback;
        }
        try {
            long parsed = Long.parseLong(s, 16);
            if (s.length() <= 6) {
                return 0xFF000000 | (int) (parsed & 0xFFFFFF);
            }
            return (int) parsed;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /**
     * 16 进制字符串转十进制 int，支持带或不带 0x 前缀
     */
    public static int toDecimal(String hexString) {
        String cleaned = hexString.startsWith("0x") || hexString.startsWith("0X")
                ? hexString.substring(2)
                : hexString;
        return (int) Long.parseLong(cleaned, 16);
    }
}
