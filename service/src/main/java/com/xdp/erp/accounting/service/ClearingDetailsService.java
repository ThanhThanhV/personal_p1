package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
import com.xdp.erp.accounting.dto.ClearingDetailsDTO;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.ClearingDetails;
import com.xdp.erp.accounting.model.TransactionItem;
import com.xdp.erp.accounting.repo.ClearingDetailsRepo;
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
public class ClearingDetailsService {
    private final ClearingDetailsRepo repo;

    public ClearingDetailsService(ClearingDetailsRepo repo) {
        this.repo = repo;
    }


    /** create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public ClearingDetailsDTO create(Long cid, String uid, ClearingDetailsDTO request) {
//        valid(cid, request);

        ClearingDetails obj = ClearingDetails.of(cid, uid, request);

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

    public ClearingDetailsDTO update(Long cid, String uid, Long id, ClearingDetailsDTO request) {
//        valid(cid, request);
        ClearingDetails obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new EntityNotFoundException(ClearingDetails.class, id));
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

    public ClearingDetailsDTO markDelete(Long cid, String uid, Long id) {
        ClearingDetails obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new EntityNotFoundException(TransactionItem.class, id));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public ClearingDetailsDTO findByCompanyIdAndId(Long cid, Long id) {
        ClearingDetails obj = repo.findByCompanyIdAndId(cid, id).orElse(new ClearingDetails());
        return obj.toDTO();
    }

    public List<ClearingDetailsDTO> listByClearingHeaderId(Long cid, Long arTransHeaderId) {

        List<ClearingDetails> items = repo.findAllByCompanyIdAndClearingHeaderIdAndStatus(cid, arTransHeaderId, Constants.ENTITY_ACTIVE);

        var result = new ArrayList<ClearingDetailsDTO>();

        for (var item : items) {

            var resultDetails = ClearingDetails.toDTO(item);

            result.add(resultDetails);
        }

        return result;
    }

    public List<ClearingDetailsDTO> getAll(Long cid, Integer status) {

        var result = new ArrayList<ClearingDetailsDTO>();

        List<ClearingDetails> items = repo.getAll(cid, status);

        for (var item : items){
            result.add(item.toDTO());
        }

        return result;
    }




}
