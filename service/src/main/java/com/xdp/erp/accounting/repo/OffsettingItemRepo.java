package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.OffsettingAccountHeader;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface OffsettingItemRepo extends JpaRepository<OffsettingAccountItem, Long> {
    @Query(value = "select oai from OffsettingAccountItem oai " +
            "where oai.companyId = :cid and oai.offsetHeaderId = :offsettingId and oai.status = :status")
    List<OffsettingAccountItem> findByOffsettingAccountId(Long cid, Long offsettingId, int status);
}
