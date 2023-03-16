package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.EREItemDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.EREObjectDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.*;
import java.math.BigDecimal;
import java.sql.Array;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table(name = "ere_item")
public class EREItem extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    private Long exchangeRateEvaluateId;

    private Long customerId;

    private Long accountId;

    private String accountCode;

    private Long transactionHeaderId;

    private String documentNumber;

    private Long documentTypeId;

    private BigDecimal baseAmount;

    private Long exchangeRateId;

    private BigDecimal documentExRate;

    private BigDecimal exRateEvaluate;

    public static EREItem of(Long cid, String uid, EREItemDTO request) {
        return EREItem.builder()

                .exchangeRateEvaluateId(request.getExchangeRateEvaluateId())
                .accountId(request.getAccountId())
                .accountCode(request.getAccountCode())
                .transactionHeaderId(request.getTransactionHeaderId())
                .documentNumber(request.getDocumentNumber())
                .documentTypeId(request.getDocumentTypeId())
                .baseAmount(request.getBaseAmount())
                .exchangeRateId(request.getExchangeRateId())
                .documentExRate(request.getDocumentExRate())
                .exRateEvaluate(request.getExRateEvaluate())

                .build();
    }

    public static EREItemDTO toDTO(EREItem request) {
        return EREItemDTO.builder()
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .id(request.getId())
                .status(request.getStatus())

                .exchangeRateEvaluateId(request.getExchangeRateEvaluateId())
                .accountId(request.getAccountId())
                .accountCode(request.getAccountCode())
                .transactionHeaderId(request.getTransactionHeaderId())
                .documentNumber(request.getDocumentNumber())
                .documentTypeId(request.getDocumentTypeId())
                .baseAmount(request.getBaseAmount())
                .exchangeRateId(request.getExchangeRateId())
                .documentExRate(request.getDocumentExRate())
                .exRateEvaluate(request.getExRateEvaluate())
                .customerId(request.getCustomerId())
                .build();
    }

    public static List<EREItemDTO> toDTOs(List<EREItem> request) {
        var result = new ArrayList<EREItemDTO>();

        for (EREItem ereItem : request) {

            result.add(ereItem.toDTO());
        }

        return result;

    }

    public EREItemDTO toDTO(){
        return toDTO(this);
    }
}

