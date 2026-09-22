package com.xdp.erp.accounting.repo;

import java.math.BigDecimal;

/** Projection cho {@link GlTransDetailsRepo#searchCostEntries} - xem javadoc query do. */
public interface GlCostEntryProjection {
    Long getGlTransHeaderId();

    Long getGlTransDetailId();

    String getDocumentNumber();

    Long getDocumentTypeId();

    String getDescription();

    String getAccountCode();

    BigDecimal getAmount();

    Integer getRecordType();
}
