package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.dto.ArPaymentDetailsDTO;
import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.CoElementDTO;
import com.xdp.erp.md.share.dto.TransactionItemDTO;
import com.xdp.erp.md.share.request.CreateTransactionRequest;
import com.xdp.erp.md.share.request.TransactionItem;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.math.BigDecimal;
import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class CoElement extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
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
    
    private Long segment01 = 0l;
    
    private Long segment02 = 0l;
    
    private Long segment03 = 0l;
    
    private Long segment04 = 0l;
    
    private Long segment05 = 0l;
    
    private Long segment06 = 0l;
    
    private Long segment07 = 0l;
    
    private Long segment08 = 0l;
    
    private Long segment09 = 0l;
    
    private Long segment10 = 0l;



    public static CoElement of(Long cid, String uid, CoElementDTO request){
        CoElement object = CoElement.builder()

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
                .build();
    }

    public CoElementDTO toDTO(){
        return toDTO(this);
    }

    public static CoElementDTO toDTOFromTransactionItem(Long cid, String uid, TransactionItemDTO item){
        return CoElementDTO.builder()

                .accountId(item.getAccountId())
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
                .build();
    }

    public static CoElementDTO toDTOFromArPaymentDetailsDTO(Long cid, String uid, ArPaymentDetailsDTO item){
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
                .build();
    }

    public static CoElementDTO toDTOFromApDetailsDTO(Long cid, String uid, ApTransDetailDTO item){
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
                .build();
    }
}

