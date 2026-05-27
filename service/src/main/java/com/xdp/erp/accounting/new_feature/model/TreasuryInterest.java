package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.new_feature.dto.TreasuryInterestDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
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
@Table(name = "treasury_interest")
@EqualsAndHashCode(callSuper = false)
public class TreasuryInterest extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    // FK hồ sơ vay
    private Long treasuryProfileId;

    // Ngày hiệu lực
    private Instant effectiveDate;

    // Loại lãi suất
    // FIXED / FLOATING / PENALTY
    private Long interestType;

    // Lãi suất
    private BigDecimal interestRate;

    // Phương pháp tính lãi
    // SIMPLE / REDUCING / COMPOUND
    private Long interestCalculationMethod;

    // Diễn giải
    private String description;

    // ACTIVE / INACTIVE
    private String state;

    public static TreasuryInterest of (Long cid, String uid, TreasuryInterestDTO request) {
        return TreasuryInterest.builder()
                .id(request.getId())
                .treasuryProfileId(request.getTreasuryProfileId())
                .effectiveDate(request.getEffectiveDate())
                .interestType(request.getInterestType())
                .interestRate(request.getInterestRate())
                .interestCalculationMethod(request.getInterestCalculationMethod())
                .description(request.getDescription())
                .state(request.getState())
                .createBy(uid)
                .companyId(cid)
                .build();
    }

    public static TreasuryInterestDTO toDTO (TreasuryInterest entity) {
        return TreasuryInterestDTO.builder()
                .id(entity.getId())
                .treasuryProfileId(entity.getTreasuryProfileId())
                .effectiveDate(entity.getEffectiveDate())
                .interestType(entity.getInterestType())
                .interestRate(entity.getInterestRate())
                .interestCalculationMethod(entity.getInterestCalculationMethod())
                .description(entity.getDescription())
                .state(entity.getState())
                .build();
    }

    public static List<TreasuryInterestDTO> toDTOList(List<TreasuryInterest> entities) {
        return entities.stream().map(TreasuryInterest::toDTO).toList();
    }

    public void updateFromDTO(Long cid, String uid, TreasuryInterestDTO dto) {
        this.setEffectiveDate(dto.getEffectiveDate());
        this.setInterestType(dto.getInterestType());
        this.setInterestRate(dto.getInterestRate());
        this.setInterestCalculationMethod(dto.getInterestCalculationMethod());
        this.setDescription(dto.getDescription());
        this.setState(dto.getState());
        this.setUpdateBy(uid);
        this.setModifiedDate(Instant.now());
    }
}
