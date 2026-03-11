package com.xdp.erp.accounting.request.importExel;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.CoElementDetail;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApTransImport {
    private ApTransHeader apTransHeader;
    private List<ApTransDetails> apTransDetails;
    private List<CoElement> savedCoElements;
    private List<CoElementDetail> savedCoElementDetails;
}
