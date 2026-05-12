package com.xdp.erp.accounting.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CreateArTransHeader extends ArTransHeaderDTO {
    private List<ArTransDetailsDTO> items;
    private List<String> fieldErrors;
    private List<String> errorMessage;
    private String no;

    //add thong tin lien quan invoice
    private String invoiceNo;

    private String invoiceSign;

    private String invoiceFormat;

    private String url;

    private Instant invoiceDate;

    private Long partnerIssueId;
}

