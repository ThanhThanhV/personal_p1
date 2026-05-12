package com.xdp.erp.accounting.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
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
public class CreateApTransHeader extends ApTransHeaderDTO {
    private List<ApTransDetailDTO> items;
    private List<String> fieldErrors;
    private List<String> errorMessage;
    private String no;

    //add thong tin lien quan invoice
    private String invoiceNo;
    private String invoiceSign;
    private String url;
    private Instant invoiceDate;
    private String invoiceFormat;
    private Long partnerIssueId;
}

