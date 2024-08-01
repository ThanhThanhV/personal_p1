package com.xdp.erp.accounting.model;


import com.xdp.erp.accounting.request.CreateCarryForwardDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.CarryForwardDTO;
import com.xdp.erp.md.share.dto.ExRateEvaluateDTO;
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
public class CarryForward extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long sobId;
    @Column
    private Long currencyId;
    @Column
    private String description;

    @Column(length = 10)
    private String carryForwardNumber;

    @Column
    private Date postingDate;

    @Column
    private Date docDate;

    @Column
    private Long fiscalYearId;

    @Column
    private Long periodId;

    @Column
    private Integer carryForwardStage;

    @Column
    private BigDecimal exchangeRate;

    @Column
    private Long salePersonId;

    @Column
    private Long transactionTypeId;

    @Column
    private Long documentTypeId;

    @Column
    private Long moduleId;

    @Column
    private String approvedBy;

    @Column
    private Date approvedDate;



    public static CarryForwardDTO toDTO(CarryForward request){
        return CarryForwardDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .sobId(request.getSobId())
                .currencyId(request.getCurrencyId())
                .description(request.getDescription())
                .carryForwardNumber(request.getCarryForwardNumber())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .carryForwardStage(request.getCarryForwardStage())
                .exchangeRate(request.getExchangeRate())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .moduleId(request.getModuleId())
                .periodId(request.periodId)
                .fiscalYearId(request.getFiscalYearId())

                .build();
    }

    public static CreateCarryForwardDTO toCreateCarryForward(CarryForward request){
        return CreateCarryForwardDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .sobId(request.getSobId())
                .currencyId(request.getCurrencyId())
                .description(request.getDescription())
                .carryForwardNumber(request.getCarryForwardNumber())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .carryForwardStage(request.getCarryForwardStage())
                .exchangeRate(request.getExchangeRate())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .moduleId(request.getModuleId())

                .build();
    }

    public static CarryForward of(Long cid, String uid, CarryForwardDTO request){
        return CarryForward.builder()

                .sobId(request.getSobId())
                .currencyId(request.getCurrencyId())
                .description(request.getDescription())
                .carryForwardNumber(request.getCarryForwardNumber())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .carryForwardStage(request.getCarryForwardStage())
                .currencyId(request.getCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .moduleId(request.getModuleId())
                .periodId(request.getPeriodId())
                .fiscalYearId(request.getFiscalYearId())
                .build();

    }

    public CarryForwardDTO toDTO(){
        return toDTO(this);
    }

    public CreateCarryForwardDTO toCreateCarryForward(){
        return toCreateCarryForward(this);
    }
}


