package com.xdp.erp.accounting.service;
import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.dto.EREAccountDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.EREAccountRepo;
import com.xdp.erp.accounting.repo.EREAccountingDeclarationRepo;
import com.xdp.erp.accounting.request.CreateEREAccountingDeclarationDTO;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
public class EREAccountingDeclarationService {

    private final EREAccountingDeclarationRepo repo;

    private final EREAccountRepo ereAccountRepo;

    private final ErpMdModuleService erpMdModuleService;


    public EREAccountingDeclarationService(EREAccountingDeclarationRepo repo, EREAccountRepo ereAccountRepo, ErpMdModuleService erpMdModuleService) {
        this.repo = repo;
        this.ereAccountRepo = ereAccountRepo;
        this.erpMdModuleService = erpMdModuleService;
    }

    public CreateEREAccountingDeclarationDTO create(Long cid, String uid, CreateEREAccountingDeclarationDTO request) {

        var EREAccountingDeclarationDTO = EREAccountingDeclaration.toDTOFromCreateAccountingDeclaration(request);

        EREAccountingDeclaration obj = EREAccountingDeclaration.of(cid, uid, EREAccountingDeclarationDTO);

        Boolean existed = repo.findByCompanyIdAndAccDeclarationCodeIgnoreCaseAndStatus(cid, request.getAccDeclarationCode(), Constants.ENTITY_ACTIVE).isPresent();

        if (existed) {
            throw new BusinessException(errorMessage("duplicate-data-with-this-code"));
        }

        //validate account
        var listRequestAccount = new ArrayList<Long>();
        for (var account : request.getEREAccountDTOList()) {
            listRequestAccount.add(account.getAccountId());
        }
        var validEREAccount = ereAccountRepo.validCreateEREAccount(cid , listRequestAccount);
        if (validEREAccount.size() > 0) {
            throw new BusinessException(errorMessage("ere-account-is-existed"));
        }

        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus((EREAccountingDeclarationDTO.getStatus() == null ? Constants.ENTITY_ACTIVE : EREAccountingDeclarationDTO.getStatus()));
        obj = repo.save(obj);

        var result = CreateEREAccountingDeclarationDTO.ofFromEREAccountingDeclarationDTO(obj.toDTO());

        var listEREAccount = new ArrayList<EREAccountDTO>();

        for (var ereAccountDTO : request.getEREAccountDTOList()) {

            EREAccount ereAccount = EREAccount.of(cid, uid, ereAccountDTO);
            ereAccount.setCompanyId(cid);
            ereAccount.setCreateBy(uid);
            ereAccount.setUpdateBy(uid);
            ereAccount.setStatus(ereAccountDTO.getStatus() == null ? Constants.ENTITY_ACTIVE : ereAccountDTO.getStatus());
            ereAccount.setAccountingDeclarationId(obj.getId());

            ereAccount = ereAccountRepo.save(ereAccount);

            listEREAccount.add(ereAccount.toDTO());
            result.setEREAccountDTOList(listEREAccount);

        }
        return result;
    }

