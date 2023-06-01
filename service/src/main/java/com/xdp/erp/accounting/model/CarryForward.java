package com.xdp.erp.accounting.model;


import com.xdp.erp.accounting.request.CreateCarryForwardDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.CarryForwardDTO;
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
public class CarryForward extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long sobId;
    @Column
    private Long exchangeRateId;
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
    private Long fromPeriodId;

    @Column
    private Long toPeriodId;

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



    public static CarryForwardDTO toDTO(CarryForward request){
        return CarryForwardDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .sobId(request.getSobId())
                .exchangeRateId(request.getExchangeRateId())
                .description(request.getDescription())
                .carryForwardNumber(request.getCarryForwardNumber())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .carryForwardStage(request.getCarryForwardStage())
                .exchangeRate(request.getExchangeRate())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .moduleId(request.getModuleId())
//                .toPeriodId(request.getToPeriodId())
//                .fromPeriodId(request.getFromPeriodId())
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
                .exchangeRateId(request.getExchangeRateId())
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
                .exchangeRateId(request.getExchangeRateId())
                .description(request.getDescription())
                .carryForwardNumber(request.getCarryForwardNumber())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .carryForwardStage(request.getCarryForwardStage())
                .exchangeRate(request.getExchangeRate())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .moduleId(request.getModuleId())
//                .toPeriodId(request.getToPeriodId())
//                .fromPeriodId(request.getFromPeriodId())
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


