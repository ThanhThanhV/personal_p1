package com.xdp.erp.accounting.utils;

import camundajar.impl.com.google.gson.Gson;
import org.apache.poi.ss.formula.functions.T;

public class MapUtils {

    public static  <T> T convertMapToClass(String content, Class<T> clazz) {
        Gson g = new Gson();
        try {
            return g.fromJson(content, clazz);
        } catch (Exception e) {
            try {
                return clazz.getDeclaredConstructor().newInstance();
            } catch (Exception ex) {
                throw new RuntimeException("Unable to create an instance of " + clazz.getName(), ex);
            }
        }
    }
}
