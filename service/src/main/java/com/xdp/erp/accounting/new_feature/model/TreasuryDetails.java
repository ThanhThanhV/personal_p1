package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.new_feature.dto.TreasuryDetailsDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.erp.accounting.utils.Constants;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_details")
@EqualsAndHashCode(callSuper = false)
public class TreasuryDetails extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    private Long treasuryHeaderId;  // id của treasury header
    private Long accountId;  // tài khoản
    private String description;  // mô tả
    private Integer recordType;  // loại bản ghi (1: nợ, 2: có)
    private BigDecimal transactionAmount;
    private BigDecimal localAmount;
    private BigDecimal baseAmount;
    private Long referenceItemId; // id tham chiếu đến bảng khác (nếu có)
    private Boolean isAuto;
    private Integer indexItem;
    private String exchangeRateType;  // loai ty gia
    private BigDecimal exchangeRate;  // ty gia
    private Boolean isTax; // Có phải dòng thuế hay không
    private Long taxId; // id loại thuế
    private Long treasuryTransactionId;
    // Trạng thái block dòng chi tiết: OPEN (1, mặc định) / CLOSE (0, bị chặn vì chứng từ chứa nó đang
    // có 1 chứng từ hủy khác trỏ tới
    private Integer blockStatus;

    public static TreasuryDetails of (Long cid, String uid, TreasuryDetailsDTO request) {
        return TreasuryDetails.builder()
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .createDate(Instant.now())
                .modifiedDate(Instant.now())
                .treasuryHeaderId(request.getTreasuryHeaderId())
                .treasuryTransactionId(request.getTreasuryTransactionId())
                .accountId(request.getAccountId())
                .description(request.getDescription())
                .recordType(request.getRecordType())
                .transactionAmount(request.getTransactionAmount())
                .localAmount(request.getLocalAmount())
                .isTax(request.getIsTax())
                .taxId(request.getTaxId())
                .baseAmount(request.getBaseAmount())
                .isAuto(request.getIsAuto())
                .indexItem(request.getIndexItem())
                .referenceItemId(request.getReferenceItemId())
                .exchangeRateType(request.getExchangeRateType())
                .exchangeRate(request.getExchangeRate())
                .blockStatus(Constants.BLOCK_STATUS_OPEN)
                .build();
    }

    public static TreasuryDetailsDTO toDTO(TreasuryDetails entity) {
        return TreasuryDetailsDTO.builder()
                .id(entity.getId())
                .treasuryHeaderId(entity.getTreasuryHeaderId())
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

    public static List<TreasuryDetailsDTO> toDTOList(List<TreasuryDetails> entities) {
        return entities.stream().map(TreasuryDetails::toDTO).toList();
    }

    public void updateFromDTO(Long cid, String uid, TreasuryDetailsDTO dto) {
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
