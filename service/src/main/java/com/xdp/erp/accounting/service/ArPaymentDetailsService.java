package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ArPaymentDetailsDTO;
import com.xdp.erp.accounting.model.ArPaymentDetails;
import com.xdp.erp.accounting.repo.ArPaymentDetailsRepo;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
@Log4j2
public class ArPaymentDetailsService {
    private final ArPaymentDetailsRepo repo;

    public ArPaymentDetailsService(ArPaymentDetailsRepo repo) {
        this.repo = repo;
    }

    /** create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public ArPaymentDetailsDTO create(Long cid, String uid, ArPaymentDetailsDTO request) {
//        valid(cid, request);

        ArPaymentDetails obj = ArPaymentDetails.of(cid, uid, request);

        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);


        return obj.toDTO();
    }

    /** update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public ArPaymentDetailsDTO update(Long cid, String uid, Long id, ArPaymentDetailsDTO request) {
//        valid(cid, request);
        ArPaymentDetails obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new EntityNotFoundException(ArPaymentDetails.class, id));
        MapperUtils.copyWithoutAudit(request, obj);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);

        return obj.toDTO();
    }

    /** delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     * **/

    public ArPaymentDetailsDTO markDelete(Long cid, String uid, Long id) {
        ArPaymentDetails obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new EntityNotFoundException(ArPaymentDetails.class, id));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public ArPaymentDetailsDTO findByCompanyIdAndId(Long cid, Long id) {
        ArPaymentDetails obj = repo.findByCompanyIdAndId(cid, id).orElse(new ArPaymentDetails());
        return obj.toDTO();
    }

    public List<ArPaymentDetailsDTO> listByArPaymentHeaderId(Long cid, Long arPaymentHeaderId) {

        List<ArPaymentDetails> items = repo.findAllByCompanyIdAndArPaymentHeaderIdAndStatus(cid, arPaymentHeaderId, Constants.ENTITY_ACTIVE);

        var result = new ArrayList<ArPaymentDetailsDTO>();

        for (var item : items){
            var dto = ArPaymentDetails.toDTO(item);
            result.add(dto);
        }

        return result;
    }




}
