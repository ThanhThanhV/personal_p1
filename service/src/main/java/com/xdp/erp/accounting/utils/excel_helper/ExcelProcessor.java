package com.xdp.erp.accounting.utils.excel_helper;

import com.aspose.cells.*;
import com.xdp.document.utils.Constants;
import com.xdp.lib.utils.MapUtils;
import org.apache.commons.lang3.ObjectUtils;

import java.util.List;
import java.util.Map;

import static com.xdp.erp.accounting.process.ExcelAccountingProcessor.DECIMAL_WITH_GROUP_SEPARATOR_2;

public class ExcelProcessor {

    public static void getStyle(Map<String, Object> mapStyle, Style style, StyleFlag styleFlag) {
        // Set default styles
        setDefaultStyles(style, styleFlag);

        // Set styles based on mapStyle
        if (mapStyle != null && !mapStyle.isEmpty()) {
            Integer fontSize = MapUtils.getInteger(mapStyle, Constants.SIZE_KEY, Constants.DEFAULT_FONT_SIZE);
            style.getFont().setSize(fontSize);

            setTextAlignmentStyle(mapStyle, style, styleFlag);
            setFontStyle(mapStyle, style, styleFlag);
            setFontColorStyle(mapStyle, style, styleFlag);
            setBackgroundColorStyle(mapStyle, style, styleFlag);
            setNumberFormatStyle(mapStyle, style);
            setCustomFormatStyle(mapStyle, style);
            setLockStyle(mapStyle, style, styleFlag);
            setIndentLevelStyle(mapStyle, style);
        } else {
            // Default styles when mapStyle is null or empty
            style.setHorizontalAlignment(TextAlignmentType.LEFT);
            style.setIndentLevel(0);
        }

        // Set final font name
        style.getFont().setName(Constants.DEFAULT_FONT_NAME);
    }

    private static void setDefaultStyles(Style style, StyleFlag styleFlag) {
        style.setTextWrapped(true);
        styleFlag.setBorders(true);
        styleFlag.setFont(true);
        styleFlag.setFontSize(true);
        styleFlag.setWrapText(true);
        styleFlag.setIndent(true);
    }

    private static void setTextAlignmentStyle(Map<String, Object> mapStyle, Style style, StyleFlag styleFlag) {
        String align = MapUtils.getString(mapStyle, Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY).toLowerCase();
        int textAlignmentType;
        switch (align) {
            case Constants.ALIGN_LEFT_KEY:
                textAlignmentType = TextAlignmentType.LEFT;
                break;
            case Constants.ALIGN_CENTER_KEY:
                textAlignmentType = TextAlignmentType.CENTER;
                break;
            case Constants.ALIGN_JUSTIFY_KEY:
                textAlignmentType = TextAlignmentType.JUSTIFY;
                break;
            default:
                textAlignmentType = TextAlignmentType.RIGHT;
                break;
        }
        styleFlag.setHorizontalAlignment(true);
        style.setHorizontalAlignment(textAlignmentType);
    }

    private static void setFontStyle(Map<String, Object> mapStyle, Style style, StyleFlag styleFlag) {
        List<String> fontStyles = (List<String>) mapStyle.get(Constants.FONT_STYLE_KEY);
        if (ObjectUtils.isNotEmpty(fontStyles)) {
            for (String fontStyle : fontStyles) {
                if (fontStyle.equalsIgnoreCase(Constants.BOLD_STYLE_KEY)) {
                    styleFlag.setFontBold(true);
                    style.getFont().setBold(true);
                }
                if (fontStyle.equalsIgnoreCase(Constants.UNDERLINE_STYLE_KEY)) {
                    styleFlag.setFontUnderline(true);
                    style.getFont().setUnderline(FontUnderlineType.SINGLE);
                }
                if (fontStyle.equalsIgnoreCase(Constants.ITALIC_STYLE_KEY)) {
                    styleFlag.setFontItalic(true);
                    style.getFont().setItalic(true);
                }
            }
        }
    }

    private static void setFontColorStyle(Map<String, Object> mapStyle, Style style, StyleFlag styleFlag) {
        String fontColor = MapUtils.getString(mapStyle, Constants.FONT_COLOR_KEY);
        if (ObjectUtils.isNotEmpty(fontColor)) {
            styleFlag.setFontColor(true);
            style.getFont().setColor(hex2Rgb(fontColor));
        }
    }

    private static void setBackgroundColorStyle(Map<String, Object> mapStyle, Style style, StyleFlag styleFlag) {
        String backgroundColor = MapUtils.getString(mapStyle, Constants.BACKGROUND_COLOR_KEY);
        if (ObjectUtils.isNotEmpty(backgroundColor)) {
            styleFlag.setCellShading(true);
            style.setPattern(BackgroundType.SOLID);
            style.setForegroundColor(hex2Rgb(backgroundColor));
        }
    }

    private static void setNumberFormatStyle(Map<String, Object> mapStyle, Style style) {
        Integer customFormat = MapUtils.getInteger(mapStyle, "formatNumber");
        if (ObjectUtils.isNotEmpty(customFormat)) {
            style.setNumber(customFormat);
        }
    }

    private static void setCustomFormatStyle(Map<String, Object> mapStyle, Style style) {
        String dataFormat = MapUtils.getString(mapStyle, "dataFormat", DECIMAL_WITH_GROUP_SEPARATOR_2);
        style.setCustom(dataFormat);
    }

    private static void setLockStyle(Map<String, Object> mapStyle, Style style, StyleFlag styleFlag) {
        Boolean lock = MapUtils.getBoolean(mapStyle, "lock");
        if (ObjectUtils.isNotEmpty(lock) && lock) {
            styleFlag.setLocked(true);
            style.setLocked(true);
        }
    }

    private static void setIndentLevelStyle(Map<String, Object> mapStyle, Style style) {
        Integer indentLevel = MapUtils.getInteger(mapStyle, "indentLevel");
        if (ObjectUtils.isNotEmpty(indentLevel)) {
            style.setIndentLevel(indentLevel);
        }
    }

    private static Color hex2Rgb(String hex) {
        try {
            hex = hex.replace("#", "");
            switch (hex.length()) {
                case 6:
                    return Color.fromArgb(
                            Integer.valueOf(hex.substring(0, 2), 16),
                            Integer.valueOf(hex.substring(2, 4), 16),
                            Integer.valueOf(hex.substring(4, 6), 16));
                case 8:
                    return Color.fromArgb(
                            Integer.valueOf(hex.substring(0, 2), 16),
                            Integer.valueOf(hex.substring(2, 4), 16),
                            Integer.valueOf(hex.substring(4, 6), 16),
                            Integer.valueOf(hex.substring(6, 8), 16));
            }
        } catch (Exception ex) {
            return Color.getWhite();
        }
        return Color.getWhite();
    }

}
