package com.xdp.erp.accounting.utils;

import org.apache.commons.lang3.ObjectUtils;

import java.util.List;
import java.util.Objects;

public class SortUtils {

    public static void sortAndMoveNonDates(List<String> list) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }
        list.sort((s1, s2) -> {
            boolean isDate1 = isDate(s1);
            boolean isDate2 = isDate(s2);

            if (isDate1 && isDate2) {
                return compareDates(s1, s2); // So sánh các chuỗi ngày tháng
            } else if (isDate1) {
                return -1; // s1 là ngày tháng, s1 sẽ được đưa lên trước
            } else if (isDate2) {
                return 1; // s2 là ngày tháng, s2 sẽ được đưa lên trước
            } else {
                return 0; // Cả hai không phải ngày tháng, giữ nguyên vị trí
            }
        });
    }

    // Hàm kiểm tra xem một chuỗi có phải là ngày tháng hay không
    private static boolean isDate(String str) {
        // Định dạng ngày tháng dd/mm/yyyy
        String regex = "\\d{2}/\\d{4}";
        return str.matches(regex);
    }

    // Hàm so sánh hai chuỗi ngày tháng
    private static int compareDates(String date1, String date2) {
        String[] parts1 = date1.split("/");
        String[] parts2 = date2.split("/");

        // So sánh năm
        int year1 = Integer.parseInt(parts1[1]);
        int year2 = Integer.parseInt(parts2[1]);
        if (year1 != year2) {
            return year1 - year2;
        }

        // So sánh tháng
        int month1 = Integer.parseInt(parts1[0]);
        int month2 = Integer.parseInt(parts2[0]);
        return month1 - month2;
    }

}
