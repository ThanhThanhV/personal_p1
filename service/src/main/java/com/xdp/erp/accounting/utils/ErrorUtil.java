package com.xdp.erp.accounting.utils;

import com.xdp.lib.utils.MessageContext;

public class ErrorUtil {

    public static String errorMessage(String messageId) {
        return MessageContext.getMessage(messageId);
    }

    public static String errorMessage(String messageId, String extraMessageParam) {
        var message = MessageContext.getMessage(messageId);
        return String.format(message ,  extraMessageParam);
    }

    public static String errorMessage(String messageId, Object... args) {
        var message = MessageContext.getMessage(messageId);
        return String.format(message ,  args);
    }

    /**
     * Translates a message key (e.g. BusinessException message) using message_xx.properties.
     * Falls back to the key itself when it is not defined.
     */
    public static String translate(String messageKey) {
        if (messageKey == null || messageKey.isBlank()) {
            return messageKey;
        }
        try {
            String message = MessageContext.getMessage(messageKey);
            return message == null || message.isBlank() ? messageKey : message;
        } catch (Exception e) {
            return messageKey;
        }
    }

}
