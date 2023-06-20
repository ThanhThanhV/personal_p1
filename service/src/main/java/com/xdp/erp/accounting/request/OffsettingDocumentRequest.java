package com.xdp.erp.accounting.request;

import lombok.Data;

import java.util.List;

@Data
public class OffsettingDocumentRequest {
    private Long transHeaderId;
    List<OffsettingAccountItemRequest> offsettingAccountItems;
}
