package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDTO;
import com.xdp.erp.accounting.new_feature.dto.request.CreateApTransHeaderPayment;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_payment")
@EqualsAndHashCode(callSuper = false)
public class TreasuryPayment extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    // Loại sản phẩm tài chính
    private Long productTypeId;
    // Loại dòng tiền
    private Long cashflowTypeId;
    // Loại giao dịch
    private Long transactionTypeId;

    // Số chứng từ
    private String documentNumber;

    // Ngày chứng từ
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant docDate;

    // Ngày hạch toán
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;

    // Diễn giải
    private String description;

    /**
     * Loại thu/chi:
     * 1 - Thu
     * 2 - Chi
     */
    private Integer treasuryType;


    // Loại tiền
    private Long currencyId;

    // Phuc vu AR/AP
    private Long customerId;
    private Long vendorId;

    // Phương thức thanh toán
    private Long paymentMethod;

    // Số tài khoản chi
    private String paymentAccountNumber;

    // Tên người gửi
    private String senderName;

    // Ngân hàng chi
    private String paymentBankName;

    // Số tài khoản nhận
    private String receiveAccountNumber;

    // Ngân hàng nhận
    private String receiveBankName;

    // Tên người nhận
    private String receiverName;

    // Số tiền nguyên tệ
    private BigDecimal transactionAmount;

    // Số tiền quy đổi
    private BigDecimal localAmount;

    // Hồ sơ thu/chi
    private Long treasuryProfileId;

    // Số tham chiếu
    private String referenceNumber;

    // Loại tạo chứng từ
    private Integer typeCreate;

    // ID giao dịch tham chiếu AP/AR/khoản vay
    private Long referenceTransactionId;

    // Giao dịch tham chiếu AP/AR/khoản vay
    private String referenceTransaction;

    // Trạng thái nghiệp vụ giao dịch
    private Integer transactionStage;

    // Loại dữ liệu mở rộng
    private String type;

    // Trạng thái dữ liệu mở rộng
    private String state;

    // Chứng từ nguồn bên ngoài sinh ra phiếu này (vd ADVANCE_INTERNAL = đề nghị tạm ứng nội bộ eoffice)
    private String sourceType;

    // Id chứng từ nguồn bên ngoài (vd id advance_payment của eoffice)
    private Long sourceId;

    // Trạng thái hủy chứng từ: 0 = bình thường, 1 = chứng từ hủy, 2 = chứng từ bị hủy
    private Integer cancelStatus;

    // Id phiếu treasury liên kết hủy (2 chiều giữa phiếu bị hủy và phiếu hủy)
    private Long cancelFromId;

    // Số chứng từ gốc bị hủy
    private String rootDocumentNumber;

    public static TreasuryPayment of (Long cid, String uid, TreasuryPaymentDTO request) {
        return TreasuryPayment.builder()
                .id(request.getId())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .createDate(Instant.now())
                .modifiedDate(Instant.now())
                .documentNumber(request.getDocumentNumber())
                .currencyId(request.getCurrencyId())
                .transactionAmount(request.getTransactionAmount())
                .description(request.getDescription())

                .state(request.getState())
                .type(request.getType())
                .transactionStage(request.getTransactionStage())
                .localAmount(request.getLocalAmount())
                .paymentAccountNumber(request.getPaymentAccountNumber())
                .senderName(request.getSenderName())
                .paymentBankName(request.getPaymentBankName())
                .receiveAccountNumber(request.getReceiveAccountNumber())
                .receiveBankName(request.getReceiveBankName())
                .receiverName(request.getReceiverName())
                .treasuryProfileId(request.getTreasuryProfileId())
                .referenceNumber(request.getReferenceNumber())
                .productTypeId(request.getProductTypeId())
                .cashflowTypeId(request.getCashflowTypeId())
                .paymentMethod(request.getPaymentMethod())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .treasuryType(request.getTreasuryType())
                .typeCreate(request.getTypeCreate())
                .referenceTransactionId(request.getReferenceTransactionId())
                .referenceTransaction(request.getReferenceTransaction())
                .customerId(request.getCustomerId())
                .vendorId(request.getVendorId())
                .cancelStatus(request.getCancelStatus())
                .cancelFromId(request.getCancelFromId())
                .rootDocumentNumber(request.getRootDocumentNumber())
                .build();
    }

    public static TreasuryPayment updateForm(Long cid, String uid, TreasuryPaymentDTO dto) {
        return TreasuryPayment.builder()
                .updateBy(uid)
                .modifiedDate(Instant.now())
                .status(dto.getStatus())

                .documentNumber(dto.getDocumentNumber())
                .currencyId(dto.getCurrencyId())
                .transactionAmount(dto.getTransactionAmount())
                .description(dto.getDescription())
                .state(dto.getState())

                .transactionStage(dto.getTransactionStage())
                .localAmount(dto.getLocalAmount())
                .paymentAccountNumber(dto.getPaymentAccountNumber())
                .senderName(dto.getSenderName())
                .paymentBankName(dto.getPaymentBankName())
                .receiveAccountNumber(dto.getReceiveAccountNumber())
                .receiveBankName(dto.getReceiveBankName())
                .receiverName(dto.getReceiverName())
                .treasuryProfileId(dto.getTreasuryProfileId())
                .referenceNumber(dto.getReferenceNumber())
                .productTypeId(dto.getProductTypeId())
                .cashflowTypeId(dto.getCashflowTypeId())
                .paymentMethod(dto.getPaymentMethod())
                .docDate(dto.getDocDate())
                .postingDate(dto.getPostingDate())
                .treasuryType(dto.getTreasuryType())
                .typeCreate(dto.getTypeCreate())
                .referenceTransactionId(dto.getReferenceTransactionId())
                .referenceTransaction(dto.getReferenceTransaction())
                .cancelStatus(dto.getCancelStatus())
                .cancelFromId(dto.getCancelFromId())
                .rootDocumentNumber(dto.getRootDocumentNumber())
                .build();
    }

    public static TreasuryPaymentDTO toDTO (TreasuryPayment entity) {
        return TreasuryPaymentDTO.builder()
                .id(entity.getId())
                .documentNumber(entity.getDocumentNumber())
                .currencyId(entity.getCurrencyId())
                .transactionAmount(entity.getTransactionAmount())
                .description(entity.getDescription())

                .state(entity.getState())
                .type(entity.getType())
                .localAmount(entity.getLocalAmount())
                .paymentAccountNumber(entity.getPaymentAccountNumber())
                .senderName(entity.getSenderName())
                .paymentBankName(entity.getPaymentBankName())
                .receiveAccountNumber(entity.getReceiveAccountNumber())
                .receiveBankName(entity.getReceiveBankName())
                .receiverName(entity.getReceiverName())
                .treasuryProfileId(entity.getTreasuryProfileId())
                .productTypeId(entity.getProductTypeId())
                .cashflowTypeId(entity.getCashflowTypeId())
                .paymentMethod(entity.getPaymentMethod())
                .docDate(entity.getDocDate())
                .postingDate(entity.getPostingDate())
                .treasuryType(entity.getTreasuryType())
                .typeCreate(entity.getTypeCreate())
                .referenceTransactionId(entity.getReferenceTransactionId())
                .referenceTransaction(entity.getReferenceTransaction())
                .transactionStage(entity.getTransactionStage())
                .vendorId(entity.getVendorId())
                .customerId(entity.getCustomerId())
                .cancelStatus(entity.getCancelStatus())
                .cancelFromId(entity.getCancelFromId())
                .rootDocumentNumber(entity.getRootDocumentNumber())
                .build();
    }

    public void updateFromDTO (Long cid, String uid, TreasuryPaymentDTO dto) {
        this.setUpdateBy(uid);
        this.setModifiedDate(Instant.now());
        this.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);

        this.setDocumentNumber(dto.getDocumentNumber());
        this.setCurrencyId(dto.getCurrencyId());
        this.setTransactionAmount(dto.getTransactionAmount());
        this.setDescription(dto.getDescription());
        this.setState(dto.getState());
        this.setTransactionStage(dto.getTransactionStage());

        this.setLocalAmount(dto.getLocalAmount());
        this.setPaymentAccountNumber(dto.getPaymentAccountNumber());
        this.setSenderName(dto.getSenderName());
        this.setPaymentBankName(dto.getPaymentBankName());
        this.setReceiveAccountNumber(dto.getReceiveAccountNumber());
        this.setReceiveBankName(dto.getReceiveBankName());
        this.setReceiverName(dto.getReceiverName());
        this.setTreasuryProfileId(dto.getTreasuryProfileId());
        this.setReferenceNumber(dto.getReferenceNumber());
        this.setProductTypeId(dto.getProductTypeId());
        this.setCashflowTypeId(dto.getCashflowTypeId());
        this.setPaymentMethod(dto.getPaymentMethod());
        this.setDocDate(dto.getDocDate());
        this.setPostingDate(dto.getPostingDate());
        this.setTreasuryType(dto.getTreasuryType());
        this.setTypeCreate(dto.getTypeCreate());
        this.setReferenceTransactionId(dto.getReferenceTransactionId());
        this.setReferenceTransaction(dto.getReferenceTransaction());
        this.setCustomerId(dto.getCustomerId());
        this.setVendorId(dto.getVendorId());
        if (dto.getCancelStatus() != null) {
            this.setCancelStatus(dto.getCancelStatus());
        }
        if (dto.getCancelFromId() != null) {
            this.setCancelFromId(dto.getCancelFromId());
        }
        if (dto.getRootDocumentNumber() != null) {
            this.setRootDocumentNumber(dto.getRootDocumentNumber());
        }
    }

    public static TreasuryPaymentDTO toTreasuryHeaderDTO(ApTransHeaderDTO request) {
        return TreasuryPaymentDTO.builder()
                .documentNumber(request.getDocumentNumber())
                .currencyId(request.getFromCurrencyId())
                .state(request.getState())
                .type(request.getType())
                .transactionStage(request.getTransStage())
                .appRoot("AP")
                .apDocType(request.getApDocType())
                .postingDate(request.getPostingDate())
                .build();
    }

    public static TreasuryPaymentDTO toTreasuryHeaderDTO(ArTransHeaderDTO request) {
        return TreasuryPaymentDTO.builder()
                .documentNumber(request.getDocumentNumber())
                .currencyId(request.getFromCurrencyId())
                .state(request.getState())
                .type(request.getType())
                .transactionStage(request.getTransStage())
                .apDocType(request.getArDocType())
                .postingDate(request.getPostingDate())
                .appRoot("AR")
                .build();
    }
}
