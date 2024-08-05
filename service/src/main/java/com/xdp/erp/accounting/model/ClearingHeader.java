package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ClearingHeaderDTO;
import com.xdp.erp.accounting.request.CreateClearingHeaderDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ClearingHeader extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long transactionTypeId;
    @Column
    private Long documentTypeId;

    @Column
    private Long exchangeRateId;

    @Column
    private String documentNumber;

    @Column
    private Date postingDate;

    @Column
    private Integer postingType;

    @Column
    private Date docDate;

    @Column
    private Long periodId;

    @Column
    private Long sobId;

    @Column
    private Integer transactionStage;

    @Column
    private BigDecimal creditAmount;

    @Column
    private BigDecimal debitAmount;

    @Column
    private Long salePersonId;

    @Column
    private String printFormatNumber;




    public static ClearingHeader of( ClearingHeaderDTO request){
        return ClearingHeader.builder()

                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .documentNumber(request.getDocumentNumber())
                .postingDate(request.getPostingDate())
                .postingType(request.getPostingType())
                .docDate(request.getDocDate())
                .periodId(request.getPeriodId())
                .sobId(request.getSobId())
                .transactionStage(request.getTransactionStage())
                .printFormatNumber(request.getPrintFormatNumber())

                .build();

    }

    public static ClearingHeaderDTO toDTO(ClearingHeader request){
        return ClearingHeaderDTO.builder()

                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .documentNumber(request.getDocumentNumber())
                .postingDate(request.getPostingDate())
                .postingType(request.getPostingType())
                .docDate(request.getDocDate())
                .periodId(request.getPeriodId())
                .sobId(request.getSobId())
                .transactionStage(request.getTransactionStage())
                .printFormatNumber(request.getPrintFormatNumber())

                .build();
    }

    public static CreateClearingHeaderDTO toCreateClearingHeaderDTO(ClearingHeader request){
        return CreateClearingHeaderDTO.builder()

                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .documentNumber(request.getDocumentNumber())
                .postingDate(request.getPostingDate())
                .postingType(request.getPostingType())
                .docDate(request.getDocDate())
                .periodId(request.getPeriodId())
                .sobId(request.getSobId())
                .transactionStage(request.getTransactionStage())
                .printFormatNumber(request.getPrintFormatNumber())

                .build();
    }

    public ClearingHeaderDTO toDTO(){
        return toDTO(this);
    }
    public CreateClearingHeaderDTO toCreateClearingHeaderDTO(){
        return toCreateClearingHeaderDTO(this);
    }

}

