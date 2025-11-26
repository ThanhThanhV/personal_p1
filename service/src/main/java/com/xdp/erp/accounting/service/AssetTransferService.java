package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AssetTransferDTO;
import com.xdp.erp.accounting.model.AssetTransfer;
import com.xdp.erp.accounting.repo.AssetTransferRepo;
//import com.xdp.erp.md.share.dto.AssetMassChangeDTO;
//import com.xdp.erp.md.share.dto.AssetTransferMassChangeDTO;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.request.oldMd.ApproveTransactionRequest;
import com.xdp.erp.md.share.dto.DocumentTypeDTO;
import com.xdp.erp.md.share.dto.InvoiceFormatLogDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
public class AssetTransferService {

    private final AssetTransferRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    public AssetTransferService(AssetTransferRepo repo, ErpMdModuleService erpMdModuleService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
    }

    public Page<Map<String, Object>> search(Long cid, String uid, String search, String assetIds, String assetGroupIds, Date fromTransferDate, Date toTransferDate,  Pageable pageable) {

        var assetIdsToQuery = new ArrayList<Long>();
        var assetGroupIdsToQuery = new ArrayList<Long>();

        for (String x : assetIds.split(",")) {
            assetIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : assetGroupIds.split(",")) {
            assetGroupIdsToQuery.add(Long.parseLong(x));
        }

        if (toTransferDate != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toTransferDate);
            c.add(Calendar.DATE, 1);
            toTransferDate = c.getTime();
        }

        var result = repo.search(cid, StringUtils.lowerCase(search), assetIdsToQuery, assetGroupIdsToQuery, fromTransferDate, toTransferDate, pageable);

        return result;
    }

    public AssetTransferDTO create(Long cid, String uid, AssetTransferDTO request) {
//        valid(cid, request);

        AssetTransfer obj = AssetTransfer.of(cid, uid, request);
        obj.setDocumentNumber(null);
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
//        obj.setTransactionHeaderStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        obj = repo.save(obj);
        DocumentTypeDTO document = null;
        if (request.getDocumentTypeId() != null) {
            document = erpMdModuleService.getDocumentTypeById(cid, uid, request.getDocumentTypeId());
        }
        if (document != null) {
            var invoiceFormatLog = new InvoiceFormatLogDTO();
            invoiceFormatLog.setHeaderTransId(obj.getId());
            invoiceFormatLog.setInvoiceFormatId(document.getInvoiceFormatId());
            InvoiceFormatLogDTO invoice = erpMdModuleService.createInvoiceFormatLog(cid, uid, invoiceFormatLog);
            if (invoice != null) {
                obj.setDocumentNumber(invoice.getNumberRange());
                repo.save(obj);
            }
        }
//        var asset = erpMdModuleService.getAssetById(cid, uid, request.getAssetId());
//        if (asset != null) {
//            asset.setAssetUserId(request.getNewAssetUserId());
//            asset.setInchargeUserId(request.getDestEmployeeId());
//            asset.setOrganizationId(request.getDestOrgId());
//            erpMdModuleService.putAssetDTOById(cid, uid, asset);
//        }
//        AssetTransferMassChangeDTO assetTransferMassChangeDTO = new AssetTransferMassChangeDTO();
//        assetTransferMassChangeDTO.setOrganizationId(request.getDestOrgId());
//        assetTransferMassChangeDTO.setBranchId(request.getDestBranchId());
//        assetTransferMassChangeDTO.setInchargeUserId(request.getDestEmployeeId());
//        assetTransferMassChangeDTO.setAssetUserId(request.getNewAssetUserId());
//        assetTransferMassChangeDTO.setUpdateBy(request.getUpdateBy());
//        erpMdModuleService.massChangeAssetTransfer(cid, uid, assetTransferMassChangeDTO, request.getAssetId());


        return obj.toDTO();
    }

    public AssetTransferDTO update(Long cid, String uid, Long id, AssetTransferDTO request) {
        AssetTransfer obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));
        MapperUtils.copyWithoutAudit(request, obj);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);
//        var asset = erpMdModuleService.getAssetById(cid, uid, request.getAssetId());
//        if (asset != null) {
//            asset.setAssetUserId(request.getNewAssetUserId());
//            asset.setInchargeUserId(request.getDestEmployeeId());
//            asset.setOrganizationId(request.getDestOrgId());
//            erpMdModuleService.putAssetDTOById(cid, uid, asset);
//        }

