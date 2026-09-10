package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.CoElementDetailRepo;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.request.CoCostdeprReq;
import com.xdp.erp.accounting.share.dto.GlTransDetailsDTO;
import com.xdp.erp.accounting.share.dto.GlTransDetailsSegmentDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;




import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;


@Service
@Transactional
public class GlTransDetailsService {
    private final GlTransDetailsRepo repo;

    private final CoElementRepo coElementRepo;

    private final CoElementDetailRepo coElementDetailRepo;

    public GlTransDetailsService(GlTransDetailsRepo repo, CoElementRepo coElementRepo, CoElementDetailRepo coElementDetailRepo) {
        this.repo = repo;
        this.coElementRepo = coElementRepo;
        this.coElementDetailRepo = coElementDetailRepo;
    }

    /** create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public GlTransDetailsDTO create(Long cid, String uid, GlTransDetailsDTO request) {
//        valid(cid, request);

        GlTransDetails obj = GlTransDetails.of(cid, uid, request);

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

    public GlTransDetailsDTO update(Long cid, String uid, Long id, GlTransDetailsDTO request) {
//        valid(cid, request);
        GlTransDetails obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        MapperUtils.copyWithoutAudit(request, obj);
        obj.setCompanyId(cid);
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

    public GlTransDetailsDTO markDelete(Long cid, String uid, Long id) {
        GlTransDetails obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public GlTransDetailsDTO findByCompanyIdAndId(Long cid, Long id) {
        GlTransDetails obj = repo.findByCompanyIdAndId(cid, id).orElse(new GlTransDetails());
        return obj.toDTO();
    }

    public List<GlTransDetailsDTO> listByGlTransHeaderId(Long cid, Long transactionHeaderId) {
        List<GlTransDetails> items = repo.findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, transactionHeaderId, Constants.ENTITY_ACTIVE);
        if (items.isEmpty()) {
            return new ArrayList<>();
        }

        List<Long> itemIds = items.stream().map(GlTransDetails::getId).collect(Collectors.toList());

        Map<Long, CoElement> coElementByItemId = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds).stream()
                .collect(Collectors.toMap(CoElement::getTransactionItemId, Function.identity(), (a, b) -> a));

        List<Long> coElementIds = coElementByItemId.values().stream().map(CoElement::getId).collect(Collectors.toList());

        Map<Long, List<GlTransDetailsSegmentDTO>> segmentsByCoElementId = coElementIds.isEmpty()
                ? Collections.emptyMap()
                : coElementDetailRepo.findByCompanyIdAndCoElementIdInAndType(cid, coElementIds, ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v())
                .orElse(new ArrayList<>()).stream()
                .collect(Collectors.groupingBy(CoElementDetail::getCoElementId,
                        Collectors.mapping(CoElementDetail::toDTOTrans, Collectors.toList())));

        var result = new ArrayList<GlTransDetailsDTO>(items.size());
        for (var item : items) {
            var co = coElementByItemId.get(item.getId());
            if (co != null) {
                List<GlTransDetailsSegmentDTO> coElementDetailDTOS = segmentsByCoElementId.getOrDefault(co.getId(), Collections.emptyList());
                result.add(GlTransDetails.setSegment(item, co, coElementDetailDTOS));
            } else {
                result.add(item.toDTO());
            }
        }
        return result;
    }

    public List<GlTransDetailsDTO> getAll(Long cid, Integer status) {

        List<GlTransDetails> items = repo.getAll(cid, status);

        var result = new ArrayList<GlTransDetailsDTO>();

        for (var item : items) {
            result.add(item.toDTO());
        }

        return result;
    }

    public Long countByAccountId(Long id, Long accountId) {
        Long count = repo.countByAccountId(id, accountId);
        return count;
    }


//    public Object exportListByGlTransHeaderId(Long cid, String uid, Long glTransHeaderId, MultipartFile file, String type) throws Exception {
//        var result = listByGlTransHeaderId(cid, glTransHeaderId);
//        List<Map<String, Object>> resultMapList = new ArrayList<>();
//        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
//        var listAccount = repo.findAllAccountByCompanyId(cid);
//        final BigDecimal[] totalDebit = {new BigDecimal(0)};
//        final BigDecimal[] totalCredit = {new BigDecimal(0)};
//        resultMapList = result.stream().map(dto -> {
//            Map<String, Object> map = new HashMap<>();
//            map.put("id", dto.getId());
//            map.put("glTransHeaderId", dto.getGlTransHeaderId());
//            map.put("accountId", dto.getAccountId());
//            map.put("recordType", dto.getRecordType());
//            map.put("transactionAmount", formatAmount(dto.getTransactionAmount()));
//            map.put("localAmount", formatAmount(dto.getLocalAmount()));
//            map.put("description", dto.getDescription());
//            map.put("referenceItemId", dto.getReferenceItemId());
//            map.put("segment01", dto.getSegment01());
//            map.put("segment02", dto.getSegment02());
//            map.put("segment03", dto.getSegment03());
//            map.put("segment04", dto.getSegment04());
//            map.put("segment05", dto.getSegment05());
//            map.put("segment06", dto.getSegment06());
//            map.put("segment07", dto.getSegment07());
//            map.put("segment08", dto.getSegment08());
//            map.put("segment09", dto.getSegment09());
//            map.put("segment10", dto.getSegment10());
//            map.put("taxId", dto.getTaxId());
//            map.put("isTax", dto.getIsTax());
//            map.put("createDate", dto.getCreateDate());
//            if (dto.getRecordType() == 1) {
//                map.put("debit", dto.getTransactionAmount().abs());
//                totalDebit[0] = totalDebit[0].add(dto.getTransactionAmount().abs());
//            }
//            if (dto.getRecordType() == 2) {
//                map.put("credit", dto.getTransactionAmount().abs());
//                totalCredit[0] = totalCredit[0].add(dto.getTransactionAmount().abs());
//            }
//
//            listDataFieldsTemplate.put("createDate", dto.getCreateDate());
//            listDataFieldsTemplate.put("createBy", dto.getCreateBy());
//
//            for (Map<String, Object> account : listAccount) {
//                if (account.get("id") != null && dto.getAccountId() != null) {
//                    if (dto.getAccountId().equals(Long.valueOf(account.get("id").toString()))) {
//                        map.put("accountCode", account.get("account_code"));
//                        break;
//                    }
//                }
//            }
//
//            return map;
//        }).collect(Collectors.toList());
//
//        if (result != null && !result.isEmpty()) {
//            Map<String, Object> lastObject = new HashMap<>();
//            lastObject.put("description", "tổng cộng");
//            lastObject.put("debit", totalDebit[0]);
//            lastObject.put("credit", totalCredit[0]);
//            resultMapList.add(lastObject);
//        }
//
//        return listByGlTransHeaderIdExport(cid, uid, file, resultMapList, listDataFieldsTemplate, type);
//    }


    public ResponseEntity listByGlTransHeaderIdExport(Long cid, String uid, MultipartFile file, List<Map<String, Object>> resultMapList, Map<String, Object> listDataFieldsTemplate, String type) throws Exception {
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

        List<Map<String, Object>> listResult = resultMapList;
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

        listHeader.add(new ExcelHeader("accountCode", ConstantsAccounting.getLocalisedText("account-code")));
        listHeader.add(new ExcelHeader("description", ConstantsAccounting.getLocalisedText("description")));
        listHeader.add(new ExcelHeader("debit", ConstantsAccounting.getLocalisedText("debit")));
        listHeader.add(new ExcelHeader("credit", ConstantsAccounting.getLocalisedText("credit")));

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

        if (type.trim().equals("pdf")) {
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        } else if (type.trim().equals("excel")) {
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        } else {
            throw new BusinessException(Constants.ValidationCode.type_not_found);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if (type.trim().equals("pdf")) {
            headers.setContentDispositionFormData("attachment", "example.pdf");
        } else if (type.trim().equals("excel")) {
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    private String formatAmount(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');

        String pattern = "#,##0";
        DecimalFormat decimalFormat = new DecimalFormat(pattern, symbols);

        String result = decimalFormat.format(amount);
        return result;
    }

    public List<GlTransDetailsDTO> coCostDepr(Long cid, CoCostdeprReq request) {
        var list = repo.getByPeriodIdAndAccountIdsAndTransactionStage(cid, request.getAccountIds(), request.getPeriodId(), Constants.TRANSACTION_HEADER_STATUS.approved.v());
        var ids = list.stream().map(o -> o.getId()).collect(Collectors.toList());
        var coes = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, ids);
        var dtos = list.stream().map(o -> o.toDTO()).collect(Collectors.toList());
        List<GlTransDetailsDTO> rs = new ArrayList<>();
        for (GlTransDetailsDTO item : dtos) {
            var co = coes.stream().filter(o -> o.getTransactionItemId().equals(item.getId())).findFirst().orElse(null);
            if (co != null && (co.getItemId() != null || co.getActivityCenterId() != null)) {
                item.setItemId(co.getItemId());
                item.setActivityCenterId(co.getActivityCenterId());
                rs.add(item);
            }
        }
        return rs;
    }

    @Transactional
    public List<GlTransDetails> convertItemId(Long cid) {
        // 1. Lấy tất cả bản ghi và sắp xếp
        List<GlTransDetails> oldRecords = repo.findByCompanyId(cid);

        if (oldRecords.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, GlTransDetails> glTransDetailsMap = oldRecords.stream()
                .filter(x -> x.getOldId() != null)
                .collect(Collectors.toMap(GlTransDetails::getOldId, x -> x));
        if (glTransDetailsMap.isEmpty()) return Collections.emptyList();

        List<GlTransDetails> updates = new ArrayList<>();
        oldRecords.forEach(glTransDetails -> {
            GlTransDetails gl = glTransDetailsMap.get(glTransDetails.getReferenceItemId());
            if (gl != null) {
                glTransDetails.setReferenceItemId(glTransDetails.getId()); // update lại id
                updates.add(glTransDetails);
            }
        });

        return repo.saveAll(updates);
    }

    @Transactional
    public List<GlTransDetails> updateId(Long cid) {
        // 1. Lấy tất cả bản ghi và sắp xếp
        List<GlTransDetails> oldRecords = repo.findByCompanyId(cid).stream()
                .sorted(Comparator.comparing(GlTransDetails::getId))
                .collect(Collectors.toList());

        if (oldRecords.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. Tính base_id
        Long baseId = (oldRecords.get(0).getId() / 1000000) * 1000000;

        // 3. Tạo danh sách entity mới với id mới
        List<GlTransDetails> newRecords = new ArrayList<>();
        for (int i = 0; i < oldRecords.size(); i++) {
            GlTransDetails oldRecord = oldRecords.get(i);
            // Tạo entity mới
            GlTransDetails newRecord = MapperUtils.copy(oldRecord, new GlTransDetails(), "id");
            if (newRecord.getVersion() == null) {
                newRecord.setVersion(0L);
            }
            newRecord.setOldId(oldRecord.getId());
            newRecords.add(newRecord);
        }

        // 4. Xóa các bản ghi cũ
        repo.deleteAll(oldRecords);
        repo.flush(); // Đảm bảo xóa xong

        // 5. Lưu các bản ghi mới
        return repo.saveAll(newRecords);
    }
}
