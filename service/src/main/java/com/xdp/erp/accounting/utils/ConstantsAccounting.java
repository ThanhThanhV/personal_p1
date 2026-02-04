package com.xdp.erp.accounting.utils;

import com.xdp.lib.utils.MessageContext;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

public  class ConstantsAccounting {
    public static final List<Integer> TAX_CATEGORY = new ArrayList<>(List.of(1, 2, 3));
    public static final Integer ACCOUNT_TYPE_REVENUE_COST = 1;
    public static final Integer ACCOUNT_TYPE_BALANCE_SHEET = 2;
    public static final Integer ACCOUNT_TYPE_EXPENSE_ITEM = 3;
    public static final Integer ACCOUNT_TYPE_MONEY = 4;

    public static final Long CASH_BOOK_REPORT_TYPE = 0L;
    public static final Long BANK_BOOK_REPORT_TYPE = 1L;

    public static final String DATE_IMPORT_FORMAT = "dd/MM/yyyy";
    public enum PREPAYMENT_TYPE {
        REVENUE(1), COST(2), OTHER(3);
        Integer value;
        PREPAYMENT_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum PREPAYMENT_TYPE_NAME {

        REVENUE(1, "Doanh thu"),
        COST(2, "Chi phí"),
        OTHER(3, "Khác");

        private final Integer value;
        private final String description;

        PREPAYMENT_TYPE_NAME(Integer value, String description) {
            this.value = value;
            this.description = description;
        }

        public Integer getValue() {
            return value;
        }

        public String getDescription() {
            return description;
        }

        public static PREPAYMENT_TYPE_NAME fromValue(Integer value) {
            if (value == null) return null;
            for (PREPAYMENT_TYPE_NAME type : values()) {
                if (type.value.equals(value)) {
                    return type;
                }
            }
            return null;
        }
    }

    public enum PREPAYMENT_METHOD {
        FULL_MONTH(1), START_DATE(2);
        Integer value;
        PREPAYMENT_METHOD(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum ALLOW_STATUS {
        OPEN(1), CLOSE(2);
        Integer value;
        ALLOW_STATUS(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TRANSACTION_PERIOD {
        OPEN_BALANCE("1"), ARISED_AMOUNT("2"), END_BALANCE("3");
        String value;
        TRANSACTION_PERIOD(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public static String genKeyAccount(Long accountId, Long customerId) {
        StringBuilder genKey = new StringBuilder();
        genKey.append(accountId);
        genKey.append("-");
        genKey.append(customerId);
        return genKey.toString();
    }

    public static String getLocalisedText(String code) {
        return MessageContext.getMessage(code);
    }

    public static String getLocalisedText(String code,Object[] args) {
        return MessageContext.getMessage(code,args);
    }

    public enum ASSET_DEPRMETHOD {
        STRAIGHT_LINE(1, "Khấu hao đường thẳng"),
        DECLINING_BALANCE(2, "Khấu hao nhanh");

        private final Integer value;
        private final String description;

        ASSET_DEPRMETHOD(Integer value, String description) {
            this.value = value;
            this.description = description;
        }

        public Integer getValue() {
            return value;
        }

        public String getDescription() {
            return description;
        }

        @Override
        public String toString() {
            return description;
        }

        public static ASSET_DEPRMETHOD fromValue(Integer value) {
            for (ASSET_DEPRMETHOD method : ASSET_DEPRMETHOD.values()) {
                if (method.getValue().equals(value)) {
                    return method;
                }
            }
            throw new IllegalArgumentException("Không tìm thấy phương pháp khấu hao với giá trị: " + value);
        }
    }

    public enum ASSET_STATUS {
        in_use(1, "Chưa sử dụng"),
        not_use(2, "Sử dụng"),
        liquidated(3, "Đã ghi giảm/thanh lý"),
        liquidation_proposal(4, "Đề nghị thanh lý");

        private final Integer value;
        private final String description;

        ASSET_STATUS(Integer value, String description) {
            this.value = value;
            this.description = description;
        }

        public Integer getValue() {
            return value;
        }

        public String getDescription() {
            return description;
        }

        @Override
        public String toString() {
            return description;
        }

        public static ASSET_STATUS fromValue(Integer value) {
            for (ASSET_STATUS method : ASSET_STATUS.values()) {
                if (method.getValue().equals(value)) {
                    return method;
                }
            }
            throw new IllegalArgumentException("Không tìm thấy trạng thái với giá trị: " + value);
        }
    }

    public static enum CO_ELEMENT_TYPE {
        CO_ELEMENT("CO_ELEMENT"),
        PRE_PAYMENT("PRE_PAYMENT"),
        PRE_PAYMENT_ALLO("PRE_PAYMENT_ALLO");

        String value;

        private CO_ELEMENT_TYPE(String v) {
            this.value = v;
        }

        public String v() {
            return this.value;
        }
    }

    public static enum TRANS_CHANGE_TYPE {
        NORMAL(0),
        REPLACEMENT(1),
        ADJUSTMENT_AMOUNT(2),
        ADJUSTMENT_INF0(3);

        Integer value;

        private TRANS_CHANGE_TYPE(Integer v) {
            this.value = v;
        }

        public Integer v() {
            return this.value;
        }
    }

    @Getter
    public enum EntityType {
        pre_payment("pre_payment"),
        gl_trans_header("gl_trans_header"),
        item("item"); // Hang hoa

        private final String value;

        EntityType(String value) {
            this.value = value;
        }

        public static EntityType fromValue(String value) {
            for (EntityType entityType : EntityType.values()) {
                if (entityType.getValue().equalsIgnoreCase(value)) {
                    return entityType;
                }
            }
            throw new IllegalArgumentException("Không tìm thấy Entity Type cho giá trị: " + value);
        }
    }

    public enum MoonstoneTransactionCode {
        DOCUMENT_TYPE("AR_PKT26"),
        AR_DEFAULT("AR004");

        private final String value;

        MoonstoneTransactionCode(String value) {
            this.value = value;
        }

        public String v() {
            return value;
        }
    }

    public enum MoonstonePaymentMethodCode {
        CASH("TM"),
        TRANSFER("CK");

        private final String value;

        MoonstonePaymentMethodCode(String value) {
            this.value = value;
        }

        public String v() {
            return value;
        }
    }

    public enum MoonstoneAccountCode {
        CASH_DEBIT("111160102"),
        CASH_CREDIT("131160101"),
        TRANSFER_DEBIT("112160102"),
        TRANSFER_CREDIT("131160101");

        private final String value;

        MoonstoneAccountCode(String value) {
            this.value = value;
        }

        public String v() {
            return value;
        }
    }
}
