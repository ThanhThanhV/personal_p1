package com.xdp.bidv.repo;

import com.xdp.bidv.model.BidvBalanceTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BidvBalanceTransactionRepo
        extends JpaRepository<BidvBalanceTransaction, Long> {

    boolean existsByCompanyIdAndAccountNoAndRefNoAndSeq(
            Long companyId,
            String accountNo,
            String refNo,
            String seq
    );
}
