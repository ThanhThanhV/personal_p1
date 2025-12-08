package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.FaTransDetailsDTO;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.FaTransDetails;
import com.xdp.erp.accounting.model.FaTransHeader;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.repo.FaTransDetailsRepo;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional

public class FaTransDetailsService {

    private final FaTransDetailsRepo repo;

    private final CoElementRepo coElementRepo;

    public FaTransDetailsService(FaTransDetailsRepo repo, CoElementRepo coElementRepo) {
        this.repo = repo;
        this.coElementRepo = coElementRepo;
    }

    /** create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public FaTransDetailsDTO create(Long cid, String uid, FaTransDetailsDTO request) {
//        valid(cid, request);

        FaTransDetails obj = FaTransDetails.of(cid, uid, request);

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

    public FaTransDetailsDTO update(Long cid, String uid, Long id, FaTransDetailsDTO request) {
//        valid(cid, request);
        FaTransDetails obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));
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

    public FaTransDetailsDTO markDelete(Long cid, String uid, Long id) {
        FaTransDetails obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public FaTransDetailsDTO findByCompanyIdAndId(Long cid, Long id) {
        FaTransDetails obj = repo.findByCompanyIdAndId(cid, id).orElse(new FaTransDetails());
        return obj.toDTO();
    }

    public List<FaTransDetailsDTO> listByFaTransHeaderId(Long cid, Long faTransHeaderId) {

        List<FaTransDetails> items = repo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(cid, faTransHeaderId, Constants.ENTITY_ACTIVE);
        items = items.stream().sorted((o1, o2) -> o1.getIndexItem().compareTo(o2.getIndexItem())).collect(Collectors.toList());

        var itemIds = new ArrayList<Long>();

        for (var item : items){
            itemIds.add(item.getId());
        }

        var listCoElements = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds);

        var result = new ArrayList<FaTransDetailsDTO>();

        for (var item : items) {

            var coElement = listCoElements.stream().filter(x -> x.getTransactionItemId().equals(item.getId())).findFirst().orElse(new CoElement());

            var resultDetails = FaTransDetailsDTO.setSegment(item, coElement);

            result.add(resultDetails);
        }

        return result;
    }

    public List<FaTransDetailsDTO> getAll(Long cid, Integer status) {
        Map<Long, FaTransDetailsDTO> groupedMap = new HashMap<>();

        List<FaTransDetails> items = repo.getAll(cid, status);

        for (var item : items) {
            FaTransDetailsDTO dto = item.toDTO();
            groupedMap.merge(
                    dto.getAssetId(),
                    dto,
                    (existing, newDto) -> {
                        BigDecimal existingAmount = existing.getLocalAmount() != null ? existing.getLocalAmount() : BigDecimal.ZERO;
                        BigDecimal newAmount = newDto.getLocalAmount() != null ? newDto.getLocalAmount() : BigDecimal.ZERO;
                        existing.setLocalAmount(existingAmount.add(newAmount));
                        return existing;
                    }
            );
        }

        return new ArrayList<>(groupedMap.values());
    }
}
