package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDetailDTO;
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

    private Boolean isTax;

    private Long taxId;

    private Integer recordType;

    private BigDecimal localAmount;

    private BigDecimal transactionAmount;

    private Long accountId;

    private String description;

    public static TreasuryTransactionDetail of(Long cid,
                                               String uid,
                                               TreasuryTransactionDetailDTO dto,
                                               Long treasuryTransactionId) {
        return TreasuryTransactionDetail.builder()
                .treasuryTransactionId(treasuryTransactionId)
                .isTax(dto.getIsTax())
                .taxId(dto.getTaxId())
                .recordType(dto.getRecordType())
                .localAmount(dto.getLocalAmount())
                .transactionAmount(dto.getTransactionAmount())
                .accountId(dto.getAccountId())
                .description(dto.getDescription())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .build();
    }

    public static TreasuryTransactionDetailDTO toDTO(TreasuryTransactionDetail entity) {
        return TreasuryTransactionDetailDTO.builder()
                .id(entity.getId())
                .treasuryTransactionId(entity.getTreasuryTransactionId())
                .isTax(entity.getIsTax())
                .taxId(entity.getTaxId())
                .recordType(entity.getRecordType())
                .localAmount(entity.getLocalAmount())
                .transactionAmount(entity.getTransactionAmount())
                .accountId(entity.getAccountId())
                .description(entity.getDescription())
                .createBy(entity.getCreateBy())
                .createDate(entity.getCreateDate())
                .build();
    }

    public static List<TreasuryTransactionDetailDTO> toListDTO(List<TreasuryTransactionDetail> entities) {
        return entities.stream()
                .map(TreasuryTransactionDetail::toDTO)
                .toList();
    }

    public void updateFromDTO(Long cid, String uid, TreasuryTransactionDetailDTO dto) {
        // Create from manual
        this.setIsTax(dto.getIsTax());
        this.setTaxId(dto.getTaxId());
        this.setLocalAmount(dto.getLocalAmount());
        this.setTransactionAmount(dto.getTransactionAmount());
        this.setAccountId(dto.getAccountId());
        this.setDescription(dto.getDescription());
        this.setCompanyId(cid);
        this.setUpdateBy(uid);
    }

}
