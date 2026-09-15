package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.share.dto.GlTransDetailsDTO;
import com.xdp.erp.accounting.share.dto.GlTransDetailsSegmentDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;


import lombok.AllArgsConstructor;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class GlTransDetails extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long glTransHeaderId;

    @Column(name = "cashflow_type_id")
    private Long cashflowTypeId;

    @Column
    private Long accountId;

    @Column
    private Integer recordType;

    @Column
    private BigDecimal transactionAmount;

    @Column
    private BigDecimal localAmount;

    @Column
    private String description;

    @Column
    private Long referenceItemId;

    @Column
    private Long taxId;

    @Column
    private Long oldId;

    @Column
    private Boolean isTax;

    @Column
    private String orgCode;

    public static GlTransDetailsDTO toDTO(GlTransDetails request){
        return GlTransDetailsDTO.builder()
                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .glTransHeaderId(request.getGlTransHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .transactionAmount(request.getTransactionAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .referenceItemId(request.getReferenceItemId())
                .taxId(request.getTaxId())
                .isTax(request.getIsTax())
                .companyId(request.getCompanyId())
                .orgCode(request.getOrgCode())
                .build();
    }



    public static GlTransDetails of(Long cid, String uid, GlTransDetailsDTO request){
        GlTransDetails object = GlTransDetails.builder()
                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .glTransHeaderId(request.getGlTransHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .transactionAmount(request.getTransactionAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .referenceItemId(request.getReferenceItemId())
                .taxId(request.getTaxId())
                .isTax(request.getIsTax())
                .orgCode(request.getOrgCode())
                .build();

        object.setStatus(request.getStatus());
        return object;
    }

    public static GlTransDetailsDTO setSegment(GlTransDetails glTransDetails, CoElement coElement, List<GlTransDetailsSegmentDTO> coElementDetailDTOS) {
        return GlTransDetailsDTO.builder()
                .id(glTransDetails.getId())
                .cashflowTypeId(glTransDetails.getCashflowTypeId())
                .status(glTransDetails.getStatus())
                .createBy(glTransDetails.getCreateBy())
                .updateBy(glTransDetails.getUpdateBy())
                .createDate(glTransDetails.getCreateDate())
                .modifiedDate(glTransDetails.getModifiedDate())
                .companyId(glTransDetails.getCompanyId())
                .glTransHeaderId(glTransDetails.getGlTransHeaderId())
                .accountId(glTransDetails.getAccountId())
                .recordType(glTransDetails.getRecordType())
                .transactionAmount(glTransDetails.getTransactionAmount())
                .localAmount(glTransDetails.getLocalAmount())
                .description(glTransDetails.getDescription())
                .referenceItemId(glTransDetails.getReferenceItemId())
                .taxId(glTransDetails.getTaxId())
                .isTax(glTransDetails.getIsTax())
                .activityCenterId(coElement.getActivityCenterId())
                .controllingAreaId(coElement.getControllingAreaId())
                .secondaryCostElementId(coElement.getSecondaryCostElementId())
                .segments(coElementDetailDTOS)
//                .segment01(coElement.getSegment01())
//                .segment02(coElement.getSegment02())
//                .segment03(coElement.getSegment03())
//                .segment04(coElement.getSegment04())
//                .segment05(coElement.getSegment05())
//                .segment06(coElement.getSegment06())
//                .segment07(coElement.getSegment07())
//                .segment08(coElement.getSegment08())
//                .segment09(coElement.getSegment09())
//                .segment10(coElement.getSegment10())
                .build();
    }

    public GlTransDetailsDTO toDTO(){
        return toDTO(this);
    }
}

