package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class TreasuryPaymentDTO extends XDPBaseDTO {
    private Long id;
    // Loại sản phẩm tài chính
    private Long productTypeId;
    // Loại dòng tiền
    private Long cashflowTypeId;
    // so chung tu
    private String documentNumber;
    // Ngày chung tu
    private Instant docDate;
    // Ngày hạch toán
    private Instant postingDate;
    // Mo ta
    private String description;
    // Loại thu/chi   (thu:1/chi:2)
    private Integer treasuryType;
    // loai tien
    private Long currencyId;
    // Phương thức thanh toan
    private Long paymentMethod;
    // Stk chi
    private String paymentAccountNumber;
    // Ten nguoi gui
    private String senderName;
    // Ngan hang chi
    private String paymentBankName;
    // Stk nhan
    private String receiveAccountNumber;
    // Ngan hang nhan
    private String receiveBankName;
    // Ten nguoi nhan
    private String receiverName;

    private Long treasuryProfileId;
    private String referenceNumber;
    private Integer typeCreate;
    private Long referenceTransactionId; // id tham chieu den ap/ar/vay
    private String referenceTransaction; // giao dich tham chieu den ap/ar/vay

    private BigDecimal transactionAmount;  // so tien nguyen te

    private Integer transactionStage;

    private Long vendorId;
    private Long customerId;

    private String type;
    private String state;
    private String bill;
    private Integer billType;
    private Integer apDocType;
    private String appRoot;
    private String locale;
    private BigDecimal localAmount; // so tien quy doi\
    // Giao dich ngan hang lien ket (bidv_balance_transaction), chi co tac dung khi tao moi
    private Long bankTransactionId;
    private Integer cancelStatus;
    private Long cancelFromId;
    private String rootDocumentNumber;
    private Map<String, Object> workflowConfig;

    public void buildConfigWorkflow() {
        if (workflowConfig == null) {
            workflowConfig = new HashMap<>();
        }
        String key = getReferenceTransaction();
        workflowConfig.put("refApp", Constants.APP_NAME);
        workflowConfig.put("refId", getReferenceTransactionId());
        if(key != null) {
            switch (key) {
                case "AP":
                    workflowConfig.put("refType", Constants.CLASS_NAME.AP.v());
                    workflowConfig.put("refEntity", Constants.Entity.ap_trans_header.getValue());
                    break;
                case "AR":
                    workflowConfig.put("refType", Constants.CLASS_NAME.AR.v());
                    workflowConfig.put("refEntity", Constants.Entity.ar_trans_header.getValue());
                    break;
                case "GL":
                    workflowConfig.put("refType", Constants.CLASS_NAME.GL.v());
                    workflowConfig.put("refEntity", Constants.Entity.gl_trans_header.getValue());
                    break;
                case "TREASURY_HEADER":
                    workflowConfig.put("refType", Constants.CLASS_NAME.TREASURY_HEADER.v());
                    workflowConfig.put("refEntity", Constants.Entity.treasury_header.getValue());
                    break;
                default:
                    break;
            }
        }
    }
}
