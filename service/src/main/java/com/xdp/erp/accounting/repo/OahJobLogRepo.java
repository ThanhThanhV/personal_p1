package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.OahJobLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OahJobLogRepo extends JpaRepository<OahJobLog, Long> {
}
