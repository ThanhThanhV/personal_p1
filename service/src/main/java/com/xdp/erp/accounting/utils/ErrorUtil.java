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

}
