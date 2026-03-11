package com.xdp.erp.accounting.request.importExel;

import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ArTransHeader;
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
public class ArTransImport {
    private ArTransHeader arTransHeader;
    private List<ArTransDetails> arTransDetails;
    private List<CoElement> savedCoElements;
    private List<CoElementDetail> savedCoElementDetails;
}
