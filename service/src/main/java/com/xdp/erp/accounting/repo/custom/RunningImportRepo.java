package com.xdp.erp.accounting.repo.custom;

import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.GlTransHeader;
import org.springframework.stereotype.Repository;

import java.sql.SQLException;
import java.util.List;

@Repository
public interface RunningImportRepo {
    List<GlTransHeader> insertOrUpdateGlTrans(Long cid, String uid, List<GlTransHeader> dtos);
    List<GlTransDetails> insertOrUpdateGlTransDetails(Long cid, String uid, List<GlTransDetails> dtos);
}