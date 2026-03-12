package com.xdp.erp.accounting.request.importExel;

import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.GlTransHeader;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GlTransImport {
    private GlTransHeader glTransHeader;
    private List<GlTransDetails> glTransDetails;
    private List<CoElement> savedCoElements;
    private List<CoElementDetail> savedCoElementDetails;
}
