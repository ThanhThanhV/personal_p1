package com.xdp.bidv.repo;

import com.xdp.bidv.model.BidvH2hInboundLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BidvH2hInboundLogRepo
        extends JpaRepository<BidvH2hInboundLog, Long> {
}