//        AssetTransferMassChangeDTO assetTransferMassChangeDTO = new AssetTransferMassChangeDTO();
//        assetTransferMassChangeDTO.setOrganizationId(request.getDestOrgId());
//        assetTransferMassChangeDTO.setBranchId(request.getDestBranchId());
//        assetTransferMassChangeDTO.setInchargeUserId(request.getDestEmployeeId());
//        assetTransferMassChangeDTO.setAssetUserId(request.getNewAssetUserId());
//        assetTransferMassChangeDTO.setUpdateBy(request.getUpdateBy());
//        erpMdModuleService.massChangeAssetTransfer(cid, uid, assetTransferMassChangeDTO, request.getAssetId());

        return obj.toDTO();
    }

    public AssetTransferDTO markDelete(Long cid, String uid, Long id) {
        AssetTransfer obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public AssetTransferDTO findByCompanyIdAndId(Long cid, String uid, Long id) {
        AssetTransfer obj = repo.findByCompanyIdAndId(cid, id).orElse(new AssetTransfer());
//        var result =
//        if (obj.getAssetId() != null) {
//            var asset = erpMdModuleService.getAssetById(cid, uid, obj.getAssetId());
//            if (asset != null) {
//                result.setNewAssetUserId(asset.getAssetUserId());
//            }
//        }

        return obj.toDTO();
    }

    public List<Map<String, Object>> list(Long cid, String uid) {
        return repo.list(cid);
    }


    public AssetTransferDTO changeStage(Long cid, String uid, ApproveTransactionRequest request) {
        Optional<AssetTransfer> obj = repo.findByIdAndCompanyIdAndStatus(request.getTransactionHeaderId(),cid,Constants.ENTITY_ACTIVE);
        if(obj.isEmpty()){
            throw new BusinessException("asset-transfer-not-found");
        }

        obj.get().setTransactionHeaderStage(request.getTransactionHeaderStage());
        AssetTransfer assetTransfer = repo.save(obj.get());

        if(request.getTransactionHeaderStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())){
            if(obj.get().getAssetId() == null){
                throw new BusinessException(errorMessage("asset-not-existed"));
            }

            var asset = erpMdModuleService.getAssetById(cid, uid, obj.get().getAssetId());
            if (asset != null) {
                asset.setAssetUserId(obj.get().getNewAssetUserId());
                asset.setInchargeUserId(obj.get().getDestEmployeeId());
                asset.setOrganizationId(obj.get().getDestOrgId());
                asset.setActivityCenterId(obj.get().getSegment01to());
                erpMdModuleService.putAssetDTOById(cid, uid, asset);
            }
        }

        return AssetTransfer.toDTO(assetTransfer);
    }

    public AssetTransferDTO createHcm(Long cid, String uid, AssetTransferDTO request) {
//        valid(cid, request);

        AssetTransfer obj = AssetTransfer.of(cid, uid, request);
        obj.setDocumentNumber(null);
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
//        obj.setTransactionHeaderStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        obj.setAppication("HCM");
        obj = repo.save(obj);
        if (request.getDocumentTypeId() != null) {
            var document = erpMdModuleService.getDocumentTypeById(cid, uid, request.getDocumentTypeId());
            if (document != null) {
                var invoiceFormatLog = new InvoiceFormatLogDTO();
                invoiceFormatLog.setHeaderTransId(obj.getId());
                invoiceFormatLog.setInvoiceFormatId(document.getInvoiceFormatId());
                InvoiceFormatLogDTO invoice = erpMdModuleService.createInvoiceFormatLog(cid, uid, invoiceFormatLog);
                if (invoice != null) {
                    obj.setDocumentNumber(invoice.getNumberRange());
                    repo.save(obj);
                }
            }
        }
//        var asset = erpMdModuleService.getAssetById(cid, uid, request.getAssetId());
//        if (asset != null) {
//            asset.setAssetUserId(request.getNewAssetUserId());
//            asset.setInchargeUserId(request.getDestEmployeeId());
//            asset.setOrganizationId(request.getDestOrgId());
//            erpMdModuleService.putAssetDTOById(cid, uid, asset);
//        }
//        AssetTransferMassChangeDTO assetTransferMassChangeDTO = new AssetTransferMassChangeDTO();
//        assetTransferMassChangeDTO.setOrganizationId(request.getDestOrgId());
//        assetTransferMassChangeDTO.setBranchId(request.getDestBranchId());
//        assetTransferMassChangeDTO.setInchargeUserId(request.getDestEmployeeId());
//        assetTransferMassChangeDTO.setAssetUserId(request.getNewAssetUserId());
//        assetTransferMassChangeDTO.setUpdateBy(request.getUpdateBy());
//        erpMdModuleService.massChangeAssetTransfer(cid, uid, assetTransferMassChangeDTO, request.getAssetId());


        return obj.toDTO();
    }
}
