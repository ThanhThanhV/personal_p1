package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.EREPostingDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table(name = "ere_posting")
public class EREPosting extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    private Long exchangeRateEvaluateId;

    private Long accountId;

    private Long fromCurrencyId;

    private Long partnerId;

    private Integer recordType;

    private BigDecimal transactionAmount;

    private BigDecimal localAmount;

    private Date docDate;

    private Date postingDate;

    private String description;

    private Long reEvaluateAccountId;

    private Integer link;

    private Integer isReverse;

    public static EREPosting of(Long cid, String uid, EREPostingDTO request) {
        return EREPosting.builder()
                .exchangeRateEvaluateId(request.getExchangeRateEvaluateId())
                .accountId(request.getAccountId())
                .fromCurrencyId(request.getFromCurrencyId())
                .partnerId(request.getPartnerId())
                .recordType(request.getRecordType())
                .transactionAmount(request.getTransactionAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .reEvaluateAccountId(request.getReEvaluateAccountId())
                .link(request.getLink())
                .isReverse(request.getIsReverse())
                .build();
    }

    public static EREPostingDTO toDTO(EREPosting request) {
        return EREPostingDTO.builder()
                .exchangeRateEvaluateId(request.getExchangeRateEvaluateId())
                .accountId(request.getAccountId())
                .fromCurrencyId(request.getFromCurrencyId())
                .partnerId(request.getPartnerId())
                .recordType(request.getRecordType())
                .transactionAmount(request.getTransactionAmount())
                .localAmount(request.getLocalAmount())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .description(request.getDescription())
                .reEvaluateAccountId(request.getReEvaluateAccountId())
                .link(request.getLink())
                .isReverse(request.getIsReverse())
                .build();
    }
//
    public static List<EREPostingDTO> toDTOs(List<EREPosting> request) {
        var result = new ArrayList<EREPostingDTO>();

        for (EREPosting erePosting : request) {
            result.add(erePosting.toDTO());
        }

        return result;

    }

    public EREPostingDTO toDTO(){
        return toDTO(this);
    }
}

