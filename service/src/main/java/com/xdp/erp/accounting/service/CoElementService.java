package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.erp.accounting.repo.CoElementDetailRepo;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.md.share.dto.CoElementDTO;
import com.xdp.erp.md.share.dto.CoElementDetailDTO;
import com.xdp.erp.md.share.dto.SegmentDTO;
import com.xdp.erp.md.share.dto.SegmentValueDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
public class CoElementService {

    private final CoElementRepo repo;
    private final CoElementDetailRepo detailRepo;
    private final ErpMdModuleService mdModuleService;

    public CoElementService(CoElementRepo repo, CoElementDetailRepo detailRepo, ErpMdModuleService mdModuleService) {
        this.repo = repo;
        this.detailRepo = detailRepo;
        this.mdModuleService = mdModuleService;
    }


    /** common validate **/
//    public void valid(Long cid, CoElementDTO request){
//        if(request.getTransactionTypeId() == null || request.getTransactionTypeId() == 0l){
//            throw new BusinessException("invalid-transaction-type");
//        }
//        if(request.getTotalLocalAmount() == null){
//            throw new BusinessException("invalid-module-id");
//        }
//        if(request.getTotalOriginalAmount() == null){
//            throw new BusinessException("invalid-total-origin-amount");
//        }
//        if(request.getCurrencyId() == null || request.getCurrencyId() == 0l){
//            throw new BusinessException("invalid-currency");
//        }
////        if(request.getRateId() == null || request.getRateId() == 0l){
////            throw new BusinessException("invalid-rate");
////        }
//        if(StringUtils.isEmpty(request.getInvoiceNumber())){
//            throw new BusinessException("invalid-invoice");
//        }
//        if(request.getRecordType() == null){
//            throw new BusinessException("invalid-record-type");
//        }
//        if(request.getSequence() == null || request.getSequence() == 0l){
//            throw new BusinessException("invalid-sequence");
//        }
//        if (request.getTransactionDate() == null){
//            throw new BusinessException("invalid-transaction-date");
//        }
//        if (request.getPeriodId() == null || request.getPeriodId() == 0l){
//            throw new BusinessException("invalid-period");
//        }
//        if (StringUtils.isEmpty(request.getAccount())){
//            throw new BusinessException("invalid-account");
//        }
//        if (request.getOrganizationId() == null || request.getOrganizationId() == 0l){
//            throw new BusinessException("invalid-organization");
//        }
//
//        AccountModel account = categoryComponent.getAccountById(cid, request.getAccount());
//        if(account == null){
//            throw new BusinessException("account-not-found");
//        }
//        if(!CompareUtil.compare(account.getOrganizationId(), request.getOrganizationId())){
//            throw new BusinessException("account-not-match-organization");
//        }
//        //valid segment value
//        if(CompareUtil.compare(account.getAccountType(), Constants.ACCOUNT_TYPE_REVENUE_COST)){
//            Map<Integer, List<SegmentValueModel>> segmentGroup = categoryComponent.getMapSegmentValueByOrder(cid);
//            segmentGroup.keySet().stream().forEach(k -> {
//                String methodName = "getSegment" + Utils.pad(k.toString(), 2);
//                try {
//                    Method method = request.getClass().getMethod(methodName);
//                    Long segmentValueId = (Long) method.invoke(request);
//                    segmentGroup.get(k).parallelStream().filter(f ->
//                            CompareUtil.compare(segmentValueId, f.getId())
//                    ).findFirst().orElseThrow(() -> new BusinessException("segment-value-not-match"));
//                } catch (NoSuchMethodException e) {
//                    e.printStackTrace();
//                } catch (InvocationTargetException e) {
//                    e.printStackTrace();
//                } catch (IllegalAccessException e) {
//                    e.printStackTrace();
//                }
//            });
//        }
//        //valid period & fiscalyear
//        PeriodModel period = categoryComponent.getPeriodById(cid, request.getPeriodId());
//        if(period == null){
//            throw new BusinessException("period-not-found");
//        }
//        List<Closure> closure = closureRepo.getClosed(cid, request.getPeriodId(), request.getTransactionTypeId());
//        if(closure != null && !closure.isEmpty()){
//            throw new BusinessException("period-is-closed-with-module");
//        }
//    }
    /** create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public CoElementDTO create(Long cid, String uid, CoElementDTO request) {
//        valid(cid, request);
//        Optional exists = repo.checkExists(cid, request.getCurrencyId(), Constants.NOT_DELETED);
//        if(exists.isPresent()){
//            throw new BusinessException("duplicate-data-with-this-and-code");
//        }

        CoElement obj = CoElement.of(cid,uid, request);

        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(Constants.ENTITY_ACTIVE);
        obj = repo.save(obj);
        return obj.toDTO();
    }

    /** update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public CoElementDTO update(Long cid, String uid, Long id, CoElementDTO request) {
//        valid(cid, request);
        CoElement obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));


        MapperUtils.copyWithoutAudit(request, obj);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_INACTIVE : request.getStatus());
        obj = repo.save(obj);

//        try{
//            repo.checkExists(cid, request.getCurrencyId(), Constants.NOT_DELETED);
//        }catch (IncorrectResultSizeDataAccessException ex){
//            throw new BusinessException("duplicate-data-with-this-type-and-code");
//        }
        return obj.toDTO();
    }

    /** delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     * **/

