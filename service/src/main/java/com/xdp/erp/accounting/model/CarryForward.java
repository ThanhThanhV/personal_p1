package com.xdp.erp.accounting.model;



import com.xdp.erp.accounting.request.CreateCarryForwardDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.CarryForwardDTO;
import com.xdp.erp.md.share.dto.TransactionHeaderDTO;
import com.xdp.erp.md.share.request.CreateTransactionHeader;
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
    private Long periodId;

    @Column
    private Integer carryForwardStage;

    @Column
    private Long sequence;
    @Column
    private BigDecimal exchangeRate;

    @Column
    private Long salePersonId;

    @Column
    private Long companyCodeId;

    @Column
    private Long transactionTypeId;



    public static CarryForwardDTO toDTO(CarryForward request){
        return CarryForwardDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .description(request.getDescription())
                .carryForwardNumber(request.getCarryForwardNumber())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .periodId(request.getPeriodId())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .exchangeRateId(request.getExchangeRateId())
                .carryForwardStage(request.getCarryForwardStage())
                .companyCodeId(request.getCompanyCodeId())
                .transactionTypeId(request.getTransactionTypeId())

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

                .description(request.getDescription())
                .carryForwardNumber(request.getCarryForwardNumber())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .periodId(request.getPeriodId())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .exchangeRateId(request.getExchangeRateId())
                .carryForwardStage(request.getCarryForwardStage())
                .companyCodeId(request.getCompanyCodeId())
                .transactionTypeId(request.getTransactionTypeId())

                .build();
    }

    ////    public static List<TransactionDTO> toTransactionDTOS(CreateTransactionRequest request){
////        List<TransactionDTO> dtos = new ArrayList<>();
////        for(TransactionItem item : request.getItems()){
////            dtos.add(TransactionDTO.builder()
////                    .id(request.getId())
////                    .status(request.getStatus())
////                    .transactionTypeId(request.getTransactionTypeId())
////                    .totalLocalAmount(item.getTotalLocalAmount())
////                    .totalOriginalAmount(item.getTotalOriginalAmount())
////                    .currencyId(request.getCurrencyId())
////                    .rate(request.getRate())
////                    .description(request.getDescription())
////                    .invoiceNumber(request.getInvoiceNumber())
////                    .recordType(item.getRecordType())
////                    .sequence(request.getSequence())
////                    .transactionDate(request.getTransactionDate())
////                    .periodId(request.getPeriodId())
////                    .projectId(request.getProjectId())
////                    .account(item.getAccount())
////                    .organizationId(request.getOrganizationId())
////                    .batchId(request.getBatchId())
////                    .postingType(request.getPostingType())
////                    .build());
////        }
////        return dtos;
////    }
//
    public static CarryForward of(Long cid, String uid, CarryForwardDTO request){
        return CarryForward.builder()

                .exchangeRateId(request.getExchangeRateId())
                .description(request.getDescription())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .periodId(request.getPeriodId())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .carryForwardStage(request.getCarryForwardStage())
                .salePersonId(request.getSalePersonId())
                .companyCodeId(request.getCompanyCodeId())
                .transactionTypeId(request.getTransactionTypeId())

                .build();

    }

    public CarryForwardDTO toDTO(){
        return toDTO(this);
    }
    public CreateCarryForwardDTO toCreateCarryForward(){
        return toCreateCarryForward(this);
    }
}


