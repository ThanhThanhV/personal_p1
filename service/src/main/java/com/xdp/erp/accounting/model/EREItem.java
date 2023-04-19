package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.EREItemDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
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

    private Long accountId;

    private Long partnerId;

    private String documentNumber;

    private Long documentTypeId;

    private BigDecimal transactionAmount;

    private Long exchangeRateId;

    private Long fromCurrencyId;

    private BigDecimal documentExRate;

    private BigDecimal exRateEvaluate;

    private BigDecimal diffExRate;

    private Long transactionHeaderId;

    private Long transactionItemId;

    public static EREItem of(Long cid, String uid, EREItemDTO request) {
        return EREItem.builder()

                .exchangeRateEvaluateId(request.getExchangeRateEvaluateId())
                .accountId(request.getAccountId())
                .partnerId(request.getPartnerId())
                .documentNumber(request.getDocumentNumber())
                .documentTypeId(request.getDocumentTypeId())
                .transactionAmount(request.getTransactionAmount())
                .exchangeRateId(request.getExchangeRateId())
                .fromCurrencyId(request.getFromCurrencyId())
                .documentExRate(request.getDocumentExRate())
                .exRateEvaluate(request.getExRateEvaluate())
                .diffExRate(request.getDiffExRate())
                .transactionHeaderId(request.getTransactionHeaderId())
                .transactionItemId(request.getTransactionItemId())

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
                .partnerId(request.getPartnerId())
                .documentNumber(request.getDocumentNumber())
                .documentTypeId(request.getDocumentTypeId())
                .transactionAmount(request.getTransactionAmount())
                .exchangeRateId(request.getExchangeRateId())
                .fromCurrencyId(request.getFromCurrencyId())
                .documentExRate(request.getDocumentExRate())
                .exRateEvaluate(request.getExRateEvaluate())
                .diffExRate(request.getDiffExRate())
                .transactionHeaderId(request.getTransactionHeaderId())
                .transactionItemId(request.getTransactionItemId())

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

