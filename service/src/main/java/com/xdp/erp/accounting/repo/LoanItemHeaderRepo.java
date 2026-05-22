package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.filter.LoanItemHeaderFilter;
import com.xdp.erp.accounting.model.LoanItemHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Map;

@Repository
public interface LoanItemHeaderRepo extends BaseRepo<LoanItemHeader, Long> {

    Page<Map<String, Object>> search(@Param("filter") LoanItemHeaderFilter filter, Pageable pageable);

}
