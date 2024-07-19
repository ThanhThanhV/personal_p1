package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.EInvoiceDTO;
import com.xdp.erp.accounting.model.EInvoice;
import com.xdp.erp.accounting.repo.EInvoiceRepo;
import com.xdp.erp.accounting.repo.InvoiceRepo;
import com.xdp.erp.accounting.utils.bkav_helper.base.RefData;
import com.xdp.erp.accounting.utils.bkav_helper.ehoadon.*;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.apache.tomcat.util.bcel.Const;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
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
        List<EInvoice> eInvoices = repo.findByCompanyIdAndRefIdIn(cid, dtos.stream().map(EInvoiceDTO::getId).collect(Collectors.toList()));
        if(action.equals(Constants.CMD_CREATE)) {
            if(!eInvoices.isEmpty()) {
                throw new BusinessException("e-invoice-is-already-existed");

            }
        } else if (action.equals(Constants.CMD_UPDATE)) {
            if(eInvoices.isEmpty()) {
                throw new BusinessException("e-invoice-not-found");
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
                eInvoiceDTO.setInvoiceGuid(invResult.InvoiceGUID);
                eInvoices.add(EInvoice.of(cid, uid, eInvoiceDTO));
                result[i].setResult(invResult);
            } else {
                // failed
                // invResult.MessLog is error content
                System.out.println(invResult.MessLog);
                result[i].setResult(invResult);
            }
        }

        repo.saveAll(eInvoices);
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
        for (int i = 0; i < lsInvResult.length; i++) {
            InvoiceResult invResult = lsInvResult[i];
            if (invResult.Status == Result.SUCCESSFUL) {
                // this invoice pushed sucessfully
                EInvoiceDTO eInvoiceDTO = result[i];

                eInvoiceDTO.setInvoiceNo(invResult.InvoiceNo);
                eInvoiceDTO.setInvoiceForm(invResult.InvoiceForm);
                eInvoiceDTO.setInvoiceSerial(invResult.InvoiceSerial);
                eInvoiceDTO.setInvoiceGuid(invResult.InvoiceGUID);

                result[i].setResult(invResult);
            } else {
                // failed
                // invResult.MessLog is error content
                System.out.println(invResult.MessLog);
                result[i].setResult(invResult);
            }
        }

        repo.saveAll(eInvoices);
        return result;
    }



    public InvoiceResult[] signEInvoice(Map<String, Object> payload) {
        String msg = null;

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);
        msg = remoteCmd.TransferData(CommandTypes.SignInvoicesByHSM, payload.get("invoiceGUIDs"), refResult, BkavConstant.RESULT_LIST);
        if (msg != null)
            throw new BusinessException(msg);

        InvoiceResult[] lsInvResult = (InvoiceResult[]) refResult.data;
        for (int i = 0; i < lsInvResult.length; i++) {
            InvoiceResult invResult = lsInvResult[i];
            if (invResult.Status == Result.SUCCESSFUL) {
                // this invoice pushed sucessfully
                // invResult.PartnerInvoiceID
                // invResult.PartnerInvoiceStringID
            } else {
                // failed
                // invResult.MessLog is error content
                throw new BusinessException(invResult.MessLog);
            }
        }
        return lsInvResult;
    }

    public InvoiceResult[] cancelEInvoice(Map<String, Object> payload) {
        String msg = null;

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);
        msg = remoteCmd.TransferData(CommandTypes.CancelInvoiceByInvoiceGUID, payload.get("invoices"), refResult, BkavConstant.RESULT_LIST);
        if (msg != null)
            throw new BusinessException(msg);

        InvoiceResult[] lsInvResult = (InvoiceResult[]) refResult.data;
        for (int i = 0; i < lsInvResult.length; i++) {
            InvoiceResult invResult = lsInvResult[i];
            if (invResult.Status == Result.SUCCESSFUL) {
                // this invoice pushed sucessfully
                // invResult.PartnerInvoiceID
                // invResult.PartnerInvoiceStringID
            } else {
                // failed
                // invResult.MessLog is error content
                throw new BusinessException(invResult.MessLog);
            }
        }
        return lsInvResult;
    }

    public InvoiceDataWS getInvoiceDataWS(Map<String, Object> payload) {
        String msg = null;

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);

        msg = remoteCmd.TransferData(CommandTypes.GetInvoiceDataWS, payload.get("id"), refResult, BkavConstant.RESULT_OBJECT);
        if (msg != null)
            throw new BusinessException(msg);

        return (InvoiceDataWS) refResult.data;
    }

    public Object getListInvoiceDataWSByDateRange(Map<String, Object> payload) {
        String msg = null;

        RefData refResult = new RefData();
        RemoteCommand remoteCmd = new RemoteCommand(partnerGUID, partnerToken);

        msg = remoteCmd.TransferData(CommandTypes.GetInvoiceDataWSByDateRange, payload.get("condition"), refResult, BkavConstant.RESULT_LIST);
        if (msg != null)
            throw new BusinessException(msg);

        return refResult.data;
    }

    public InvoiceWS prepareInvoiceWS(int commandType, InvoiceWS invoiceWS) {

        // Định dạng ngày theo định dạng yyyy-MM-dd
//        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
//        invoiceWS.InvoiceDate = dateFormat.format(invoiceWS.InvoiceDate);; // yyyy-MM-dd HH:mm:ss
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
                invoiceWS.OriginalInvoiceIdentify = "[1]_[C24TYY]_[0000001]"; break;
            case CommandTypes.CreateInvoiceAdjust:
                invoiceWS.InvoiceNo = 0;
                invoiceWS.InvoiceForm = "";
                invoiceWS.InvoiceSerial = "";
                invoiceWS.OriginalInvoiceIdentify = "[1]_[C24TYY]_[0000001]"; break;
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
        request.forEach(x -> {
            InvoiceDataWS invDataWS = new InvoiceDataWS();
            invDataWS.Invoice = prepareInvoiceWS(commandType, x.Invoice);
            invDataWS.ListInvoiceDetailsWS = prepareInvoiceDetailsWS(x.ListInvoiceDetailsWS);
            Date currentDate = new Date();
            String formattedDate = dateFormat.format(currentDate);
            invDataWS.PartnerInvoiceID = Long.parseLong(formattedDate);
            invDataWS.PartnerInvoiceStringID = x.PartnerInvoiceStringID;
            result.add(invDataWS);
        });

         return result;
    }
}
