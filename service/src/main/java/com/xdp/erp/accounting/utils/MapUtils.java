package com.xdp.erp.accounting.utils;

import camundajar.impl.com.google.gson.Gson;
import org.apache.poi.ss.formula.functions.T;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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

    public static Map<String, Object> processMapperData(Map<String, Object> data) {
        Map<String, Object> result = new HashMap<>();
        if (!data.isEmpty()) {
            for (String prop : data.keySet()) {
                StringBuffer column = new StringBuffer();
                column.append(Pattern.compile("(?=\\p{Upper})").splitAsStream(prop).map(item -> item.toLowerCase()).collect(Collectors.joining("_")));
                result.put(column.toString(), data.get(prop));
            }
        }
        return result;
    }
}
