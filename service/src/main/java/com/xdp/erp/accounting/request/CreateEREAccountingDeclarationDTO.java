package com.xdp.erp.accounting.request;
import com.xdp.erp.accounting.dto.EREAccountDTO;
import com.xdp.erp.accounting.dto.EREAccountingDeclarationDTO;
import com.xdp.erp.md.share.request.CreateExRateEvaluate;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateEREAccountingDeclarationDTO {
    private Long id;

    private String accDeclarationCode;

    private String accDeclarationName;

    private Long coaId;

    private Long postingAccountId;

    private Long exchangeRateTypeId;

    private String description;

    private List<EREAccountDTO> EREAccountDTOList;

    public static CreateEREAccountingDeclarationDTO ofFromEREAccountingDeclarationDTO( EREAccountingDeclarationDTO request) {
        return CreateEREAccountingDeclarationDTO.builder()
                .id(request.getId())
                .accDeclarationCode(request.getAccDeclarationCode())
                .accDeclarationName(request.getAccDeclarationName())
                .coaId(request.getCoaId())
                .postingAccountId(request.getPostingAccountId())
                .exchangeRateTypeId(request.getExchangeRateTypeId())
                .description(request.getDescription())

                .build();
    }
}
