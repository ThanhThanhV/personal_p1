package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
import com.xdp.erp.accounting.dto.FaTransDetailsDTO;

import com.xdp.erp.accounting.new_feature.dto.TreasuryDetailsDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDetailDTO;
import com.xdp.erp.accounting.share.dto.GlTransDetailsDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.erp.accounting.share.dto.CoElementDTO;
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

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class CoElement extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long transactionItemId;

    @Column
    private Long transactionHeaderId;

    @Column
    private Long accountId;

    @Column
    private Integer recordType;

    @Column
    private BigDecimal originalAmount;

    @Column
    private BigDecimal localAmount;

    @Column
    private String description;
    
    private Long segment01;
    
    private Long segment02;
    
    private Long segment03;
    
    private Long segment04;
    
    private Long segment05;
    
    private Long segment06;
    
    private Long segment07;
    
    private Long segment08;
    
    private Long segment09;

    private Long segment10;
    private Long activityCenterId;
    private Long itemId;
    private Long controllingAreaId;
    private Long secondaryCostElementId;

    public static CoElement of(Long cid, String uid, CoElementDTO request){
        CoElement object = CoElement.builder()

                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .originalAmount(request.getOriginalAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .transactionItemId(request.getTransactionItemId())
                .transactionHeaderId(request.getTransactionHeaderId())
                .segment01(request.getSegment01())
                .segment02(request.getSegment02())
                .segment03(request.getSegment03())
                .segment04(request.getSegment04())
                .segment05(request.getSegment05())
                .segment06(request.getSegment06())
                .segment07(request.getSegment07())
                .segment08(request.getSegment08())
                .segment09(request.getSegment09())
                .segment10(request.getSegment10())
                .activityCenterId(request.getActivityCenterId())
                .controllingAreaId(request.getControllingAreaId())
                .secondaryCostElementId(request.getSecondaryCostElementId())
                .itemId(request.getItemId())
                .build();

        object.setStatus(request.getStatus());
        return object;
    }

    public static CoElementDTO toDTO(CoElement request){
        return CoElementDTO.builder()
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .id(request.getId())
                .status(request.getStatus())

                .transactionItemId(request.getTransactionItemId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .originalAmount(request.getOriginalAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .segment01(request.getSegment01())
                .segment02(request.getSegment02())
                .segment03(request.getSegment03())
                .segment04(request.getSegment04())
                .segment05(request.getSegment05())
                .segment06(request.getSegment06())
                .segment07(request.getSegment07())
                .segment08(request.getSegment08())
                .segment09(request.getSegment09())
                .segment10(request.getSegment10())
                .activityCenterId(request.getActivityCenterId())
                .controllingAreaId(request.getControllingAreaId())
                .secondaryCostElementId(request.getSecondaryCostElementId())
                .itemId(request.getItemId())
                .build();
    }

    public CoElementDTO toDTO(){
        return toDTO(this);
    }

    public static CoElementDTO toDTOFromTransDetailsDTO(Long cid, String uid, GlTransDetailsDTO item){
        return CoElementDTO.builder()

                .accountId(item.getAccountId())
                .activityCenterId(item.getActivityCenterId())
                .recordType(item.getRecordType())
                .originalAmount(item.getTransactionAmount())
                .localAmount(item.getLocalAmount())
                .description(item.getDescription())
                .segment01(item.getSegment01() == null ? 0l : item.getSegment01())
                .segment02(item.getSegment02() == null ? 0l : item.getSegment02())
                .segment03(item.getSegment03() == null ? 0l : item.getSegment03())
                .segment04(item.getSegment04() == null ? 0l : item.getSegment04())
                .segment05(item.getSegment05() == null ? 0l : item.getSegment05())
                .segment06(item.getSegment06() == null ? 0l : item.getSegment06())
                .segment07(item.getSegment07() == null ? 0l : item.getSegment07())
                .segment08(item.getSegment08() == null ? 0l : item.getSegment08())
                .segment09(item.getSegment09() == null ? 0l : item.getSegment09())
                .segment10(item.getSegment10() == null ? 0l : item.getSegment10())
                .controllingAreaId(item.getControllingAreaId())
                .secondaryCostElementId(item.getSecondaryCostElementId())
                .build();
    }

    public static CoElementDTO toDTOFromArDetailsDTO(Long cid, String uid, ArTransDetailsDTO item){
        return CoElementDTO.builder()

                .accountId(item.getAccountId())
                .recordType(item.getRecordType())
                .originalAmount(item.getBaseAmount())
                .localAmount(item.getLocalAmount())
                .description(item.getDescription())

                .segment01(item.getSegment01() == null ? 0l : item.getSegment01())
                .segment02(item.getSegment02() == null ? 0l : item.getSegment02())
                .segment03(item.getSegment03() == null ? 0l : item.getSegment03())
                .segment04(item.getSegment04() == null ? 0l : item.getSegment04())
                .segment05(item.getSegment05() == null ? 0l : item.getSegment05())
                .segment06(item.getSegment06() == null ? 0l : item.getSegment06())
                .segment07(item.getSegment07() == null ? 0l : item.getSegment07())
                .segment08(item.getSegment08() == null ? 0l : item.getSegment08())
                .segment09(item.getSegment09() == null ? 0l : item.getSegment09())
                .segment10(item.getSegment10() == null ? 0l : item.getSegment10())
                .activityCenterId(item.getActivityCenterId())
                .controllingAreaId(item.getControllingAreaId())
                .secondaryCostElementId(item.getSecondaryCostElementId())
                .build();
    }

    public static CoElementDTO toDTOFromApDetailsDTO(Long cid, String uid, ApTransDetailDTO item){
        return CoElementDTO.builder()

                .accountId(item.getAccountId())
                .recordType(item.getRecordType())
                .originalAmount(item.getBaseAmount())
                .localAmount(item.getLocalAmount())
                .description(item.getDescription())
                .activityCenterId(item.getActivityCenterId())
                .segment01(item.getSegment01() == null ? 0l : item.getSegment01())
                .segment02(item.getSegment02() == null ? 0l : item.getSegment02())
                .segment03(item.getSegment03() == null ? 0l : item.getSegment03())
                .segment04(item.getSegment04() == null ? 0l : item.getSegment04())
                .segment05(item.getSegment05() == null ? 0l : item.getSegment05())
                .segment06(item.getSegment06() == null ? 0l : item.getSegment06())
                .segment07(item.getSegment07() == null ? 0l : item.getSegment07())
                .segment08(item.getSegment08() == null ? 0l : item.getSegment08())
                .segment09(item.getSegment09() == null ? 0l : item.getSegment09())
                .segment10(item.getSegment10() == null ? 0l : item.getSegment10())
                .activityCenterId(item.getActivityCenterId())
                .controllingAreaId(item.getControllingAreaId())
                .secondaryCostElementId(item.getSecondaryCostElementId())
                .build();
    }

    public static CoElementDTO toDTOFromFaDetailsDTO(Long cid, String uid, FaTransDetailsDTO item){
        return CoElementDTO.builder()

                .accountId(item.getAccountId())
                .recordType(item.getRecordType())
                .originalAmount(item.getTransactionAmount())
                .localAmount(item.getLocalAmount())
                .description(item.getDescription())
                .activityCenterId(item.getActivityCenterId())
                .segment01(item.getSegment01() == null ? 0L : item.getSegment01())
                .segment02(item.getSegment02() == null ? 0L : item.getSegment02())
                .segment03(item.getSegment03() == null ? 0L : item.getSegment03())
                .segment04(item.getSegment04() == null ? 0L : item.getSegment04())
                .segment05(item.getSegment05() == null ? 0L : item.getSegment05())
                .segment06(item.getSegment06() == null ? 0L : item.getSegment06())
                .segment07(item.getSegment07() == null ? 0L : item.getSegment07())
                .segment08(item.getSegment08() == null ? 0L : item.getSegment08())
                .segment09(item.getSegment09() == null ? 0L : item.getSegment09())
                .segment10(item.getSegment10() == null ? 0L : item.getSegment10())
                .controllingAreaId(item.getControllingAreaId())
                .secondaryCostElementId(item.getSecondaryCostElementId())
                .build();
    }

    public static CoElementDTO toDTOFromTreasuryTransactionDetailsDTO(Long cid, String uid, TreasuryTransactionDetailDTO item){
        return CoElementDTO.builder()

                .accountId(item.getAccountId())
                .recordType(item.getRecordType())
                .originalAmount(item.getBaseAmount())
                .localAmount(item.getLocalAmount())
                .description(item.getDescription())

                .segment01(item.getSegment01() == null ? 0l : item.getSegment01())
                .segment02(item.getSegment02() == null ? 0l : item.getSegment02())
                .segment03(item.getSegment03() == null ? 0l : item.getSegment03())
                .segment04(item.getSegment04() == null ? 0l : item.getSegment04())
                .segment05(item.getSegment05() == null ? 0l : item.getSegment05())
                .segment06(item.getSegment06() == null ? 0l : item.getSegment06())
                .segment07(item.getSegment07() == null ? 0l : item.getSegment07())
                .segment08(item.getSegment08() == null ? 0l : item.getSegment08())
                .segment09(item.getSegment09() == null ? 0l : item.getSegment09())
                .segment10(item.getSegment10() == null ? 0l : item.getSegment10())
                .activityCenterId(item.getActivityCenterId())
                .controllingAreaId(item.getControllingAreaId())
                .secondaryCostElementId(item.getSecondaryCostElementId())
                .build();

    }

    public static CoElementDTO toDTOFromTreasuryTransactionDetailsDTO(Long cid, String uid, TreasuryDetailsDTO item){
        return CoElementDTO.builder()

                .accountId(item.getAccountId())
                .recordType(item.getRecordType())
                .originalAmount(item.getBaseAmount())
                .localAmount(item.getLocalAmount())
                .description(item.getDescription())

                .segment01(item.getSegment01() == null ? 0l : item.getSegment01())
                .segment02(item.getSegment02() == null ? 0l : item.getSegment02())
                .segment03(item.getSegment03() == null ? 0l : item.getSegment03())
                .segment04(item.getSegment04() == null ? 0l : item.getSegment04())
                .segment05(item.getSegment05() == null ? 0l : item.getSegment05())
                .segment06(item.getSegment06() == null ? 0l : item.getSegment06())
                .segment07(item.getSegment07() == null ? 0l : item.getSegment07())
                .segment08(item.getSegment08() == null ? 0l : item.getSegment08())
                .segment09(item.getSegment09() == null ? 0l : item.getSegment09())
                .segment10(item.getSegment10() == null ? 0l : item.getSegment10())
                .activityCenterId(item.getActivityCenterId())
                .controllingAreaId(item.getControllingAreaId())
                .secondaryCostElementId(item.getSecondaryCostElementId())
                .build();

    }
}

