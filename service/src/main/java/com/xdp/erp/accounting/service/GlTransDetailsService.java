package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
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
public class GlTransDetailsService {
    private final GlTransDetailsRepo repo;

    private final CoElementRepo coElementRepo;

    public GlTransDetailsService(GlTransDetailsRepo repo, CoElementRepo coElementRepo) {
        this.repo = repo;
        this.coElementRepo = coElementRepo;
    }

    /** create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public GlTransDetailsDTO create(Long cid, String uid, GlTransDetailsDTO request) {
//        valid(cid, request);

        GlTransDetails obj = GlTransDetails.of(cid, uid, request);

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

    public GlTransDetailsDTO update(Long cid, String uid, Long id, GlTransDetailsDTO request) {
//        valid(cid, request);
        GlTransDetails obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new EntityNotFoundException(GlTransDetails.class, id));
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

    public GlTransDetailsDTO markDelete(Long cid, String uid, Long id) {
        GlTransDetails obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new EntityNotFoundException(GlTransDetails.class, id));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public GlTransDetailsDTO findByCompanyIdAndId(Long cid, Long id) {
        GlTransDetails obj = repo.findByCompanyIdAndId(cid, id).orElse(new GlTransDetails());
        return obj.toDTO();
    }

    public List<GlTransDetailsDTO> listByGlTransHeaderId(Long cid, Long transactionHeaderId) {

        List<GlTransDetails> items = repo.findAllByCompanyIdAndGlTransHeaderIdAndStatus(cid, transactionHeaderId, Constants.ENTITY_ACTIVE);

        var result = new ArrayList<GlTransDetailsDTO>();

        for (var item : items){

            var dto = new GlTransDetailsDTO();

            var co = coElementRepo.findByCompanyIdAndTransactionItemId(cid, item.getId()).orElse(new CoElement());

            if (!co.isNew()){
                dto = GlTransDetails.setSegment(item, co);
            } else {
                dto = item.toDTO();
            }

            result.add(dto);
        }

        return result;
    }

    public List<GlTransDetailsDTO> getAll(Long cid, Integer status) {

        List<GlTransDetails> items = repo.getAll(cid, status);

        var result = new ArrayList<GlTransDetailsDTO>();

        for (var item : items){
            result.add(item.toDTO());
        }

        return result;
    }

    public Long countByAccountId(Long id, Long accountId){
        Long count = repo.countByAccountId(id,accountId);
        return count;
    }


}
