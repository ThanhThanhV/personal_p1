package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ApInvoicePaymentRequest;
import com.xdp.lib.repo.BaseRepo;

import java.util.Collection;
import java.util.List;

public interface ApInvoicePaymentRequestRepo extends BaseRepo<ApInvoicePaymentRequest, Long> {

    List<ApInvoicePaymentRequest> findByCompanyIdAndItemIdInAndStatus(Long companyId, Collection<Long> itemIds, Integer status);

    /** Liên kết đề nghị theo hoá đơn (mọi dòng của hoá đơn) - thanh toán theo hoá đơn. */
    List<ApInvoicePaymentRequest> findByCompanyIdAndApHeaderIdInAndStatus(Long companyId, Collection<Long> apHeaderIds, Integer status);

    List<ApInvoicePaymentRequest> findByCompanyIdAndPaymentRequestIdAndStatus(Long companyId, Long paymentRequestId, Integer status);

    List<ApInvoicePaymentRequest> findByCompanyIdAndPaymentRequestIdInAndStatus(Long companyId, Collection<Long> paymentRequestIds, Integer status);
}
