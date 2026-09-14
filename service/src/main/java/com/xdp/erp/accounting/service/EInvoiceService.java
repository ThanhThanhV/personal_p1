package com.xdp.erp.accounting.service;

import com.google.gson.internal.LinkedTreeMap;
import com.xdp.erp.accounting.dto.EInvoiceDTO;
import com.xdp.erp.accounting.dto.InvoiceDTO;
import com.xdp.erp.accounting.model.EInvoice;
import com.xdp.erp.accounting.repo.EInvoiceRepo;
import com.xdp.erp.accounting.repo.InvoiceRepo;
import com.xdp.erp.accounting.request.EInvoiceFilter;
import com.xdp.erp.accounting.utils.bkav_helper.base.RefData;
import com.xdp.erp.accounting.utils.bkav_helper.ehoadon.*;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.EntityCloneUtils;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.apache.tomcat.util.bcel.Const;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
@Log4j2
public class EInvoiceService {
    private final EInvoiceRepo repo;

    public EInvoiceService(EInvoiceRepo repo) {
        this.repo = repo;
    }


    String partnerGUID = "44fdbc5f-2f46-4585-b6df-694ae941ee6f";
    String partnerToken = "W3VcqgSRAZvlyUgOzgSbWt+XoY9YzDgUfgVry663yxE=:oXNEtOoflsVyzHd/en7FhA==";

