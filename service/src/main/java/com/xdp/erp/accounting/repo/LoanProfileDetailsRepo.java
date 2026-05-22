package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.LoanProfileDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LoanProfileDetailsRepo extends BaseRepo<LoanProfileDetails, Long> {
    List<LoanProfileDetails> findByLoanProfileHeaderIdAndStatus(Long loanProfileHeaderId, Integer status);
}
