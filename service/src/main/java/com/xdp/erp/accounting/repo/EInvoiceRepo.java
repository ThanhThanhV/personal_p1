package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.EInvoice;
import com.xdp.erp.accounting.model.Invoice;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Optional;

public interface EInvoiceRepo extends BaseRepo<EInvoice, Long> {
    EInvoice findByCompanyIdAndId(long cid, Long id);
    EInvoice findByCompanyIdAndRefId(long cid, Long id);

    List<EInvoice> findByCompanyIdAndRefIdIn(Long cid, List<Long> ids);

    List<EInvoice> findByCompanyIdAndIdIn(Long cid, List<Long> ids);
}