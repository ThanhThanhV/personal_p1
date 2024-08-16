package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.SaveViewFilter;
import com.xdp.lib.repo.BaseRepo;

import java.util.List;
import java.util.Optional;

public interface SaveViewFilterRepo extends BaseRepo<SaveViewFilter, Long> {

    Optional<SaveViewFilter> findByCompanyIdAndId(Long cid, Long id);
    List<SaveViewFilter> findAllByCompanyIdAndCreateByAndScreenTypeAndModuleId(Long cid , String uid , Integer screenType , Long moduleId);
}
