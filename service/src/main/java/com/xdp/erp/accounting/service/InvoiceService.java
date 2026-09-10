package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.InvoiceDTO;
import com.xdp.erp.accounting.model.Invoice;
import com.xdp.erp.accounting.repo.InvoiceRepo;

import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;


@Service
@Transactional
public class  InvoiceService {
    private final InvoiceRepo repo;

    public InvoiceService(InvoiceRepo repo) {
        this.repo = repo;
    }



    /** create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public InvoiceDTO create(Long cid, String uid, InvoiceDTO request) {
        Invoice obj = Invoice.of(request);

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

    public InvoiceDTO update(Long cid, String uid, Long id, InvoiceDTO request) {
//        valid(cid, request);
        Invoice obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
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

    public InvoiceDTO markDelete(Long cid, String uid, Long id) {
        Invoice obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public InvoiceDTO findByCompanyIdAndId(Long cid, Long id) {
        Invoice obj = repo.findByCompanyIdAndId(cid, id).orElse(new Invoice());
        return obj.toDTO();
    }

    public InvoiceDTO findByCompanyIdAndTransHeaderId(Long cid, Long id) {
        Invoice obj = repo.findByCompanyIdAndTransHeaderId(cid, id).orElse(new Invoice());
        return obj.toDTO();
    }

    public List<InvoiceDTO> findByCompanyIdAndStatus(Long cid, Integer status) {

        var result = new ArrayList<InvoiceDTO>();

        var listInvoices = repo.findByCompanyIdAndStatus(cid, Constants.ENTITY_ACTIVE);

        for (var item : listInvoices){
            var dto = Invoice.toDTO(item);
            result.add(dto);
        }

        return result;
    }

//    public List<TransactionItemDTO> listByTransactionHeaderId(Long cid, Long transactionHeaderId) {
//
//        List<TransactionItem> items = repo.findAllByCompanyIdAndTransactionHeaderIdAndStatus(cid, transactionHeaderId, Constants.ENTITY_ACTIVE);
//
//        var result = new ArrayList<TransactionItemDTO>();
//
//        for (var item : items){
//            var dto = TransactionItem.toDTO(item);
//            result.add(dto);
//        }
//
//        return result;
//    }




}
