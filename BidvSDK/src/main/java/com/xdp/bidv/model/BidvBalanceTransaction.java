package com.xdp.bidv.model;

import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(
        name = "bidv_balance_transaction",
        indexes = @Index(name = "idx_bidv_balance_trans_treasury_payment", columnList = "treasury_payment_id")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BidvBalanceTransaction extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    /**
     * Link tới bảng log inbound.
     */
    @Column(name = "log_id")
    private Long logId;

    /**
     * 1. Ngày hạch toán giao dịch - ddMMyy.
     */
    @Column(name = "trans_date", length = 20)
    private String transDate;

    /**
     * 2. Giờ hạch toán giao dịch - HH24MISS.
     */
    @Column(name = "trans_time", length = 20)
    private String transTime;

    /**
     * 3. Số tài khoản nhận biến động số dư.
     */
    @Column(name = "account_no", length = 100)
    private String accountNo;

    /**
     * 4. Loại giao dịch: D/C.
     * C = Credit, D = Debit.
     */
    @Column(name = "dorc", length = 10)
    private String dorc;

    /**
     * 5. Loại tiền.
     */
    @Column(name = "currency", length = 20)
    private String currency;

    /**
     * 6. Số tiền giao dịch.
     */
    @Column(name = "amount", precision = 30, scale = 6)
    private BigDecimal amount;

    /**
     * 7. Nội dung giao dịch.
     */
    @Column(name = "remark", columnDefinition = "TEXT")
    private String remark;

    /**
     * 8. Số tham chiếu giao dịch - Số hạch toán tại Core BIDV.
     */
    @Column(name = "ref_no", length = 255)
    private String refNo;

    /**
     * 9. Mã ngân hàng gửi.
     */
    @Column(name = "fr_bank_code", length = 100)
    private String frBankCode;

    /**
     * 10. Tên tài khoản gửi.
     */
    @Column(name = "fr_acc_name", length = 500)
    private String frAccName;

    /**
     * 11. Số tài khoản gửi.
     */
    @Column(name = "fr_acc_no", length = 100)
    private String frAccNo;

    /**
     * 12. Tên ngân hàng gửi.
     */
    @Column(name = "fr_bank_name", length = 500)
    private String frBankName;

    /**
     * 13. Số thứ tự của giao dịch tại hệ thống BIDV.
     */
    @Column(name = "seq", length = 100)
    private String seq;

    /**
     * 14. Số dư tài khoản sau khi giao dịch.
     */
    @Column(name = "end_bal", precision = 30, scale = 6)
    private BigDecimal endBal;

    /**
     * 15. Số tham chiếu của kênh.
     */
    @Column(name = "channel_ref", length = 255)
    private String channelRef;

    /**
     * 16. Mã kênh thanh toán theo quy định BIDV.
     */
    @Column(name = "channel_id", length = 100)
    private String channelId;

    /**
     * 17. Mã ngân hàng nhận.
     */
    @Column(name = "to_bank_code", length = 100)
    private String toBankCode;

    /**
     * 18. Tên tài khoản nhận.
     */
    @Column(name = "to_acc_name", length = 500)
    private String toAccName;

    /**
     * 19. Số tài khoản nhận.
     */
    @Column(name = "to_acc_no", length = 100)
    private String toAccNo;

    /**
     * 20. Tên ngân hàng nhận.
     */
    @Column(name = "to_bank_name", length = 500)
    private String toBankName;

    /**
     * 21. Số tài khoản định danh.
     */
    @Column(name = "va", length = 100)
    private String va;

    /**
     * 22. Mã loại giao dịch theo quy định BIDV.
     */
    @Column(name = "trans_code", length = 100)
    private String transCode;

    /**
     * 23. Ngày tạo giao dịch.
     */
    @Column(name = "business_date", length = 20)
    private String businessDate;

    /**
     * 24. Trường mở rộng 1.
     */
    @Column(name = "ext1", length = 500)
    private String ext1;

    /**
     * 25. Trường mở rộng 2.
     */
    @Column(name = "ext2", length = 500)
    private String ext2;

    /**
     * 26. Trường mở rộng 3.
     */
    @Column(name = "ext3", length = 500)
    private String ext3;

    /**
     * 27. Trường mở rộng 4.
     */
    @Column(name = "ext4", length = 500)
    private String ext4;

    /**
     * 28. Trường mở rộng 5.
     */
    @Column(name = "ext5", length = 500)
    private String ext5;

    /**
     * Raw JSON transaction sau khi decrypt.
     */
    @Column(name = "raw_data", columnDefinition = "TEXT")
    private String rawData;

    /**
     * NEW / PROCESSING / SUCCESS / FAILED.
     */
    @Column(name = "status_trans", length = 50)
    private String statusTrans;

    /**
     * Có phải bản ghi trùng do BIDV retry không.
     */
    @Column(name = "duplicated")
    private Boolean duplicated = false;

    /**
     * Chứng từ treasury_payment đã liên kết. NULL = chưa liên kết (còn trong pool).
     */
    @Column(name = "treasury_payment_id")
    private Long treasuryPaymentId;

    /**
     * Nguồn dữ liệu: API = BIDV đẩy về, IMPORT = người dùng import Excel. NULL (bản ghi cũ) coi như API.
     */
    @Column(name = "source", length = 20)
    private String source;
}