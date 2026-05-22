package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.LoanItemDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LoanItemDetailsRepo extends BaseRepo<LoanItemDetails, Long> {

    List<LoanItemDetails> findByLoanItemHeaderIdAndStatus(Long loanProfileHeaderId, Integer status);

}
