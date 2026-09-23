package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.CommonErrorLog;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

@Repository
public interface CommonErrorLogRepo extends BaseRepo<CommonErrorLog, Long> {

    CommonErrorLog findFirstByCompanyIdAndReferenceIdAndTypeOrderByCreateDateDesc(Long companyId,
                                                                                  Long referenceId,
                                                                                  String type);

    void deleteByCompanyIdAndReferenceIdAndType(Long companyId, Long referenceId, String type);
}
