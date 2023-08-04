package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ImportLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImportLogRepo extends JpaRepository<ImportLog, Long> {

}