    public CoElementDTO markDelete(Long cid, String uid, Long id) {
        CoElement obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    /** search Account
     * cid : id of company update
     * search: String searchText
     * **/
//    public Page<Map<String, Object>> search(Long cid, Pageable pageable) {
//        return repo.search(cid, pageable);
//    }

    /** list all Account
     * cid : id of company get
     * **/
//    public List<Map<String, Object>> list(Long cid) {
//        return repo.listByCompanyIdAndStatus(cid, Constants.NOT_DELETED);
//    }

    /** find Account by id
     * cid : id of company update
     * search: String searchText
     * **/
    public CoElement findByCompanyIdAndId(Long cid, Long id) {
        CoElement obj = repo.findByCompanyIdAndId(cid, id).orElse(new CoElement());
        return obj;
    }

    public List<CoElementDTO> getAll(Long cid, Integer status){

        var result = new ArrayList<CoElementDTO>();

        List<CoElement> list = repo.findByCompanyIdAndStatus(cid, status);

       for (var item : list){
              result.add(item.toDTO());
        }

        return result;

    }

    public CoElementDTO findByTransactionItemId(Long cid, Long id) {
        CoElement coElement = repo.findByCompanyIdAndTransactionItemId(cid, id).orElse(new CoElement());
        if (coElement.isNew()) {
            return new CoElementDTO();
        }
        CoElementDTO coElementDTO = coElement.toDTO();
        List<CoElementDetail> coElementDetails = detailRepo.findByCompanyIdAndCoElementIdAndType(cid, coElement.getId(), ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v()).orElse(new ArrayList<>());
        if (!coElementDetails.isEmpty()) {
            coElementDTO.setDetails(MapperUtils.map(coElementDetails, CoElementDetailDTO.class));
        }
        return coElementDTO;
    }

    public List<CoElement> findByTransactionItemIds(List<Long> ids) {
        return repo.findCoElementByTransactionItemIdIn(ids);
    }

    public void sync(Long cid, String uid) {
        List<CoElementDetail> coElementDetailsSave = new ArrayList<>();
        List<SegmentValueDTO> segmentValueDTOS = mdModuleService.getAllSegmentValue(cid, uid);
        List<CoElement> coElementList =  repo.findByCompanyIdAndStatus(cid, Constants.ENTITY_ACTIVE);
        for (CoElement coElement : coElementList) {
            List<Long> segments = Arrays.asList(
                    coElement.getSegment01(),
                    coElement.getSegment02(),
                    coElement.getSegment03(),
                    coElement.getSegment04(),
                    coElement.getSegment05(),
                    coElement.getSegment06(),
                    coElement.getSegment07(),
                    coElement.getSegment08(),
                    coElement.getSegment09(),
                    coElement.getSegment10()
            );
            for (int i = 0; i < segments.size(); i++) {
                Long segmentValue = segments.get(i);
                if (segmentValue == null) {
                    continue;
                }
                SegmentValueDTO segmentValueDTO = segmentValueDTOS.stream().filter(f ->
                        f.getId().equals(segmentValue)
                ).findFirst().orElse(new SegmentValueDTO());
                CoElementDetail detail = new CoElementDetail();
                detail.setCompanyId(cid);
                detail.setCreateBy(uid);
                detail.setCoElementId(coElement.getId());
                detail.setTransactionHeaderId(coElement.getTransactionHeaderId());
                detail.setTransactionItemId(coElement.getTransactionItemId());
                detail.setSegmentValueId(segmentValue);
                detail.setSegmentId(segmentValueDTO.getSegmentId());
                detail.setType("CO_ELEMENT");
                coElementDetailsSave.add(detail);
            }
        }
        detailRepo.saveAll(coElementDetailsSave);
    }
}