    public CreateEREAccountingDeclarationDTO update(Long cid, String uid, Long id, CreateEREAccountingDeclarationDTO request) {

        Optional<EREAccountingDeclaration> optional = repo.findByCompanyIdAndAccDeclarationCodeIgnoreCaseAndStatus(cid, request.getAccDeclarationCode(), Constants.ENTITY_ACTIVE);
        if (optional.isPresent() && !Objects.equals(id, optional.get().getId())) {
            throw new BusinessException(errorMessage("duplicate-data-with-this-code"));
        }



        EREAccountingDeclaration obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));
        MapperUtils.copyWithoutAudit(request, obj);

        if (request.getStatus().equals(Constants.ENTITY_INACTIVE)) {
            var validUsingExRateEvaluate = repo.validUsingExRateEvaluate(cid, id);
            if (validUsingExRateEvaluate.size() > 0) {
                throw new BusinessException(errorMessage("ere-accounting-declaration-is-using"));
            }
        }

        //validate account
        var listUpdateAccount = new ArrayList<Long>();
        for (var account : request.getEREAccountDTOList()) {
            listUpdateAccount.add(account.getAccountId());
        }
        var validEREAccount = ereAccountRepo.validUpdateEREAccount(cid,id,listUpdateAccount);
        if (validEREAccount.size() > 0) {
            throw new BusinessException(errorMessage("ere-account-is-existed"));
        }

        var result = CreateEREAccountingDeclarationDTO.ofFromEREAccountingDeclarationDTO(obj.toDTO());

        var listRequestAccount = new ArrayList<Long>();

        for (var account : request.getEREAccountDTOList()) {
            listRequestAccount.add(account.getAccountId());
        }
        var listInactiveAccount = ereAccountRepo.getEREAccountToInactive(cid, id ,listRequestAccount);

        for (var account : listInactiveAccount) {
            account.setUpdateBy(uid);
            account.setStatus(Constants.ENTITY_INACTIVE);
            ereAccountRepo.save(account);
        }

        var listAccountResult = new ArrayList<EREAccountDTO>();
        for (var account : listRequestAccount) {
            var existAccount = ereAccountRepo.findByCompanyIdAndAccountingDeclarationIdAndAccountIdAndStatus(cid, id, account, Constants.ENTITY_ACTIVE).orElse(new EREAccount());
            if (existAccount.isNew()) {
                existAccount.setCompanyId(cid);
                existAccount.setCreateBy(uid);
                existAccount.setUpdateBy(uid);
                existAccount.setStatus(Constants.ENTITY_ACTIVE);
                existAccount.setAccountId(account);
                existAccount.setAccountingDeclarationId(id);
                ereAccountRepo.save(existAccount);
                listAccountResult.add(existAccount.toDTO());
            }
        }

        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        result.setEREAccountDTOList(listAccountResult);

        return result;
    }


    public List<CreateEREAccountingDeclarationDTO> getList(Long cid) {

        var result = new ArrayList<CreateEREAccountingDeclarationDTO>();

        var EREAccountingDeclaration = repo.listAll(cid);

        for (var obj : EREAccountingDeclaration) {

            var item = CreateEREAccountingDeclarationDTO.ofFromEREAccountingDeclarationDTO(obj.toDTO());

            var ereAccounts = ereAccountRepo.findByCompanyIdAndAccountingDeclarationIdAndStatus(cid, obj.getId(), Constants.ENTITY_ACTIVE);

            var listAccount = ereAccounts.stream().map(EREAccount::toAccountDTO).collect(Collectors.toList());

            item.setEREAccountDTOList(listAccount);

            result.add(item);
        }

        return result;
    }

    public Page<Map<String, Object>> search(Long cid, String uid, String search, Pageable pageable) {
        List<AccountDTO> accounts= new ArrayList<>();
        List<EREAccount> accountsId = new ArrayList<>();
        var result = repo.search(cid, search, pageable);
        List<Map<String, Object>> modifiedResult = new ArrayList<>();
        for( Map<String, Object> item : result) {
            Long id = Long.parseLong(item.get("id").toString());
            accountsId = ereAccountRepo.getListEREAccount(cid, id);
            Set<Long> resultAccountsId = accountsId.stream()
                    .map(EREAccount::getAccountId)
                    .collect(Collectors.toSet());
            accounts = erpMdModuleService.listAccountByIds(cid, uid, resultAccountsId);
            String accountsCode = accounts.stream()
                    .map(AccountDTO::getAccountCode)
                    .collect(Collectors.joining(","));
            Map<String, Object> copyItem = new HashMap<>(item);
            copyItem.put("accountsCode", accountsCode);
            modifiedResult.add(copyItem);
        }
        return new PageImpl<>(modifiedResult, result.getPageable(), modifiedResult.size());
    }

    public CreateEREAccountingDeclarationDTO getById(Long cid, Long id) {

        EREAccountingDeclaration obj = repo.findByCompanyIdAndId(cid, id).orElse(new EREAccountingDeclaration());

        if (obj.isNew()) {
            throw new BusinessException(errorMessage("Item-not-found"));

        }

        var listAccount = new ArrayList<EREAccountDTO>();

        var ereAccountsList = ereAccountRepo.findByCompanyIdAndAccountingDeclarationIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var account : ereAccountsList) {
            listAccount.add(account.toDTO());
        }

        var result = CreateEREAccountingDeclarationDTO.ofFromEREAccountingDeclarationDTO(obj.toDTO());
        result.setEREAccountDTOList(listAccount);

        return result;
    }

    public Boolean existsByCoaId (Long cid, String uid, Long coaId){
        return repo.existsByCoaId(cid, coaId, Constants.ENTITY_ACTIVE);
    }

