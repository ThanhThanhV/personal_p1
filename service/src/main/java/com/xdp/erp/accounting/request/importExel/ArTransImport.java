package com.xdp.erp.accounting.request.importExel;

import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.ArTransHeader;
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
}
