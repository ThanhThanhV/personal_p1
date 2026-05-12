package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.oldMd.ERERateDTO;
import com.xdp.erp.accounting.model.ERERate;
import com.xdp.erp.accounting.repo.ERERateRepo;
import com.xdp.erp.accounting.share.api.Context;
import com.xdp.erp.accounting.share.api.ErpMdShareApi;
import com.xdp.erp.accounting.share.dto.XDPBaseService;
import com.xdp.md.sdk.dto.erp.*;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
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
}

