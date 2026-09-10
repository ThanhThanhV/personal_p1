package com.xdp.erp.accounting.utils;

import lombok.Getter;

public class Constants extends com.xdp.lib.utils.Constants {

    public static final String APP_NAME = "erp-accounting-service-v2";
    public static final Integer DELETED = 1;
    public static final Integer NOT_DELETED = 0;

    public static final Integer TRANSACTION_RECORD_TYPE_DEBIT = 1;
    public static final Integer TRANSACTION_RECORD_TYPE_CREDIT = 2;

    public static final Integer ACCOUNT_TYPE_BALANCE_SHEET = 2;
    public static final Integer ACCOUNT_TYPE_REVENUE_COST = 1;

    public static final Integer ACCOUNTING_METHOD_ONE_WAY = 1;
    public static final Integer ACCOUNTING_METHOD_TWO_WAY = 2;

    public static final Integer ACCOUNT_TYPE_EXPENSE_ITEM = 3;

    public static final Integer EVALUATATION_METHOD_TYPE_FIFO = 1;

    public static final Integer EVALUATATION_METHOD_TYPE_LIFO = 2;

    public static final Integer EVALUATATION_METHOD_TYPE_INSTANT_AVERAGE = 3;

    public static final Integer EVALUATATION_METHOD_TYPE_NAMELY_REALITY = 4;

    public static final Integer DEPR_METHOD_TYPE_LINE = 1;

    public static final Integer DEPR_METHOD_TYPE_FAST_DEPRECIATION = 2;

    public static final Integer TRANS_TYPE_COMMON = 1;

    public static final Integer TRANS_TYPE_CARRY_FORWARD = 2;
    public static final Integer ACC_FORWARD_TYPE_SENDER = 1;
    public static final Integer ACC_FORWARD_TYPE_RECEIVER = 2;

    public static final Integer AR_PAYMENT_METHOD_CASH = 1; // tien mat
    public static final Integer AR_PAYMENT_METHOD_TRANSFER = 2; // chuyen khoan

    public static final Integer CONTRA_STATUS_CLOSE = 0; // trạng thái cấn trừ đóng
    public static final Integer CONTRA_STATUS_OPEN = 1; // trạng thái cấn trừ mở

    public static final Integer BLOCK_STATUS_CLOSE = 0; // trạng thái block item đóng
    public static final Integer BLOCK_STATUS_OPEN = 1; // trạng thái block item mở

    public static final Integer CANCEL_STATUS_NORMAL = 0; // trạng thái binhg
    public static final Integer CANCEL_STATUS_OPEN = 1; // trạng thái hủy
    public static final Integer CANCEL_STATUS_CANCEL = 2; // trạng thái bị hủy
    public static final Integer CANCEL_STATUS_ADJUSTED = 3; // trạng thái bị hủy
    public static final Integer PERIOD_TYPE_DEFAULT = 1;
    public static final Integer PERIOD_TYPE_CUSTOM = 2;

    public static final Boolean TRUE = true;
    public static final Boolean FALSE = false;


    public static final String ERR_DUPLICATE = "duplicate-code-and-name";
    public static final String ERR_EXISTS = "exists";

    public enum CLASS_NAME {
        FA("FA"),
        GL("GL"),
        AP("AP"),
        AR("AR"),
        TREASURY_PAYMENT("TREASURY_PAYMENT"),
        TREASURY_PROFILE("TREASURY_PROFILE"),
        TREASURY_TRANSACTION("TREASURY_TRANSACTION"),
        TREASURY_HEADER("TREASURY_HEADER");
        String value;
        CLASS_NAME(String v) { this.value = v; }
        public String v(){return value;}
    }

    @Getter
    public enum Entity {
        gl_trans_header("gl_trans_header"),
        ap_trans_header("ap_trans_header"),
        ar_trans_header("ar_trans_header"),
        treasury_header("treasury_header");
        private final String value;

        Entity(String value) {
            this.value = value;
        }

        public static Entity fromValue(String value) {
            for (Entity entity : Entity.values()) {
                if (entity.getValue().equalsIgnoreCase(value)) {
                    return entity;
                }
            }
            throw new IllegalArgumentException("Không tìm thấy Entity cho giá trị: " + value);
        }
    }

