package com.xdp.erp.accounting.new_feature.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Đề nghị tạm ứng / thanh toán bên eoffice (GET eoffice-service-v2/advance-payment/{id}).
 * Chỉ khai báo các trường ERP cần dùng; các trường khác bỏ qua.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class EofficeAdvancePaymentDTO {
    private Long id;
    private String name;
    private String code;
    /** ADVANCE_INTERNAL, RETURN_INTERNAL, PAY_INTERNAL, ADVANCE_SUPPLIER, PAY_SUPPLIER */
    private String type;
    /** 5 mới, 2 chờ duyệt, 1 đã duyệt, 3 từ chối, 4 huỷ */
    private Integer status;
    private String purpose;
    /** Người yêu cầu: id nhân viên HCM; requesterInfo là thông tin nhân viên (có userMappingId) */
    private String requester;
    private Map<String, Object> requesterInfo;
    /** Hoàn ứng (RETURN_INTERNAL): id đề nghị tạm ứng gốc */
    private Long refId;
    private String refEntity;
    private Beneficiary involve;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Beneficiary {
        private Long id;
        private String bank;
        private String bankAccountNo;
        /** Mã loại tiền, vd VND */
        private String currencyType;
        private BigDecimal amountPayment;
        private String involveId;
        /** EMPLOYEE = trong công ty, TEXT = ngoài công ty (tên nhập tay), VENDOR = NCC (đề nghị NCC) */
        private String type;
        private BigDecimal totalAmount;
        /** Hoàn ứng: tổng đã sử dụng (thường null - lấy theo tổng totalAmountUsed của các dòng) */
        private BigDecimal totalAmountUsed;
        /** info.transferBank: banking = chuyển khoản, cash = tiền mặt */
        private Map<String, Object> info;
        private Map<String, Object> involveInfo;
        private Map<String, Object> bankInfo;
        /** Dòng chi tiết: content, totalAmount, ... */
        private List<Map<String, Object>> details;
    }
}
