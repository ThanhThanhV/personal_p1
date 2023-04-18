package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ContraHeaderDTO;
import com.xdp.erp.accounting.dto.InvoiceDTO;
import com.xdp.erp.accounting.request.CreateContraHeaderDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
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
public class ContraHeader extends XDPBasePersistModel<Long> {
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




    public static ContraHeader of( ContraHeaderDTO request){
        return ContraHeader.builder()

                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .documentNumber(request.getDocumentNumber())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .periodId(request.getPeriodId())
                .sobId(request.getSobId())
                .transactionStage(request.getTransactionStage())

                .build();

    }

    public static ContraHeaderDTO toDTO(ContraHeader request){
        return ContraHeaderDTO.builder()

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
                .docDate(request.getDocDate())
                .periodId(request.getPeriodId())
                .sobId(request.getSobId())
                .transactionStage(request.getTransactionStage())

                .build();
    }

    public static CreateContraHeaderDTO toCreateContraHeaderDTO(ContraHeader request){
        return CreateContraHeaderDTO.builder()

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
                .docDate(request.getDocDate())
                .periodId(request.getPeriodId())
                .sobId(request.getSobId())
                .transactionStage(request.getTransactionStage())

                .build();
    }

    public ContraHeaderDTO toDTO(){
        return toDTO(this);
    }
    public CreateContraHeaderDTO toCreateContraHeaderDTO(){
        return toCreateContraHeaderDTO(this);
    }

}

