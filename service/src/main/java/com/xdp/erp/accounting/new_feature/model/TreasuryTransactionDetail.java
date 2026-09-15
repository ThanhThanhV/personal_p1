package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDetailDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_transaction_detail")
@EqualsAndHashCode(callSuper = false)
public class TreasuryTransactionDetail extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    private Long treasuryTransactionId;
    private Long accountId;
    private String description;
    private Integer recordType;
    private BigDecimal transactionAmount;
    private BigDecimal localAmount;
    private BigDecimal baseAmount;
    private Long referenceItemId; // id tham chiếu đến bảng khác (nếu có)
    private Boolean isAuto;
    private Integer indexItem;
    private String exchangeRateType;  // loai ty gia
    private BigDecimal exchangeRate;  // ty gia
    private Boolean isTax;
    private Long taxId;
    // Trạng thái block dòng chi tiết: OPEN (1, mặc định) / CLOSE (0, bị chặn vì giao dịch chứa nó đang
    // có 1 giao dịch hủy khác trỏ tới - xem Constants.BLOCK_STATUS_*). Mirror ApTransDetails/ArTransDetails#blockStatus.
    private Integer blockStatus;

    public static TreasuryTransactionDetail of(Long cid,
                                               String uid,
                                               TreasuryTransactionDetailDTO request,
                                               Long treasuryTransactionId) {
        return TreasuryTransactionDetail.builder()
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .createDate(Instant.now())
                .modifiedDate(Instant.now())
                .treasuryTransactionId(treasuryTransactionId)
                .accountId(request.getAccountId())
                .description(request.getDescription())
                .recordType(request.getRecordType())
                .transactionAmount(request.getTransactionAmount())
                .localAmount(request.getLocalAmount())
                .isTax(request.getIsTax())
                .taxId(request.getTaxId())
                .baseAmount(request.getBaseAmount() != null ? request.getBaseAmount() : request.getTransactionAmount())
                .isAuto(request.getIsAuto())
                .indexItem(request.getIndexItem())
                .referenceItemId(request.getReferenceItemId())
                .exchangeRateType(request.getExchangeRateType())
                .exchangeRate(request.getExchangeRate())
                .blockStatus(Constants.BLOCK_STATUS_OPEN)
                .build();
    }

    public static TreasuryTransactionDetailDTO toDTO(TreasuryTransactionDetail entity) {
        return TreasuryTransactionDetailDTO.builder()
                .id(entity.getId())
                .treasuryTransactionId(entity.getTreasuryTransactionId())
                .accountId(entity.getAccountId())
                .description(entity.getDescription())
                .recordType(entity.getRecordType())
                .transactionAmount(entity.getTransactionAmount())
                .localAmount(entity.getLocalAmount())
                .baseAmount(entity.getBaseAmount())
                .isAuto(entity.getIsAuto())
                .indexItem(entity.getIndexItem())
                .referenceItemId(entity.getReferenceItemId())
                .exchangeRateType(entity.getExchangeRateType())
                .exchangeRate(entity.getExchangeRate())
                .isTax(entity.getIsTax())
                .taxId(entity.getTaxId())
                .blockStatus(entity.getBlockStatus())
                .build();
    }

    public static List<TreasuryTransactionDetailDTO> toListDTO(List<TreasuryTransactionDetail> entities) {
        return entities.stream()
                .map(TreasuryTransactionDetail::toDTO)
                .toList();
    }

    public void updateFromDTO(Long cid, String uid, TreasuryTransactionDetailDTO dto) {
        this.setAccountId(dto.getAccountId());
        this.setDescription(dto.getDescription());
        this.setRecordType(dto.getRecordType());
        this.setTransactionAmount(dto.getTransactionAmount());
        this.setBaseAmount(dto.getBaseAmount());
        this.setLocalAmount(dto.getLocalAmount());
        this.setIsAuto(dto.getIsAuto());
        this.setIndexItem(dto.getIndexItem());
        this.setExchangeRateType(dto.getExchangeRateType());
        this.setExchangeRate(dto.getExchangeRate());
        this.setUpdateBy(uid);
        this.setModifiedDate(Instant.now());
        this.setIsTax(dto.getIsTax());
        this.setTaxId(dto.getTaxId());
    }

}