    public enum RECON_ACCOUNT_TYPE {
        asset(1)
        , customer(2)
        , vendor(3)
        , account(4)
        , normalAccount(5)
        ;
        Integer value;
        RECON_ACCOUNT_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum MODULE_ID {
        GL(1L)
        , AR(2L)
        , INV(3L)
        , FA(4L)
        , AP(5L)
        , ALL(6L)
        , PO(7L)
        , POR(-7L)
        , SO(8L)
        , DOR(-8L)
        , TREASURY(14L)
        ;
        Long value;
        MODULE_ID(Long v){
            this.value = v;
        }
        public Long v(){return value;}
    }

    public enum METHOD {
        INPUT(1L)
        , OUTPUT(2L)

        ;
        Long value;
        METHOD(Long v){
            this.value = v;
        }
        public Long v(){return value;}
    }

    public enum FUNC_TYPE {
        gl(0)                             // danh sach giao dich GL
        , carry_forward(1)                 // ket chuyen
        , exchange_rate_evaluate(2)        // danh gia ti gia
        , allocation_of_prepayment(3)      // phan bo tra truoc
        , customer_down_payment(4)         // khach hang tra truoc
        , customer_invoice(5)              // tang giam cong no
        , customer_incoming_payment(6)     // thu tien khach hang
        , vendor_down_payment(7)           // tra truoc nha cung cap
        , vendor_invoice(8)                // tang giam cong no phai thu
        , vendor_outgoing_payment(9)       // thanh toan nha cung cap
        , post_with_clearing(10)           // can tru
        , inventory_import(11)             // nhap kho
        , inventory_export(12)             // xuat kho
        , inventory_transfer(13)           // chuyen kho
        , asset_acquisition(14)            // ghi tang tai san
        , asset_retirement(15)             // ghi giam tai san
        , asset_revaluation(16)            // dieu chinh tai san
        , asset_disposal(17)               // thanh ly tai san
        , asset_group_transfer(18)         // chuyen nhom tai san
        , purchase_order(19)         // PO
        , sale_order(20)         // SO
        , delivery_order(21)         // DO
        , vendor_invoice_po(22)         // // tang giam cong no po
        , customer_invoice_do(23)         // // tang giam cong no do
        , tool_allocation(24)         // // phân bổ ccdc
        , asset_depreciation(25)         // // khấu hao
        , TREASURY_PAYMENT(26) // thanh toan ho so vay
        , TREASURY_TRANSACTION(27) // thanh toan ho so vay
        , off_balance(28)                  // but toan ngoai bang - hach toan 1 ve, khong doi ung
        ;
        Integer value;
        FUNC_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum EX_RATE_EVALUATE_STAGE {
        draft(1)
        , reviewed(2)
        , approved(3)
        , rejected(4);
        Integer value;
        EX_RATE_EVALUATE_STAGE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public static enum DEBIT_STATUS {
        beforeDue(1),
        due(2),
        afterDue(3);

        Integer value;

        private DEBIT_STATUS(Integer v) {
            this.value = v;
        }

        public Integer v() {
            return this.value;
        }
    }

    public enum AR_DOC_TYPE {
        customerInvoice(1) // cong no phai thu
        , downPayment(2) // khach hang tra truoc
        , incomingPayment(3) // thu tien khach hang
        , postWithClearing(4) // can tru
        , customerInvoiceDo(5); // cong no phai thu do

        Integer value;
        AR_DOC_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum AP_DOC_TYPE {

        vendorInvoice(1) // cong no phai tra
        , downPayment(2) // tra truoc nha cung cap
        , outGoingPayment(3) // thanh toan nha cung cap
        , postWithClearing(4) // can tru
        , vendorInvoicePo(5); // cong no phai tra po
        Integer value;
        AP_DOC_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }



    public enum TRANSACTION_POSTING_TYPE {
        common(1)
        , invert(2)
        , negative(3)
        , allocation(4);
        Integer value;
        TRANSACTION_POSTING_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum BATCH_STATUS {
        init(0)
        , approved(1)
        , analyzed(2);
        Integer value;
        BATCH_STATUS(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TRANSACTION_STATUS {
        init(1)
        , posted(2);
        Integer value;
        TRANSACTION_STATUS(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TRANSACTION_HEADER_STATUS {
        draft(1)
        , waiting (2)
        , approved(3)
        , reject(4);
        Integer value;
        TRANSACTION_HEADER_STATUS(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TERM_BASE_DATE {
        invoiceDate(1)
        , orderDate(2)
        , exportDate(3)
        , importDate(4);
        Integer value;
        TERM_BASE_DATE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TYPE{
        openingBalance(1)  // số dư đầu kỳ
        ,closingBalance(2)  // số dư cuối kỳ
        ,debtIncurred(3) // số phát sinh nợ
        ,creIncurred(4); // số phát sinh có

        Integer value;
        TYPE(Integer v) { this.value = v; }
        public Integer v(){return value;}



    }

    public enum TAX_TYPE {
        input(1)
        , output(2)
        , FCT(3);
        Integer value;
        TAX_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TERM_DUE_TYPE {
        byDay(1)
        , byDate(2);
        Integer value;
        TERM_DUE_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum TERM_DISCOUNT_TYPE {
        byDay(1)
        , byDate(2);
        Integer value;
        TERM_DISCOUNT_TYPE(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public static final Integer STATUS_ACTIVE = 1;

    public static final Integer STATUS_INACTIVE = 0;

    public static final Integer MD_UNIT_TYPE_STANDARD = 1;

    public static final Integer MD_UNIT_TYPE_DEPEND = 0;

    public static final Integer MD_INV_ORG_CENTER = 1;
    public static final Integer MD_INV_ORG_POSITION = 2;
    public static final Integer MD_INV_ORG_INV = 3;

    public enum ORGANIZATION {
        organization(1),
        branch(2),
        division(3)
        ;

        int value;

        ORGANIZATION(int v) {
            this.value = v;
        }

        public int v() {
            return this.value;
        }
    }
    public enum PRICE_TYPE {
        listPrice(1)  // Don gia
        ,discounts(2)  // Chiết khấu cho đơn hàng
        ,surcharges(3) // Phu phi
        ,purchaseCosts(4) // Chi phí mua hàng
        ,tax(5) // Thuế GTGT
        ,otherTax(6) // Thuế khác
        ,otherDiscounts(7);  // Chiết khấu khác
        Integer value;
        PRICE_TYPE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }
    public enum PURPOSE {
        po(1)  // Ap dung cho don hang
        ,item(2);  // Ap dung cho hhvt

        Integer value;
        PURPOSE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum ASSET_STATUS {
        not_use(1)  // chua su dung
        ,in_use(2)  // dang su dung
        ,retired(3);
        Integer value;
        ASSET_STATUS(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum FLOW {
        purchase_input_warehouse(1)  // Mua hàng nhập kho
        ,purchase_assets(2)  // mua tài sản qua PO
        ,output_warehouse_assets(3);// xuất kho tài sản

        Integer value;
        FLOW(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum FLOW_PO {
        purchase_input_warehouse(1)  // Mua hàng nhập kho
        ,cost_site(2)  // Dịch vụ chi phí
        ,cost_statistical_figures(3)  // Chỉ số thống kê
        ,cost_work_order(4)  // "Lệnh sản xuất
        ,assets(5);// tài sản

        Integer value;
        FLOW_PO(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }
    public enum PURCHASE_ORDER_STAGE {
        draft(1), // "Nháp",
        waitingForApproval(2), // "Chờ phê duyệt",
        approval(3), // "Phê duyệt",
        inProgress(4), // "Đang thực hiện",
        rejected(5), // "Từ chối",
        cancel(6), // "Hủy bỏ",
        completed(7); // "Hoàn thành",

        Integer value;
        PURCHASE_ORDER_STAGE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum PURCHASE_REQUEST_STAGE {
        draft(1),// "Nháp",
        waitingApproval(2),// "Chờ phê duyệt",
        approval(3),// "Phê duyệt",
        cancel(4);// "Hủy bỏ",

        Integer value;
        PURCHASE_REQUEST_STAGE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }
    public enum PRICE_SETTING {
        quantity(1),// "số lượng",
        percentage(2);// "phần trăm",

        Integer value;
        PRICE_SETTING(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }
    public enum POSITIVE {
        positive(true),// "duong",
        negative(false);// "am",

        Boolean value;
        POSITIVE(Boolean v) { this.value = v; }
        public Boolean v(){return value;}
    }

    public enum ACCOUNT_MAPPING_TYPE {
        groupCostElement(1);// "Nhóm tài khoản",

        Integer value;
        ACCOUNT_MAPPING_TYPE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum STATE {
        draft("DRAFT"),// "nháp",
        pending("PENDING"), // "chờ phê duyệt"
        cancel("CANCELED"), //huỷ
        approve("APPROVED"), //phê duyệt
        rejected("REJECTED"); //từ chối
        String value;
        STATE(String v) { this.value = v; }
        public String v(){return value;}
    }

    public enum AUTO_FIELD_METHOD {
        method_import(1),// "nhập",
        method_export(2); // "xuất"
        Integer value;
        AUTO_FIELD_METHOD(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum ASSET_TYPE {
        asset(1),// "tài sản",
        tool(2); // "công cụ dụng cụ"
        Integer value;
        ASSET_TYPE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }
    public enum ASSET_DEPRECIATION_METHOD {
        all(1),// "Tất cả",
        list(2); // "Danh sách"
        Integer value;
        ASSET_DEPRECIATION_METHOD(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum REPORT_TYPE{
        balance_sheet(1L),
        income_statement(2L),
        direct_cash_flow_statement(3L),
        indirect_cash_flow_statement(4L),
        trial_balance(5L);
        Long value;
        REPORT_TYPE(Long v) { this.value = v; }
        public Long v(){return value;}
    }
    public enum ITEM_TYPE_PRICE {
        average(2)  // Gia binh quan
        ,inout(3) // Nhap truoc xuat truoc
        ,specific(4) // dich danh
        ,none(5); // Khong tinh gia
        Integer value;
        ITEM_TYPE_PRICE(Integer v) { this.value = v; }
        public Integer v(){return value;}
    }

    public enum PROFILE_TYPE {
        LENDING(1L)  // LENDING
        ,BORROWING(2L); // BORROWING
        Long value;
        PROFILE_TYPE(Long v) { this.value = v; }
        public Long v(){return value;}
    }

    public enum WORKFLOW_STATUS {
        draft(1)
        , waiting (2)
        , approved(3)
        , reject(4);
        Integer value;
        WORKFLOW_STATUS(Integer v){
            this.value = v;
        }
        public Integer v(){return value;}
    }

    public enum HISTORY_CHANGE_TYPE {
        add("ADD")
        , update ("UPDATE")
        , remove("REMOVE");
        String value;
        HISTORY_CHANGE_TYPE(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum TREASURY_STATE {
        pending("PENDING")
        , partial ("PARTIAL")
        , overdue ("OVERDUE")
        , cancelled("CANCELLED")
        , paid("PAID");
        String value;
        TREASURY_STATE(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum TREASURY_TRANSACTION_TYPE {
        principal("PRINCIPAL")
        , interest ("INTEREST")
        , fee ("FEE")
        , penalty("PENALTY");
        String value;
        TREASURY_TRANSACTION_TYPE(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum CAL_INTEREST_METHOD {
        simple("SIMPLE") // Lai don
        , compound ("COMPOUND"); // Lai kep
        String value;
        CAL_INTEREST_METHOD(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum INTEREST_TYPE {
        fixed("FIXED")
        , floating ("FLOATING");
        String value;
        INTEREST_TYPE(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

    public enum TREASURY_TRANSACTION_STATE {
        pending("PENDING")
        , paid ("PAID")
        , partial("PARTIAL")
        , overdue("OVERDUE")
        , cancelled("CANCELLED");
        String value;
        TREASURY_TRANSACTION_STATE(String v){
            this.value = v;
        }
        public String v(){return value;}
    }

}