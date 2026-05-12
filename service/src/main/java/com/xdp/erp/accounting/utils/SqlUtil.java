package com.xdp.erp.accounting.utils;

public class SqlUtil {

    public static String processSearchString(String searchString){
        var string = searchString.replaceAll("_" , "\\\\_" );
        return string;
    }

}
