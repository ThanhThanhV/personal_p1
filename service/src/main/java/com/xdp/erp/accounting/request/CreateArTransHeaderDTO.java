package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateArTransHeaderDTO extends ArTransHeaderDTO {

    private List<ArTransDetailsDTO> items;

    private String invoiceNo;

    private String invoiceSign;

    private String invoiceFormat;

    private Long partnerIssueId;

    private Integer transChangeType;

    private Long rootDocumentId;

    private String url;
    private Instant invoiceDate;

    private Integer taxCategory;

}

