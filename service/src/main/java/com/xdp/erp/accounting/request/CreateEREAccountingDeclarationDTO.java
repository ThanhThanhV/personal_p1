package com.xdp.erp.accounting.request;
import com.xdp.erp.accounting.dto.EREAccountDTO;
import com.xdp.erp.accounting.dto.EREAccountingDeclarationDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateEREAccountingDeclarationDTO extends EREAccountingDeclarationDTO {

    private List<EREAccountDTO> EREAccountDTOList;

    public static CreateEREAccountingDeclarationDTO ofFromEREAccountingDeclarationDTO(EREAccountingDeclarationDTO request) {
        return CreateEREAccountingDeclarationDTO.builder()
                .id(request.getId())
                .accDeclarationCode(request.getAccDeclarationCode())
                .accDeclarationName(request.getAccDeclarationName())
                .coaId(request.getCoaId())
                .postingAccountId(request.getPostingAccountId())
                .reEvaluateAccountId(request.getReEvaluateAccountId())
                .exchangeRateTypeId(request.getExchangeRateTypeId())
                .description(request.getDescription())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .createDate(request.getCreateDate())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .build();
    }
}
