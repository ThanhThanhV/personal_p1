package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.EREPostingDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.*;
import org.springframework.data.annotation.LastModifiedDate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.time.Instant;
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
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    private Long exchangeRateEvaluateId;

    private Long accountId;

    private Long currencyId;

    private Integer recordType;

    private BigDecimal transactionAmount;

    private BigDecimal localAmount;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant docDate;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;

    private String description;

    private Long reEvaluateAccountId;

    private Integer link;

    private Integer isReverse;

    public static EREPosting of(Long cid, String uid, EREPostingDTO request) {
        return EREPosting.builder()
                .exchangeRateEvaluateId(request.getExchangeRateEvaluateId())
                .accountId(request.getAccountId())
                .currencyId(request.getCurrencyId())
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
                .currencyId(request.getCurrencyId())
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

