package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.repo.ApTransDetailsRepo;
import com.xdp.erp.accounting.repo.CoElementDetailRepo;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.md.share.dto.GlTransDetailsDTO;
import com.xdp.erp.md.share.dto.GlTransDetailsSegmentDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import java.util.ArrayList;
import java.util.List;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
public class ApTransDetailsService {

    private final ApTransDetailsRepo repo;

    private final CoElementRepo coElementRepo;

    private final CoElementDetailRepo coElementDetailRepo;

    public ApTransDetailsService(ApTransDetailsRepo repo, CoElementRepo coElementRepo, CoElementDetailRepo coElementDetailRepo) {
        this.repo = repo;
        this.coElementRepo = coElementRepo;
        this.coElementDetailRepo = coElementDetailRepo;
    }

    /** create
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/
    public ApTransDetailDTO create(Long cid, String uid, ApTransDetailDTO request) {
        ApTransDetails obj = ApTransDetails.of(cid, uid, request);

        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setCompanyId(cid);
        obj.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);


        return obj.toDTO();
    }

    /** update
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/
    public ApTransDetailDTO update(Long cid, String uid,  Long id,ApTransDetailDTO request) {
        ApTransDetails obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));
        MapperUtils.copyWithoutAudit(request, obj);
        obj.setCompanyId(cid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);

        return obj.toDTO();

    }

    /** delete
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/
    public ApTransDetails markDelete(Long cid, String uid, Long id) {
        ApTransDetails obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));
        obj.setUpdateBy(uid);
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj = repo.save(obj);

        return obj;
    }


    public List<ApTransDetailDTO> listByApTransHeaderId(Long cid, Long apTransHeaderId) {
        List<ApTransDetails> items = repo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apTransHeaderId, Constants.ENTITY_ACTIVE);
        var itemIds = new ArrayList<Long>();
        for (var item : items){
            itemIds.add(item.getId());
        }
        var listCoElements = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds);
        var result = new ArrayList<ApTransDetailDTO>();
        var dto = new ApTransDetailDTO();
        for (var item : items) {
            var coElement = listCoElements.stream().filter(x -> x.getTransactionItemId().equals(item.getId())).findFirst().orElse(new CoElement());
            List<CoElementDetail> coElementDetails = coElementDetailRepo.findByCompanyIdAndCoElementIdAndType(
                    cid, coElement.getId(), ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v()).orElse(new ArrayList<>());
            List<GlTransDetailsSegmentDTO> coElementDetailDTOS = coElementDetails.stream().map(CoElementDetail::toDTOTrans).toList();
            if (!coElement.isNew()) {
                dto = ApTransDetailDTO.setSegment(item, coElement, coElementDetailDTOS);
            } else {
                dto = item.toDTO();
            }
            result.add(dto);
        }
        return result;

    }

    public List<ApTransDetailDTO> getAll(Long cid, Integer status) {

        var result = new ArrayList<ApTransDetailDTO>();

        List<ApTransDetails> items = repo.getAll(cid, status);

        for (var item : items){
            result.add(item.toDTO());
        }

        return result;
    }

    public List<ApTransDetailDTO> listByClearingStatus(Long cid, Integer clearingStatus) {

        var result = new ArrayList<ApTransDetailDTO>();

        List<ApTransDetails> items = repo.listByClearingStatus(cid, clearingStatus);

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