//    public Object ListExport(Long cid, String uid, String attachment, MultipartFile file, String type) throws Exception {
//        attachment = attachment.replaceAll("[\\[\\]\\s]", "");
//        String[] parts = attachment.split(",");
//
//        List<Long> ids = Arrays.stream(parts)
//                .map(Long::parseLong)
//                .collect(Collectors.toList());
//
//        if (ids == null || ids.isEmpty()) {
//            throw new BusinessException("id-not-found");
//        }
//        var result = repo.findAllByCompanyIdAndIds(cid, ids);
//
//        var listCoa = repo.findAllCOAByCompanyId(cid);
//
//        var listAccount = repo.findAllAccountByCompanyId(cid);
//
//        var listEREAccount = ereAccountRepo.findAllByCompanyId(cid);
//
//        List<Map<String, Object>> modifiedResult = new ArrayList<>();
//
//        for (Map<String, Object> objectMap : result) {
//            Map<String, Object> modifiableMap = new HashMap<>(objectMap);
//
//            Object currencyId = modifiableMap.get("coaId");
//            for (Map<String, Object> t : listCoa) {
//                Object id = t.get("id");
//
//                if (id != null && currencyId != null) {
//                    if (Long.valueOf(id.toString()).equals(Long.valueOf(currencyId.toString()))) {
//                        modifiableMap.put("coaCode", t.get("coa_code"));
//                        break;
//                    }
//                }
//            }
//
//            Object postingAccountId = modifiableMap.get("postingAccountId");
//            for (Map<String, Object> t : listAccount) {
//                Object id = t.get("id");
//
//                if (id != null && postingAccountId != null) {
//                    if (Long.valueOf(id.toString()).equals(Long.valueOf(postingAccountId.toString()))) {
//                        modifiableMap.put("postingAccountCode", t.get("account_code"));
//                        break;
//                    }
//                }
//            }
//            Object reEvaluateAccountId = modifiableMap.get("reEvaluateAccountId");
//            for (Map<String, Object> t : listAccount) {
//                Object id = t.get("id");
//
//                if (id != null && reEvaluateAccountId != null) {
//                    if (Long.valueOf(id.toString()).equals(Long.valueOf(reEvaluateAccountId.toString()))) {
//                        modifiableMap.put("reEvaluateAccountCode", t.get("account_code"));
//                        break;
//                    }
//                }
//            }
//
//            Long exchangeRateTypeId = (Long) modifiableMap.get("exchangeRateTypeId");
//            if (exchangeRateTypeId != null) {
//                switch (exchangeRateTypeId.intValue()) {
//                    case 1:
//                        modifiableMap.put("exchangeRateType", "Tỉ giá mua vào");
//                        break;
//                    case 2:
//                        modifiableMap.put("exchangeRateType", "Tỉ giá bán ra");
//                        break;
//                    case 3:
//                        modifiableMap.put("exchangeRateType", "Tỉ giá bình quân");
//                        break;
//                    case 4:
//                        modifiableMap.put("exchangeRateType", "Tỉ giá tham chiếu");
//                        break;
//                }
//            }
//
//            Integer status = (Integer) modifiableMap.get("status");
//            if (status != null) {
//                modifiableMap.put("statusTex", status.equals(1) ? "Hoạt động" : "Không hoạt động");
//            }
//
//            Long id = (Long) modifiableMap.get("id");
//            for (Map<String, Object> ereAccount : listEREAccount) {
//                if (ereAccount.get("accountingDeclarationId").equals(id)) {
//                    Object accountId = ereAccount.get("accountId");
//                    for (Map<String, Object> account : listAccount) {
//                        System.out.println(account.get("id"));
//                        System.out.println(accountId);
//                        if (Long.valueOf(account.get("id").toString()).equals(Long.valueOf(accountId.toString()))) {
//                            modifiableMap.put("accountCode", account.get("account_code"));
//                            break;
//                        }
//                    }
//                    break;
//                }
//            }
//
//            modifiedResult.add(modifiableMap);
//        }
//        for (int i = 0; i < result.size(); i++) {
//            result.set(i, modifiedResult.get(i));
//        }
//
//        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
//
//        return ListEREAccountingDeclarationExport(cid, uid, file, listDataFieldsTemplate, result, type);
//    }


    public ResponseEntity ListEREAccountingDeclarationExport(Long cid, String uid, MultipartFile file, Map<String, Object> listDataFieldsTemplate, Object result, String type) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception ex) {
                System.out.println(ex);
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0); // Lấy sheet đầu tiên, bạn có thể thay đổi nếu cần
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }

            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = (List<Map<String, Object>>) result;
        //tao format ListExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();
        //ten trung voi ten sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        //tao style cho sheet
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);
        // tao cac cot
        // cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = new LinkedList<>();

        //custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);
        //custom style align giua
        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);

        listHeader.add(new ExcelHeader("statusTex", ConstantsAccounting.getLocalisedText("status-tex"), styleAlignLeft));
        listHeader.add(new ExcelHeader("accDeclarationCode", ConstantsAccounting.getLocalisedText("acc-declaration-code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("accDeclarationName", ConstantsAccounting.getLocalisedText("acc-declaration-name"), styleAlignLeft));
        listHeader.add(new ExcelHeader("coaCode", ConstantsAccounting.getLocalisedText("coa-code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("accountCode", ConstantsAccounting.getLocalisedText("account-is-evaluated"), styleAlignLeft));
        listHeader.add(new ExcelHeader("postingAccountCode", ConstantsAccounting.getLocalisedText("posting-account-code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("reEvaluateAccountCode", ConstantsAccounting.getLocalisedText("re-evaluate-account-Code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("exchangeRateType", ConstantsAccounting.getLocalisedText("exchange-rate-type"), styleAlignLeft));
        listHeader.add(new ExcelHeader("description", ConstantsAccounting.getLocalisedText("description"), styleAlignLeft));


        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(listResult.stream().map(r -> {
            ExcelRow row = new ExcelRow();
            row.setData(r);
            return row;
        }).collect(Collectors.toList()));

        List<ExcelSheet> excelSheets = List.of(excelSheet);
        //goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        if(type.trim().equals("pdf")){
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        }
        else if(type.trim().equals("excel")){
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        }
        else {
            throw  new BusinessException("type note found");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if(type.trim().equals("pdf")){
            headers.setContentDispositionFormData("attachment", "example.pdf");
        }
        else if(type.trim().equals("excel")){
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }
}
