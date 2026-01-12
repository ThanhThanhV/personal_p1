package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.erp.accounting.repo.ArTransDetailsRepo;
import com.xdp.erp.accounting.repo.CoElementDetailRepo;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.md.share.dto.GlTransDetailsSegmentDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
public class ArTransDetailsService {
    private final ArTransDetailsRepo repo;

    private final CoElementRepo coElementRepo;

    private final CoElementDetailRepo coElementDetailRepo;

    public ArTransDetailsService(ArTransDetailsRepo repo, CoElementRepo coElementRepo, CoElementDetailRepo coElementDetailRepo) {
        this.repo = repo;
        this.coElementRepo = coElementRepo;
        this.coElementDetailRepo = coElementDetailRepo;
    }

    /** create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public ArTransDetailsDTO create(Long cid, String uid, ArTransDetailsDTO request) {
//        valid(cid, request);

        ArTransDetails obj = ArTransDetails.of(cid, uid, request);

        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);


        return obj.toDTO();
    }

    /** update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public ArTransDetailsDTO update(Long cid, String uid, Long id, ArTransDetailsDTO request) {
//        valid(cid, request);
        ArTransDetails obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));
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

    public ArTransDetailsDTO markDelete(Long cid, String uid, Long id) {
        ArTransDetails obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public ArTransDetailsDTO findByCompanyIdAndId(Long cid, Long id) {
        ArTransDetails obj = repo.findByCompanyIdAndId(cid, id).orElse(new ArTransDetails());
        return obj.toDTO();
    }

    public List<ArTransDetailsDTO> listByArTransHeaderId(Long cid, Long arTransHeaderId) {
        List<ArTransDetails> items = repo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransHeaderId, Constants.ENTITY_ACTIVE);
        var itemIds = new ArrayList<Long>();
        for (var item : items){
            itemIds.add(item.getId());
        }
        var listCoElements = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds);
        var result = new ArrayList<ArTransDetailsDTO>();
        var dto = new ArTransDetailsDTO();
        for (var item : items) {
            var coElement = listCoElements.stream().filter(x -> x.getTransactionItemId().equals(item.getId())).findFirst().orElse(new CoElement());
            List<CoElementDetail> coElementDetails = coElementDetailRepo.findByCompanyIdAndCoElementIdAndType(
                    cid, coElement.getId(), ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v()).orElse(new ArrayList<>());
            List<GlTransDetailsSegmentDTO> coElementDetailDTOS = coElementDetails.stream().map(CoElementDetail::toDTOTrans).toList();
            if (!coElement.isNew()) {
                dto = ArTransDetailsDTO.setSegment(item, coElement, coElementDetailDTOS);
            } else {
                dto = item.toDTO();
            }
            result.add(dto);
        }
        return result;
    }

    public List<ArTransDetailsDTO> getAll(Long cid, Integer status) {

        var result = new ArrayList<ArTransDetailsDTO>();

        List<ArTransDetails> items = repo.getAll(cid, status);

        for (var item : items){
            result.add(item.toDTO());
        }

        return result;
    }

    public List<ArTransDetailsDTO> listByClearingStatus(Long cid, Integer clearingStatus) {

        var result = new ArrayList<ArTransDetailsDTO>();

        List<ArTransDetails> items = repo.listByClearingStatus(cid, clearingStatus);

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
