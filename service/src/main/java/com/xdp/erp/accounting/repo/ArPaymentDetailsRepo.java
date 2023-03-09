package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ArPaymentDetails;
import com.xdp.lib.repo.BaseRepo;

import java.util.List;
import java.util.Optional;

public interface ArPaymentDetailsRepo extends BaseRepo<ArPaymentDetails, Long> {

    Optional<ArPaymentDetails> findByCompanyIdAndId(long cid, Long id);

    List<ArPaymentDetails> findAllByCompanyIdAndArPaymentHeaderIdAndStatus(Long cid, Long arPaymentHeaderId, Integer status);

    List<ArPaymentDetails> findAllByCompanyIdAndArPaymentHeaderIdAndAccountIdInAndStatus(Long cid, Long arTransId, List<Long> arPaymentHeaderId, Integer status);


}