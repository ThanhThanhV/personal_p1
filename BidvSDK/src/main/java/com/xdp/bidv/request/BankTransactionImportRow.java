package com.xdp.bidv.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Một dòng trong file Excel import giao dịch ngân hàng. Giá trị giữ dạng chuỗi như người dùng nhập,
 * BE chuẩn hoá và kiểm tra; kết quả trả về trong errors/duplicate.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class BankTransactionImportRow {

    // Số dòng trong file, để báo lỗi
    private Integer rowNumber;

    private String accountNo;
    // dd/MM/yyyy
    private String transDate;
    // HH:mm:ss, HH:mm hoặc HHmmss; trống = 00:00:00
    private String transTime;
    // D = báo nợ, C = báo có
    private String dorc;
    private String amount;
    private String currency;
    private String refNo;
    private String seq;
    private String remark;

    private String frBankName;
    private String frAccNo;
    private String frAccName;
    private String toBankName;
    private String toAccNo;
    private String toAccName;

    private List<String> errors = new ArrayList<>();
    // Đã có trong hệ thống hoặc lặp lại trong file: bỏ qua khi import
    private boolean duplicate;
}
