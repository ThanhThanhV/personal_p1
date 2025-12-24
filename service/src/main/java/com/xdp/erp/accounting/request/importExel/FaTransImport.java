package com.xdp.erp.accounting.request.importExel;

import com.xdp.erp.accounting.model.FaTransDetails;
import com.xdp.erp.accounting.model.FaTransHeader;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FaTransImport {
    private FaTransHeader faTransHeader;
    private List<FaTransDetails> faTransDetails;
}
