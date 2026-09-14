package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.new_feature.dto.TreasuryInterestDTO;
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
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant effectiveDate;

    // Loại lãi suất
    // FIXED / FLOATING / PENALTY
    private Long interestType;
    private String interestTypeCode;

    // Lãi suất
    private BigDecimal interestRate;

    // Lãi suất
    private BigDecimal overdueInterestRate;

    // Phương pháp tính lãi
    // SIMPLE / REDUCING / COMPOUND
    private Long interestCalculationMethod;
    private String calcMethodCode;

    // Diễn giải
    private String description;

    // ACTIVE / INACTIVE
    private String state;

    // Lãi suất tham chiếu (benchmark rate như SOFR, policy rate...)
    private BigDecimal referenceRate;

    // Biên độ cộng thêm vào lãi suất tham chiếu (spread/margin)
    private BigDecimal marginRate;

    // Hệ số nhân lãi phạt khi quá hạn
    private BigDecimal overdueMultiplier;

    // Quy ước đếm ngày tính lãi
    // VD: ACTUAL_360, ACTUAL_365, 30_360...
    private String dayCountConvention;

    // Cơ sở tính gốc để áp lãi
    // VD: OUTSTANDING_PRINCIPAL / ORIGINAL_PRINCIPAL...
    private String principalBasis;

    // Tần suất ghép lãi (compound)
    // VD: 1 = yearly, 12 = monthly, 4 = quarterly...
    private Integer compoundFrequency;

    public static TreasuryInterest of(Long cid, String uid, TreasuryInterestDTO request) {
        return TreasuryInterest.builder()
                .id(request.getId())
                .treasuryProfileId(request.getTreasuryProfileId())
                .effectiveDate(request.getEffectiveDate())
                .interestType(request.getInterestType())
                .interestRate(request.getInterestRate())
                .overdueInterestRate(request.getOverdueInterestRate())
                .interestCalculationMethod(request.getInterestCalculationMethod())
                .description(request.getDescription())
                .state(request.getState())
                .interestTypeCode(request.getInterestTypeCode())
                .calcMethodCode(request.getCalcMethodCode())

                // bổ sung
                .referenceRate(request.getReferenceRate())
                .marginRate(request.getMarginRate())
                .overdueMultiplier(request.getOverdueMultiplier())
                .dayCountConvention(request.getDayCountConvention())
                .principalBasis(request.getPrincipalBasis())
                .compoundFrequency(request.getCompoundFrequency())

                .createBy(uid)
                .companyId(cid)
                .build();
    }

    public static TreasuryInterestDTO toDTO(TreasuryInterest entity) {
        return TreasuryInterestDTO.builder()
                .id(entity.getId())
                .treasuryProfileId(entity.getTreasuryProfileId())
                .effectiveDate(entity.getEffectiveDate())
                .interestType(entity.getInterestType())
                .interestRate(entity.getInterestRate())
                .overdueInterestRate(entity.getOverdueInterestRate())
                .interestCalculationMethod(entity.getInterestCalculationMethod())
                .description(entity.getDescription())
                .state(entity.getState())
                .interestTypeCode(entity.getInterestTypeCode())
                .calcMethodCode(entity.getCalcMethodCode())

                // bổ sung
                .referenceRate(entity.getReferenceRate())
                .marginRate(entity.getMarginRate())
                .overdueMultiplier(entity.getOverdueMultiplier())
                .dayCountConvention(entity.getDayCountConvention())
                .principalBasis(entity.getPrincipalBasis())
                .compoundFrequency(entity.getCompoundFrequency())

                .createBy(entity.getCreateBy())
                .createDate(entity.getCreateDate())
                .build();
    }

    public void updateFromDTO(Long cid, String uid, TreasuryInterestDTO dto) {
        this.setEffectiveDate(dto.getEffectiveDate());
        this.setInterestType(dto.getInterestType());
        this.setInterestRate(dto.getInterestRate());
        this.setOverdueInterestRate(dto.getOverdueInterestRate());
        this.setInterestCalculationMethod(dto.getInterestCalculationMethod());
        this.setDescription(dto.getDescription());
        this.setState(dto.getState());
        this.setInterestTypeCode(dto.getInterestTypeCode());
        this.setCalcMethodCode(dto.getCalcMethodCode());

        // bổ sung
        this.setReferenceRate(dto.getReferenceRate());
        this.setMarginRate(dto.getMarginRate());
        this.setOverdueMultiplier(dto.getOverdueMultiplier());
        this.setDayCountConvention(dto.getDayCountConvention());
        this.setPrincipalBasis(dto.getPrincipalBasis());
        this.setCompoundFrequency(dto.getCompoundFrequency());

        this.setUpdateBy(uid);
        this.setModifiedDate(Instant.now());
    }

    public static List<TreasuryInterestDTO> toDTOList(List<TreasuryInterest> entities) {
        return entities.stream().map(TreasuryInterest::toDTO).toList();
    }
}