    public void validate(Long cid, List<EInvoiceDTO> dtos, String action) {
        // validate something here if needed :3
        if(action.equals(Constants.CMD_CREATE)) {
            List<EInvoice> eInvoices = repo.findByCompanyIdAndRefIdIn(cid, dtos.stream().map(EInvoiceDTO::getRefId).collect(Collectors.toList()));
            if(!eInvoices.isEmpty()) {
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_has_been_already_existed_with_ref_id);

            }
        } else if (action.equals(Constants.CMD_UPDATE)) {
            List<EInvoice> eInvoices = repo.findByCompanyIdAndIdIn(cid, dtos.stream().map(EInvoiceDTO::getId).collect(Collectors.toList()));
            if(eInvoices.isEmpty()) {
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
            }
        }
    }

    public EInvoiceDTO[] createEInvoice(Long cid, String uid, List<EInvoiceDTO> payload, int commandType) {
        String msg = null;
        List<InvoiceDataWS> invoiceDataWSList = new ArrayList<>();
        validate(cid, payload, Constants.CMD_CREATE);
        if(!payload.isEmpty()) {
            for (EInvoiceDTO eInvoiceDTO : payload) {
                InvoiceDataWS invoiceDataWS = new InvoiceDataWS();
                invoiceDataWS.Invoice = eInvoiceDTO.getInvoice().Invoice;
                invoiceDataWS.ListInvoiceAttachFileWS = eInvoiceDTO.getInvoice().ListInvoiceAttachFileWS;
                invoiceDataWS.ListInvoiceDetailsWS = eInvoiceDTO.getInvoice().ListInvoiceDetailsWS;
                invoiceDataWSList.add(invoiceDataWS);
            }
        }
        List<InvoiceDataWS> request = prepareInvoiceDataWS(invoiceDataWSList, commandType);
        EInvoiceDTO[] result = new EInvoiceDTO[payload.size()];
        payload.forEach(x -> {
            result[payload.indexOf(x)] = x;
        });

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);
        msg = remoteCmd.TransferData(commandType, request, refResult, BkavConstant.RESULT_LIST);
        if (msg != null)
            throw new BusinessException(msg);

        InvoiceResult[] lsInvResult = (InvoiceResult[]) refResult.data;
        List<EInvoice> eInvoices = new ArrayList<>();
        for (int i = 0; i < lsInvResult.length; i++) {
            InvoiceResult invResult = lsInvResult[i];
            if (invResult.Status == Result.SUCCESSFUL) {
                // this invoice pushed sucessfully
                EInvoiceDTO eInvoiceDTO = result[i];
                eInvoiceDTO.setInvoiceNo(invResult.InvoiceNo);
                eInvoiceDTO.setInvoiceForm(invResult.InvoiceForm);
                eInvoiceDTO.setInvoiceSerial(invResult.InvoiceSerial);
                eInvoiceDTO.setInvoiceGuid(invResult.InvoiceGUID.toString());
                eInvoiceDTO.setPartnerInvoiceID(invResult.PartnerInvoiceID);
                eInvoiceDTO.setInvoiceIdentify(prepareInvoiceIdentify(invResult.InvoiceForm, invResult.InvoiceSerial, invResult.InvoiceNo.toString()));
                eInvoices.add(EInvoice.of(cid, uid, eInvoiceDTO));
                result[i].setResult(invResult);
            } else {
                // failed
                // invResult.MessLog is error content
                System.out.println(invResult.MessLog);
                result[i].setResult(invResult);
            }
        }

        eInvoices = repo.saveAll(eInvoices);
        for (int i = 0; i < eInvoices.size(); i++) {
            result[i].setId(eInvoices.get(i).getId());
        }

        return result;
    }


    public EInvoiceDTO[] replaceEInvoice(Long cid, String uid, List<EInvoiceDTO> payload, int commandType) {
        String msg = null;
        List<InvoiceDataWS> invoiceDataWSList = new ArrayList<>();
        validate(cid, payload, Constants.CMD_CREATE);
        if(!payload.isEmpty()) {
            for (EInvoiceDTO eInvoiceDTO : payload) {
                InvoiceDataWS invoiceDataWS = new InvoiceDataWS();
                invoiceDataWS.Invoice = eInvoiceDTO.getInvoice().Invoice;
                invoiceDataWS.ListInvoiceAttachFileWS = eInvoiceDTO.getInvoice().ListInvoiceAttachFileWS;
                invoiceDataWS.ListInvoiceDetailsWS = eInvoiceDTO.getInvoice().ListInvoiceDetailsWS;
                invoiceDataWSList.add(invoiceDataWS);
            }
        }
        List<InvoiceDataWS> request = prepareInvoiceDataWS(invoiceDataWSList, commandType);
        EInvoiceDTO[] result = new EInvoiceDTO[payload.size()];
        payload.forEach(x -> {
            result[payload.indexOf(x)] = x;
        });

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);
        msg = remoteCmd.TransferData(commandType, request, refResult, BkavConstant.RESULT_LIST);
        if (msg != null)
            throw new BusinessException(msg);

        InvoiceResult[] lsInvResult = (InvoiceResult[]) refResult.data;
        List<EInvoice> eInvoices = new ArrayList<>();
        for (int i = 0; i < lsInvResult.length; i++) {
            InvoiceResult invResult = lsInvResult[i];
            if (invResult.Status == Result.SUCCESSFUL) {
                // this invoice pushed sucessfully
                EInvoiceDTO eInvoiceDTO = result[i];
                eInvoiceDTO.setInvoiceNo(invResult.InvoiceNo);
                eInvoiceDTO.setInvoiceForm(invResult.InvoiceForm);
                eInvoiceDTO.setInvoiceSerial(invResult.InvoiceSerial);
                eInvoiceDTO.setInvoiceGuid(invResult.InvoiceGUID.toString());
                eInvoiceDTO.setPartnerInvoiceID(invResult.PartnerInvoiceID);
                eInvoiceDTO.setInvoiceIdentify(prepareInvoiceIdentify(invResult.InvoiceForm, invResult.InvoiceSerial, invResult.InvoiceNo.toString()));
                eInvoices.add(EInvoice.of(cid, uid, eInvoiceDTO));
                result[i].setResult(invResult);
            } else {
                // failed
                // invResult.MessLog is error content
                System.out.println(invResult.MessLog);
                result[i].setResult(invResult);
            }
        }

        eInvoices = repo.saveAll(eInvoices);
        for (int i = 0; i < eInvoices.size(); i++) {
            result[i].setId(eInvoices.get(i).getId());
        }
        return result;
    }

    public EInvoiceDTO[] adjustEInvoice(Long cid, String uid, List<EInvoiceDTO> payload, int commandType) {
        String msg = null;
        List<InvoiceDataWS> invoiceDataWSList = new ArrayList<>();
        validate(cid, payload, Constants.CMD_CREATE);
        if(!payload.isEmpty()) {
            for (EInvoiceDTO eInvoiceDTO : payload) {
                InvoiceDataWS invoiceDataWS = new InvoiceDataWS();
                invoiceDataWS.Invoice = eInvoiceDTO.getInvoice().Invoice;
                invoiceDataWS.ListInvoiceAttachFileWS = eInvoiceDTO.getInvoice().ListInvoiceAttachFileWS;
                invoiceDataWS.ListInvoiceDetailsWS = eInvoiceDTO.getInvoice().ListInvoiceDetailsWS;
                invoiceDataWSList.add(invoiceDataWS);
            }
        }
        List<InvoiceDataWS> request = prepareInvoiceDataWS(invoiceDataWSList, commandType);
        EInvoiceDTO[] result = new EInvoiceDTO[payload.size()];
        payload.forEach(x -> {
            result[payload.indexOf(x)] = x;
        });

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);
        msg = remoteCmd.TransferData(commandType, request, refResult, BkavConstant.RESULT_LIST);
        if (msg != null)
            throw new BusinessException(msg);

        InvoiceResult[] lsInvResult = (InvoiceResult[]) refResult.data;
        List<EInvoice> eInvoices = new ArrayList<>();
        for (int i = 0; i < lsInvResult.length; i++) {
            InvoiceResult invResult = lsInvResult[i];
            if (invResult.Status == Result.SUCCESSFUL) {
                // this invoice pushed sucessfully
                EInvoiceDTO eInvoiceDTO = result[i];
                eInvoiceDTO.setInvoiceNo(invResult.InvoiceNo);
                eInvoiceDTO.setInvoiceForm(invResult.InvoiceForm);
                eInvoiceDTO.setInvoiceSerial(invResult.InvoiceSerial);
                eInvoiceDTO.setInvoiceGuid(invResult.InvoiceGUID.toString());
                eInvoiceDTO.setPartnerInvoiceID(invResult.PartnerInvoiceID);
                eInvoiceDTO.setInvoiceIdentify(prepareInvoiceIdentify(invResult.InvoiceForm, invResult.InvoiceSerial, invResult.InvoiceNo.toString()));
                eInvoices.add(EInvoice.of(cid, uid, eInvoiceDTO));
                result[i].setResult(invResult);
            } else {
                // failed
                // invResult.MessLog is error content
                System.out.println(invResult.MessLog);
                result[i].setResult(invResult);
            }
        }

        eInvoices = repo.saveAll(eInvoices);
        for (int i = 0; i < eInvoices.size(); i++) {
            result[i].setId(eInvoices.get(i).getId());
        }
        return result;
    }

    public EInvoiceDTO[] updateEInvoice(Long cid, String uid, List<EInvoiceDTO> payload, int commandType) {
        String msg = null;
        List<InvoiceDataWS> invoiceDataWSList = new ArrayList<>();
        validate(cid, payload, Constants.CMD_UPDATE);
        if(!payload.isEmpty()) {
            for (EInvoiceDTO eInvoiceDTO : payload) {
                InvoiceDataWS invoiceDataWS = new InvoiceDataWS();
                invoiceDataWS.Invoice = eInvoiceDTO.getInvoice().Invoice;
                invoiceDataWS.ListInvoiceAttachFileWS = eInvoiceDTO.getInvoice().ListInvoiceAttachFileWS;
                invoiceDataWS.ListInvoiceDetailsWS = eInvoiceDTO.getInvoice().ListInvoiceDetailsWS;
                invoiceDataWSList.add(invoiceDataWS);
            }
        }
        List<InvoiceDataWS> request = prepareInvoiceDataWS(invoiceDataWSList, commandType);
        EInvoiceDTO[] result = new EInvoiceDTO[payload.size()];
        payload.forEach(x -> {
            result[payload.indexOf(x)] = x;
        });

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);
        msg = remoteCmd.TransferData(CommandTypes.UpdateInvoiceByInvoiceGUID, request, refResult, BkavConstant.RESULT_LIST);
        if (msg != null)
            throw new BusinessException(msg);

        InvoiceResult[] lsInvResult = (InvoiceResult[]) refResult.data;

        List<EInvoice> eInvoices = repo.findByCompanyIdAndIdIn(cid, payload.stream().map(EInvoiceDTO::getId).collect(Collectors.toList()));
        List<EInvoice> updateEInvoices = new ArrayList<>();
        for (int i = 0; i < lsInvResult.length; i++) {
            InvoiceResult invResult = lsInvResult[i];
            if (invResult.Status == Result.SUCCESSFUL) {
                // this invoice pushed sucessfully
                EInvoiceDTO eInvoiceDTO = result[i];
                EInvoice updateEInvoice = eInvoices.stream().filter(x -> {
                    assert x.getId() != null;
                    return x.getId().equals(eInvoiceDTO.getId());
                }).findFirst().get();
                EntityCloneUtils.copyChangeValue(eInvoiceDTO, updateEInvoice, "version", "createBy", "createDate", "updateBy", "modifiedDate", "id",
                        "companyId", "status");
                eInvoiceDTO.setInvoiceNo(invResult.InvoiceNo);
                eInvoiceDTO.setInvoiceForm(invResult.InvoiceForm);
                eInvoiceDTO.setInvoiceSerial(invResult.InvoiceSerial);
                eInvoiceDTO.setInvoiceGuid(invResult.InvoiceGUID.toString());
                eInvoiceDTO.setPartnerInvoiceID(invResult.PartnerInvoiceID);
                updateEInvoices.add(updateEInvoice);
                result[i].setResult(invResult);
            } else {
                // failed
                // invResult.MessLog is error content
                System.out.println(invResult.MessLog);
                result[i].setResult(invResult);
            }
        }

        repo.saveAll(updateEInvoices);
        return result;
    }



    public EInvoiceDTO[] signEInvoice(Long cid, Map<String, Object> payload) {
        String msg = null;
        if(payload.get("invoiceGUIDs") == null) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }
        List<Map<String, Object>> invoices = (List<Map<String, Object>>) payload.get("invoiceGUIDs");
        if(invoices.isEmpty()) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }
        List<String> invoiceGUIDs = invoices.stream().map(x -> (String) x.get("InvoiceGUID")).collect(Collectors.toList());
        List<EInvoice> eInvoices = repo.findByCompanyIdAndInvoiceGuidIn(cid, invoiceGUIDs);
        if(eInvoices.isEmpty()) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);
        msg = remoteCmd.TransferData(CommandTypes.SignInvoicesByHSM, payload.get("invoiceGUIDs"), refResult, BkavConstant.RESULT_LIST);
        if (msg != null)
            throw new BusinessException(msg);

        InvoiceResult[] lsInvResult = (InvoiceResult[]) refResult.data;
        EInvoiceDTO[] result = new EInvoiceDTO[lsInvResult.length];

        List<EInvoice> updateEInvoices = new ArrayList<>();
        for (int i = 0; i < lsInvResult.length; i++) {
            InvoiceResult invResult = lsInvResult[i];
            if (invResult.Status == Result.SUCCESSFUL) {
                // this invoice pushed sucessfully
                EInvoiceDTO eInvoiceDTO = new EInvoiceDTO();
                EInvoice updateEInvoice = eInvoices.stream().filter(x -> {
                    assert x.getInvoiceGuid() != null;
                    return x.getInvoiceGuid().equals(invResult.InvoiceGUID.toString());
                }).findFirst().get();
                updateEInvoice.setInvoiceStatus(BkavConstant.INVOICE_STATUS.publish.v());
                eInvoiceDTO = EInvoice.toDTO(updateEInvoice);
                eInvoiceDTO.setInvoiceNo(invResult.InvoiceNo);
                eInvoiceDTO.setInvoiceForm(invResult.InvoiceForm);
                eInvoiceDTO.setInvoiceSerial(invResult.InvoiceSerial);
                eInvoiceDTO.setInvoiceGuid(invResult.InvoiceGUID.toString());
                eInvoiceDTO.setPartnerInvoiceID(invResult.PartnerInvoiceID);
                updateEInvoices.add(updateEInvoice);
                result[i] = eInvoiceDTO;
                result[i].setResult(invResult);
            } else {
                // failed
                // invResult.MessLog is error content
                System.out.println(invResult.MessLog);
                result[i].setResult(invResult);
            }
        }

        repo.saveAll(updateEInvoices);
        return result;
    }

    public EInvoiceDTO[] cancelEInvoice(Long cid, Map<String, Object> payload) {
        String msg = null;
        if(payload.get("invoices") == null) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }
        List<Map<String, Object>> invoices = (List<Map<String, Object>>) payload.get("invoices");
        List<String> listInvoiceGuids = new ArrayList<>();
        for(Map<String, Object> invoice : invoices) {
            Map<String, Object> invoiceData = (Map<String, Object>) invoice.get("Invoice");
            listInvoiceGuids.add((String) invoiceData.get("InvoiceGUID"));
        }
        if(invoices.isEmpty()) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }

        List<EInvoice> eInvoices = repo.findByCompanyIdAndInvoiceGuidIn(cid, listInvoiceGuids);
        if(eInvoices.isEmpty()) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);
        msg = remoteCmd.TransferData(CommandTypes.CancelInvoiceByInvoiceGUID, payload.get("invoices"), refResult, BkavConstant.RESULT_LIST);
        if (msg != null)
            throw new BusinessException(msg);

        InvoiceResult[] lsInvResult = (InvoiceResult[]) refResult.data;
        EInvoiceDTO[] result = new EInvoiceDTO[lsInvResult.length];

        List<EInvoice> updateEInvoices = new ArrayList<>();
        for (int i = 0; i < lsInvResult.length; i++) {
            InvoiceResult invResult = lsInvResult[i];
            if (invResult.Status == Result.SUCCESSFUL) {
                // this invoice pushed sucessfully
                EInvoiceDTO eInvoiceDTO = new EInvoiceDTO();
                EInvoice updateEInvoice = eInvoices.stream().filter(x -> {
                    assert x.getInvoiceGuid() != null;
                    return x.getInvoiceGuid().equals(invResult.InvoiceGUID.toString());
                }).findFirst().get();
                updateEInvoice.setInvoiceStatus(BkavConstant.INVOICE_STATUS.cancel.v()); //assign cancel status
                eInvoiceDTO = EInvoice.toDTO(updateEInvoice);
                eInvoiceDTO.setInvoiceNo(invResult.InvoiceNo);
                eInvoiceDTO.setInvoiceForm(invResult.InvoiceForm);
                eInvoiceDTO.setInvoiceSerial(invResult.InvoiceSerial);
                eInvoiceDTO.setInvoiceGuid(invResult.InvoiceGUID.toString());
                eInvoiceDTO.setPartnerInvoiceID(invResult.PartnerInvoiceID);
                updateEInvoices.add(updateEInvoice);
                result[i] = eInvoiceDTO;
                result[i].setResult(invResult);
            } else {
                // failed
                // invResult.MessLog is error content
                EInvoiceDTO eInvoiceDTO = new EInvoiceDTO();
                EInvoice updateEInvoice = eInvoices.stream().filter(x -> {
                    assert x.getInvoiceGuid() != null;
                    return x.getInvoiceGuid().equals(invResult.InvoiceGUID.toString());
                }).findFirst().get();
                updateEInvoice.setInvoiceStatus(BkavConstant.INVOICE_STATUS.cancel.v()); //assign cancel status
                eInvoiceDTO = EInvoice.toDTO(updateEInvoice);
                result[i] = eInvoiceDTO;
                result[i].setResult(invResult);
                System.out.println(invResult.MessLog);
            }
        }

        repo.saveAll(updateEInvoices);
        return result;
    }

    public EInvoiceDTO getInvoiceDataWS(Long cid, EInvoiceDTO payload) {
        String msg = null;

        Long id = payload.getId();
        EInvoice eInvoice = repo.findByCompanyIdAndId(cid, id);
        if(eInvoice == null) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);

        msg = remoteCmd.TransferData(CommandTypes.GetInvoiceDataWS, eInvoice.getInvoiceGuid(), refResult, BkavConstant.RESULT_OBJECT);
        if (msg != null)
            throw new BusinessException(msg);
        eInvoice.setInvoiceStatus(((InvoiceDataWS) refResult.data).Invoice.InvoiceStatusID);
        eInvoice.setInvoiceDate(((InvoiceDataWS) refResult.data).Invoice.InvoiceDate);
        eInvoice.setBeforeTaxAmount(BigDecimal.valueOf(((InvoiceDataWS) refResult.data).ListInvoiceDetailsWS.stream().map(x -> x.Amount).reduce(0.0, Double::sum)));
        eInvoice.setTaxAmount(BigDecimal.valueOf(((InvoiceDataWS) refResult.data).ListInvoiceDetailsWS.stream().map(x -> x.TaxAmount).reduce(0.0, Double::sum)));
        eInvoice.setInvoiceIdentify(prepareInvoiceIdentify(((InvoiceDataWS) refResult.data).Invoice.InvoiceForm,
                ((InvoiceDataWS) refResult.data).Invoice.InvoiceSerial,
                ((InvoiceDataWS) refResult.data).Invoice.InvoiceNo.toString()));
        eInvoice.setOriginalInvoiceIdentify(((InvoiceDataWS) refResult.data).Invoice.OriginalInvoiceIdentify);
        Result invoiceAndTaxStatus = getInvoiceAndTaxStatus(cid, eInvoice.getInvoiceGuid());
        if(invoiceAndTaxStatus != null) {
            // update invoice status
            Double invoiceStatus = (Double) ((LinkedTreeMap) invoiceAndTaxStatus.Object).get("BkavStatus");
            eInvoice.setInvoiceStatus((Integer) invoiceStatus.intValue());
            Double taxStatus = (Double) ((LinkedTreeMap) invoiceAndTaxStatus.Object).get("TaxStatus");
            eInvoice.setTaxStatus((Integer) taxStatus.intValue());


        }
        EInvoiceDTO eInvoiceDTO = EInvoice.toDTO(eInvoice);
        String errorContent = (String) ((LinkedTreeMap) invoiceAndTaxStatus.Object).get("ErrorContent");
        if(errorContent != null) {
            eInvoiceDTO.setResult(new InvoiceResult());
        }
        eInvoiceDTO.setInvoice((InvoiceDataWS) refResult.data);
        repo.save(eInvoice);
        return eInvoiceDTO;
    }

    public Result getInvoiceAndTaxStatus(Long cid, String invoiceGUID) {
        String msg = null;
        EInvoice eInvoice = repo.findByCompanyIdAndInvoiceGuid(cid, invoiceGUID);
        if(eInvoice == null) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);

        msg = remoteCmd.TransferData(CommandTypes.GetStatusOfInvoice, invoiceGUID, refResult, BkavConstant.RESULT_OBJECT);
        if (msg != null)
            throw new BusinessException(msg);
        return (Result) refResult.data;
    }

    public List<String> getLinkPdfUrl(Long cid, Map<String, Object> payload) {
        String msg = null;
        List<String> links = new ArrayList<>();

        List<Map<String, Object>> invoiceReq = (List<Map<String, Object>>) payload.get("invoices");
        List<Long> partnerInvoiceIDs = invoiceReq.stream().map(x -> x.get("PartnerInvoiceID")).map(x -> Long.parseLong(x.toString())).collect(Collectors.toList());
        List<EInvoice> eInvoices = repo.findByCompanyIdAndPartnerInvoiceIDIn(cid, partnerInvoiceIDs);
        if(eInvoices == null || eInvoices.isEmpty()) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);

        msg = remoteCmd.TransferData(CommandTypes.GetLinkPdfInvoice, invoiceReq, refResult, BkavConstant.RESULT_LIST);
        if (msg != null)
            throw new BusinessException(msg);
        InvoiceResult[] lsInvResult = (InvoiceResult[]) refResult.data;
        for (int i = 0; i < lsInvResult.length; i++) {
            if(lsInvResult[i].Status == Result.SUCCESSFUL) {
                links.add("https://demo.ehoadon.vn" + lsInvResult[i].MessLog);
            } else {
                throw new BusinessException(lsInvResult[i].MessLog);
            }
        }

        return links;
    }

    public EInvoiceDTO getInvoiceDataWSWithoutSync(Long cid, EInvoiceDTO payload) {
        String msg = null;

        Long id = payload.getId();
        EInvoice eInvoice = repo.findByCompanyIdAndId(cid, id);
        if(eInvoice == null) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);

        msg = remoteCmd.TransferData(CommandTypes.GetInvoiceDataWS, eInvoice.getInvoiceGuid(), refResult, BkavConstant.RESULT_OBJECT);
        if (msg != null)
            throw new BusinessException(msg);
        eInvoice.setInvoiceStatus(((InvoiceDataWS) refResult.data).Invoice.InvoiceStatusID);
        eInvoice.setInvoiceDate(((InvoiceDataWS) refResult.data).Invoice.InvoiceDate);
        eInvoice.setInvoiceIdentify(prepareInvoiceIdentify(((InvoiceDataWS) refResult.data).Invoice.InvoiceForm,
                ((InvoiceDataWS) refResult.data).Invoice.InvoiceSerial,
                ((InvoiceDataWS) refResult.data).Invoice.InvoiceNo.toString()));
        eInvoice.setOriginalInvoiceIdentify(((InvoiceDataWS) refResult.data).Invoice.OriginalInvoiceIdentify);
        EInvoiceDTO eInvoiceDTO = EInvoice.toDTO(eInvoice);
        eInvoiceDTO.setInvoice((InvoiceDataWS) refResult.data);

        return eInvoiceDTO;
    }

    public List<EInvoiceDTO> syncEInvoice(Long cid, List<EInvoiceDTO> payload) {

        List<Long> ids = payload.stream().map(EInvoiceDTO::getId).collect(Collectors.toList());
        List<EInvoice> eInvoices = repo.findByCompanyIdAndIdIn(cid, ids);
        if(eInvoices.isEmpty()) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);

        List<EInvoiceDTO> result = new ArrayList<>();
        eInvoices.forEach(x -> {
            String msg = null;
            msg = remoteCmd.TransferData(CommandTypes.GetInvoiceDataWS, x.getInvoiceGuid(), refResult, BkavConstant.RESULT_OBJECT);
            if (msg != null)
                throw new BusinessException(msg);
            x.setInvoiceStatus(((InvoiceDataWS) refResult.data).Invoice.InvoiceStatusID);
            x.setInvoiceDate(((InvoiceDataWS) refResult.data).Invoice.InvoiceDate);
            x.setInvoiceIdentify(prepareInvoiceIdentify(((InvoiceDataWS) refResult.data).Invoice.InvoiceForm,
                    ((InvoiceDataWS) refResult.data).Invoice.InvoiceSerial,
                    ((InvoiceDataWS) refResult.data).Invoice.InvoiceNo.toString()));
            x.setOriginalInvoiceIdentify(((InvoiceDataWS) refResult.data).Invoice.OriginalInvoiceIdentify);
            EInvoiceDTO eInvoiceDTO = EInvoice.toDTO(x);
            result.add(eInvoiceDTO);
        });

        repo.saveAll(eInvoices);
        return result;
    }

    public Page<EInvoiceDTO> search(Long cid, EInvoiceFilter filter, Pageable pageable) {
        String search = filter.getSearch() == null ? "#" : filter.getSearch().toLowerCase();
        List<Long> customerIds = filter.getCustomerIds().isEmpty() ? null : filter.getCustomerIds();
        List<Long> refIds = filter.getRefIds().isEmpty() ? null : filter.getRefIds();
        List<Integer> invoiceStatus = filter.getInvoiceStatus().isEmpty() ? null : filter.getInvoiceStatus();
        Page<EInvoice> page = repo.search(cid, filter.getSrcApp(), customerIds, refIds, invoiceStatus,
                filter.getFromDate(), filter.getToDate(), search, pageable);
        List<EInvoiceDTO> eInvoiceDTOS = MapperUtils.map(page.getContent(), EInvoiceDTO.class);

        return new PageImpl(eInvoiceDTOS, page.getPageable(), page.getTotalElements());
    }

    public List<EInvoiceDTO> getListWithFilter(Long cid, EInvoiceFilter filter) {
        String search = filter.getSearch() == null ? "#" : filter.getSearch().toLowerCase();
        List<Long> customerIds = filter.getCustomerIds().isEmpty() ? null : filter.getCustomerIds();
        List<Long> refIds = filter.getRefIds().isEmpty() ? null : filter.getRefIds();
        List<Integer> invoiceStatus = filter.getInvoiceStatus().isEmpty() ? null : filter.getInvoiceStatus();
        List<EInvoice> eInvoices = repo.listWithFilter(cid, filter.getSrcApp(), customerIds, refIds,
                invoiceStatus, filter.getFromDate(), filter.getToDate(), search);
        return MapperUtils.map(eInvoices, EInvoiceDTO.class);
    }

    public List<EInvoiceDTO> getListSignedInvoiceDataWSByDateRange(Long cid, Map<String, Object> payload) {
        String msg = null;

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);

        msg = remoteCmd.TransferData(CommandTypes.GetInvoiceDataWSByDateRange, payload.get("condition"), refResult, BkavConstant.RESULT_LIST);
        if (msg != null)
            throw new BusinessException(msg);
        List<LinkedTreeMap> bkavEInvoices = (List<LinkedTreeMap>) refResult.data;
        List<InvoiceDataWS> convertedEInvoices = new ArrayList<>();
        bkavEInvoices.forEach(x -> {
            convertedEInvoices.add(convertToInvoiceDataWS(x));
        });
        List<String> ids = new ArrayList<>();
        convertedEInvoices.forEach(x -> {
            ids.add(x.Invoice.InvoiceGUID);

        });
        List<EInvoice> currentEInvoices = repo.findByCompanyIdAndInvoiceGuidIn(cid, ids);
        if(currentEInvoices.isEmpty()){
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }
        List<EInvoice> updateEInvoices = new ArrayList<>();
        List<EInvoice> tempUpdateEInvoices = updateEInvoices;
        List<EInvoiceDTO> results = new ArrayList<>();
        convertedEInvoices.forEach(x -> {
            EInvoice eInvoice = currentEInvoices.stream().filter(y -> y.getInvoiceGuid().equals(x.Invoice.InvoiceGUID)).findFirst().orElse(new EInvoice());
            if(eInvoice.getId() != null) {
                eInvoice.setInvoiceStatus(x.Invoice.InvoiceStatusID);
                eInvoice.setInvoiceDate(x.Invoice.InvoiceDate);
                tempUpdateEInvoices.add(eInvoice);
            }
            EInvoiceDTO eInvoiceDTO = EInvoice.toDTO(eInvoice);
            eInvoiceDTO.setInvoice(x);
            results.add(eInvoiceDTO);
        });

        repo.saveAll(tempUpdateEInvoices);
        return results;
    }

    public Result sendEmail(Long cid, Map<String, Object> payload) {
        String msg = null;
        Map<String, Object> invoicePayload = (Map<String, Object>) payload.get("Invoice");
        EInvoice eInvoice = repo.findByCompanyIdAndInvoiceGuid(cid, (String) invoicePayload.get("InvoiceGUID"));
        if(eInvoice == null) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.e_invoice_not_found);
        }

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);
        List<Map<String, Object>> payloadList = new ArrayList<>();
        invoicePayload.put("ReceiverEmail", invoicePayload.get("ReceiverEmail") == null ? "" : invoicePayload.get("ReceiverEmail"));
        invoicePayload.put("ReceiverMobile", invoicePayload.get("ReceiverMobile") == null ? "" : invoicePayload.get("ReceiverMobile"));
        Map<String, Object> preparePayload = new HashMap<>();
        preparePayload.put("Invoice", invoicePayload);
        payloadList.add(preparePayload);
        msg = remoteCmd.TransferData(CommandTypes.SendEmailAndReceiver, payloadList, refResult, BkavConstant.RESULT_OBJECT);
        if (msg != null)
            throw new BusinessException(msg);

        return (Result) refResult.data;
    }

    public Integer convertStringDoubleToInt(String value) {
        /// Chuyển đổi chuỗi thành Double
        Double doubleValue = Double.parseDouble(value);
        // Chuyển đổi Double thành int
        return doubleValue.intValue();
    }

    public InvoiceDataWS convertToInvoiceDataWS(LinkedTreeMap<String, Object> data) {
        InvoiceDataWS invoiceDataWS = new InvoiceDataWS();
        LinkedTreeMap<String, Object> invoice = (LinkedTreeMap<String, Object>) data.get("Invoice");
        invoiceDataWS.Invoice = new InvoiceWS();
        invoiceDataWS.Invoice.BillCode = (String) invoice.get("BillCode");
        invoiceDataWS.Invoice.SellerTaxCode = (String) invoice.get("SellerTaxCode");
        invoiceDataWS.Invoice.BuyerAddress = (String) invoice.get("BuyerAddress");
        invoiceDataWS.Invoice.BuyerBankAccount = (String) invoice.get("BuyerBankAccount");
        invoiceDataWS.Invoice.BuyerCode = (String) invoice.get("BuyerCode");
        invoiceDataWS.Invoice.BuyerName = (String) invoice.get("BuyerName");
        invoiceDataWS.Invoice.BuyerTaxCode = (String) invoice.get("BuyerTaxCode");
        invoiceDataWS.Invoice.BuyerUnitName = (String) invoice.get("BuyerUnitName");
        invoiceDataWS.Invoice.CurrencyID = (String) invoice.get("CurrencyID");
        invoiceDataWS.Invoice.ExchangeRate = (Double) invoice.get("ExchangeRate");
        invoiceDataWS.Invoice.InvoiceCode = (String) invoice.get("InvoiceCode");
        invoiceDataWS.Invoice.InvoiceDate = (String) invoice.get("InvoiceDate");
        invoiceDataWS.Invoice.InvoiceForm = (String) invoice.get("InvoiceForm");
        invoiceDataWS.Invoice.InvoiceGUID = (String) invoice.get("InvoiceGUID");
        invoiceDataWS.Invoice.InvoiceNo = (Integer) convertStringDoubleToInt(invoice.get("InvoiceNo").toString());
        invoiceDataWS.Invoice.InvoiceSerial = (String) invoice.get("InvoiceSerial");
        invoiceDataWS.Invoice.InvoiceStatusID = (Integer) convertStringDoubleToInt(invoice.get("InvoiceStatusID").toString());
        invoiceDataWS.Invoice.InvoiceTypeID = (Integer) convertStringDoubleToInt(invoice.get("InvoiceTypeID").toString());
        invoiceDataWS.Invoice.Note = (String) invoice.get("Note");
        invoiceDataWS.Invoice.OriginalInvoiceIdentify = (String) invoice.get("OriginalInvoiceIdentify");
        invoiceDataWS.Invoice.PayMethodID = (Integer) convertStringDoubleToInt(invoice.get("PayMethodID").toString());
        invoiceDataWS.Invoice.ReceiverAddress = (String) invoice.get("ReceiverAddress");
        invoiceDataWS.Invoice.ReceiverEmail = (String) invoice.get("ReceiverEmail");
        invoiceDataWS.Invoice.ReceiverMobile = (String) invoice.get("ReceiverMobile");
        invoiceDataWS.Invoice.ReceiverName = (String) invoice.get("ReceiverName");
        invoiceDataWS.Invoice.ReceiveTypeID = (Integer) convertStringDoubleToInt(invoice.get("ReceiveTypeID").toString());
        invoiceDataWS.Invoice.SignedDate = (String) invoice.get("SignedDate");
        invoiceDataWS.Invoice.UserDefine = (String) invoice.get("UserDefine");
        invoiceDataWS.Invoice.UserDefineDetails = (String) invoice.get("UserDefineDetails");
        invoiceDataWS.Invoice.UIDefine = (String) invoice.get("UIDefine");
        invoiceDataWS.Invoice.TaxRateHeaderName = (String) invoice.get("TaxRateHeaderName");

//        invoiceDataWS.ListInvoiceDetailsWS = (List<InvoiceDetailsWS>) data.get("ListInvoiceDetailsWS");
//        invoiceDataWS.ListInvoiceAttachFileWS = (List<InvoiceAttachFileWS>) data.get("ListInvoiceAttachFileWS");
//        invoiceDataWS.PartnerInvoiceID = (Long) data.get("PartnerInvoiceID");
//        invoiceDataWS.PartnerInvoiceStringID = (String) data.get("PartnerInvoiceStringID");
        return invoiceDataWS;
    }

    public String prepareInvoiceIdentify(String invoiceForm, String invoiceSerial, String invoiceNo) {
        String invoiceNoFormatted = String.format("%07d", Integer.parseInt(invoiceNo));
        return "[" + invoiceForm + "]_[" + invoiceSerial + "]_[" + invoiceNoFormatted + "]";
    }

    public InvoiceWS prepareInvoiceWS(int commandType, InvoiceWS invoiceWS) {

        // Định dạng ngày theo định dạng yyyy-MM-dd
//        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
//        invoiceWS.InvoiceDate = dateFormat.format(invoiceWS.InvoiceDate);; // yyyy-MM-dd HH:mm:ss

        invoiceWS.BuyerBankAccount = invoiceWS.BuyerBankAccount == null ? "" : invoiceWS.BuyerBankAccount;
        invoiceWS.BuyerCode = invoiceWS.BuyerCode == null ? "" : invoiceWS.BuyerCode;
        invoiceWS.BuyerName = invoiceWS.BuyerName == null ? "" : invoiceWS.BuyerName;
        invoiceWS.BuyerTaxCode = invoiceWS.BuyerTaxCode == null ? "" : invoiceWS.BuyerTaxCode;
        invoiceWS.BuyerUnitName = invoiceWS.BuyerUnitName == null ? "" : invoiceWS.BuyerUnitName;
        invoiceWS.CurrencyID = invoiceWS.CurrencyID == null ? "" : invoiceWS.CurrencyID;

        switch (commandType)
        {
            case CommandTypes.CreateInvoiceMT:
                invoiceWS.InvoiceNo = 0;
                invoiceWS.InvoiceForm = "";
                invoiceWS.InvoiceSerial = ""; break;
            case CommandTypes.CreateInvoiceTR:
                invoiceWS.InvoiceNo = 0;
                invoiceWS.InvoiceForm = "";
                invoiceWS.InvoiceSerial = ""; break;
            case CommandTypes.CreateInvoiceWithFormSerial:
                invoiceWS.InvoiceNo = 0;
                invoiceWS.InvoiceForm = "1";
                invoiceWS.InvoiceSerial = "C24TYY"; break;
            case CommandTypes.CreateInvoiceWithFormSerialNo:
                invoiceWS.InvoiceNo = 925;
                invoiceWS.InvoiceForm = "C24TYY/001";
                invoiceWS.InvoiceSerial = "AA/18E"; break;
            case CommandTypes.CreateInvoiceReplace:
                invoiceWS.InvoiceNo = 0;
                invoiceWS.InvoiceForm = "";
                invoiceWS.InvoiceSerial = "";
                invoiceWS.OriginalInvoiceIdentify = prepareInvoiceIdentify(invoiceWS.InvoiceForm, invoiceWS.InvoiceSerial, invoiceWS.InvoiceNo.toString()); break;
            case CommandTypes.CreateInvoiceReplaceSetInvoiceNo:
                invoiceWS.InvoiceNo = 0;
                invoiceWS.InvoiceForm = "";
                invoiceWS.InvoiceSerial = "";
                invoiceWS.OriginalInvoiceIdentify = invoiceWS.OriginalInvoiceIdentify; break;
            case CommandTypes.CreateInvoiceAdjust:
                invoiceWS.InvoiceNo = 0;
                invoiceWS.InvoiceForm = "";
                invoiceWS.InvoiceSerial = "";
                invoiceWS.OriginalInvoiceIdentify = prepareInvoiceIdentify(invoiceWS.InvoiceForm, invoiceWS.InvoiceSerial, invoiceWS.InvoiceNo.toString()); break;
                case CommandTypes.CreateInvoiceAdjustSetInvoiceNo:
                invoiceWS.InvoiceNo = 0;
                invoiceWS.InvoiceForm = "";
                invoiceWS.InvoiceSerial = "";
                invoiceWS.OriginalInvoiceIdentify = invoiceWS.OriginalInvoiceIdentify; break;
            case CommandTypes.UpdateInvoiceByInvoiceGUID:
//                GUID guid = new GUID();
//                Convertor.StringToGuid(txtPartnerInvoiceID.Text, out guid);
//                result.InvoiceGUID = guid;
                break;

            default:
                invoiceWS.InvoiceNo = 0;
                invoiceWS.InvoiceForm = "";
                invoiceWS.InvoiceSerial = "";
                break;
        }
        return invoiceWS;
    }

    public List<InvoiceDetailsWS> prepareInvoiceDetailsWS(List<InvoiceDetailsWS> detailsWS) {
        //prepare something here if needed :3

        return detailsWS;
    }

    public List<InvoiceDataWS> prepareInvoiceDataWS(List<InvoiceDataWS> request, int commandType) {

        // Định dạng ngày theo định dạng yyyy-MM-dd
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMddHHmmss");


        List<InvoiceDataWS> result = new ArrayList<InvoiceDataWS>();
        for (int i = 0; i < request.size(); i++) {
            InvoiceDataWS invDataWS = new InvoiceDataWS();
            invDataWS.Invoice = prepareInvoiceWS(commandType, request.get(i).Invoice);
            invDataWS.ListInvoiceDetailsWS = prepareInvoiceDetailsWS(request.get(i).ListInvoiceDetailsWS);
            Instant currentDate = Instant.now();
            String formattedDate = dateFormat.format(currentDate);
            invDataWS.PartnerInvoiceID = Long.parseLong(formattedDate + i);
            invDataWS.PartnerInvoiceStringID = request.get(i).PartnerInvoiceStringID;
            result.add(invDataWS);
        }

         return result;
    }
}
