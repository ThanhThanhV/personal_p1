package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.model.ERERate;
import com.xdp.erp.accounting.repo.ERERateRepo;
import com.xdp.erp.md.share.api.Context;
import com.xdp.erp.md.share.api.ErpMdShareApi;
import com.xdp.erp.md.share.base.XDPBaseService;
import com.xdp.erp.md.share.dto.ERERateDTO;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Log4j2
public class ERERateService extends XDPBaseService<ERERate, ERERateDTO, Long, ERERateRepo> {


    public ERERateService(ERERateRepo repository) {
        super(repository);
    }

    @Override
    protected String getCacheIdentity() {
        return ErpMdShareApi.CACHE_OBJECT_IDENTIFY;
    }

    @Override
    protected String getCacheDesc() {
        return "Cache for ERP MD";
    }

    @Override
    protected String getContext() {
        return Context.ExchangeRate;
    }


    /** create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/


}
