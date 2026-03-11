package com.xdp.erp.accounting.repo.custom;

import com.xdp.erp.accounting.model.*;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RunningImportRepo {
    List<GlTransHeader> insertOrUpdateGlTrans(Long cid, String uid, List<GlTransHeader> dtos);
    List<GlTransDetails> insertOrUpdateGlTransDetails(Long cid, String uid, List<GlTransDetails> dtos);
    List<CoElement> insertOrUpdateCoElement(Long cid, String uid, List<CoElement> dtos);
    List<CoElementDetail> insertOrUpdateCoElementDetail(Long cid, String uid, List<CoElementDetail> dtos);
    List<FaTransHeader> insertOrUpdateFaTrans(Long cid, String uid, List<FaTransHeader> dtos);
    List<FaTransDetails> insertOrUpdateFaTransDetails(Long cid, String uid, List<FaTransDetails> dtos);
    List<ArTransHeader> insertArTransHeader(Long cid, String uid, List<ArTransHeader> dtos);
    List<ArTransDetails> insertArTransDetails(Long cid, String uid, List<ArTransDetails> dtos);
    List<ApTransHeader> insertApTransHeader(Long cid, String uid, List<ApTransHeader> dtos);
    List<ApTransDetails> insertApTransDetails(Long cid, String uid, List<ApTransDetails> dtos);
    List<PrePayment> insertOrUpdatePrePayment(Long cid, String uid, List<PrePayment> dtos);
    List<PrePaymentSetting> insertOrUpdatePrePaymentSetting(Long cid, String uid, List<PrePaymentSetting> dtos);
    List<PrePaymentAllo> insertOrUpdatePrePaymentAllo(Long cid, String uid, List<PrePaymentAllo> dtos);
}