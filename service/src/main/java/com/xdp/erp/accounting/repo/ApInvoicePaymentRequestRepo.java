package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ApInvoicePaymentRequest;
import com.xdp.lib.repo.BaseRepo;

import java.util.Collection;
import java.util.List;

public interface ApInvoicePaymentRequestRepo extends BaseRepo<ApInvoicePaymentRequest, Long> {

    List<ApInvoicePaymentRequest> findByCompanyIdAndItemIdInAndStatus(Long companyId, Collection<Long> itemIds, Integer status);

    List<ApInvoicePaymentRequest> findByCompanyIdAndPaymentRequestIdAndStatus(Long companyId, Long paymentRequestId, Integer status);

    List<ApInvoicePaymentRequest> findByCompanyIdAndPaymentRequestIdInAndStatus(Long companyId, Collection<Long> paymentRequestIds, Integer status);
}
