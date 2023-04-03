package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.model.TransactionHeader;
import com.xdp.erp.accounting.model.TransactionItem;
import com.xdp.erp.accounting.repo.TransactionItemRepo;
import com.xdp.erp.md.share.dto.TransactionHeaderDTO;
import com.xdp.erp.md.share.dto.TransactionItemDTO;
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
public class TransactionItemService {
    private final TransactionItemRepo repo;

    public TransactionItemService(TransactionItemRepo repo) {
        this.repo = repo;
    }


    /** common validate **/
//    public void valid(Long cid, TransactionDTO request){
//        Validation.validSelectedValue("postingType", request.getPostingType(), "postingType", true);
//        Validation.validSelectedValue("transactionTypeId", request.getTransactionTypeId(), "transactionType", true);
//        Validation.validBasic("totalLocalAmount", request.getTotalLocalAmount(), null, null, true);
//        Validation.validBasic("totalOriginAmount", request.getTotalOriginalAmount(), null, null, true);
//        Validation.validSelectedValue("currencyId", request.getCurrencyId(), "currency", true);
//        Validation.validBasic("invoiceNumber", request.getInvoiceNumber(), 2l, 20l, true);
//        Validation.validBasic("recordType", request.getRecordType(), 0l, 4l, true);
//        Validation.validBasic("sequence", request.getSequence(), 1l, null, true);
//        Validation.validBasic("transactionDate", request.getTransactionDate(), null, null, true);
//        Validation.validSelectedValue("periodId", request.getPeriodId(), "period", true);
//        Validation.validSelectedValue("account", request.getAccount(), "account", true);
//        Validation.validSelectedValue("organizationId", request.getOrganizationId(), "organization", true);
//
//
//        AccountModel account = categoryComponent.getAccountById(cid, request.getAccount());
//        if(account == null){
//            Validation.throwEntityNotFound("account", "id", request.getAccount());
//        }
//        if(!CompareUtil.compare(account.getOrganizationId(), request.getOrganizationId())){
//            Validation.throwInValid(ERPException.ResponseCode.MUST_INCLUDE, "account", MessageContext.getMessage("organization"));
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
//                    ).findFirst().orElseThrow(() -> Validation.inValid(ERPException.ResponseCode.MUST_INCLUDE, "account", MessageContext.getMessage("organization")));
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
//            Validation.throwInValid(ERPException.ResponseCode.MUST_INCLUDE, "periodId", MessageContext.getMessage("period"));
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

    public TransactionItemDTO create(Long cid, String uid, TransactionItemDTO request) {
//        valid(cid, request);

        TransactionItem obj = TransactionItem.of(cid, uid, request);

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

    public TransactionItemDTO update(Long cid, String uid, Long id, TransactionItemDTO request) {
//        valid(cid, request);
        TransactionItem obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new EntityNotFoundException(TransactionItem.class, id));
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

    public TransactionItemDTO markDelete(Long cid, String uid, Long id) {
        TransactionItem obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new EntityNotFoundException(TransactionItem.class, id));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public TransactionItemDTO findByCompanyIdAndId(Long cid, Long id) {
        TransactionItem obj = repo.findByCompanyIdAndId(cid, id).orElse(new TransactionItem());
        return obj.toDTO();
    }

    public List<TransactionItemDTO> listByTransactionHeaderId(Long cid, Long transactionHeaderId) {

        List<TransactionItem> items = repo.findAllByCompanyIdAndTransactionHeaderIdAndStatus(cid, transactionHeaderId, Constants.ENTITY_ACTIVE);

        var result = new ArrayList<TransactionItemDTO>();

        for (var item : items){
            var dto = TransactionItem.toDTO(item);
            result.add(dto);
        }

        return result;
    }

    public List<TransactionItemDTO> getAll(Long cid, Integer status) {

        List<TransactionItem> items = repo.getAll(cid, status);

        var result = new ArrayList<TransactionItemDTO>();

        for (var item : items){
            result.add(item.toDTO());
        }

        return result;
    }




}
