//package com.xdp.erp.accounting.service;
//
//import com.xdp.erp.md.share.dto.ItemDTO;
//import com.xdp.lib.exceptions.BusinessException;
//import org.apache.commons.lang3.ObjectUtils;
//import org.apache.poi.ss.usermodel.*;
//import org.springframework.stereotype.Service;
//import org.springframework.web.multipart.MultipartFile;
//import org.apache.poi.xssf.usermodel.XSSFWorkbook;
//
//import java.io.IOException;
//import java.io.InputStream;
//import java.util.ArrayList;
//import java.util.Iterator;
//import java.util.List;
//
//@Service
//public class ImportItemService {
//    public List<ItemDTO> importItem(Long cid, String uid, MultipartFile file) throws IOException {
//        if (file.isEmpty()) {
//            throw new BusinessException("file-can-not-be-empty");
//        }
//
//        List<ItemDTO> itemDTOS = new ArrayList<>();
//        try (InputStream excelFile = file.getInputStream()) {
//            Workbook workbook = new XSSFWorkbook(excelFile);
//            Sheet datatypeSheet = workbook.getSheetAt(0);
//
//            // Khởi tạo DataFormatter để xử lý dữ liệu từ các ô
//            DataFormatter formatter = new DataFormatter();
//
//            Iterator<Row> iterator = datatypeSheet.iterator();
//            // Bỏ qua hàng đầu tiên (coi là tiêu đề)
//            if (iterator.hasNext()) {
//                iterator.next();
//            }
//
//            while (iterator.hasNext()) {
//                Row currentRow = iterator.next();
//                ItemDTO itemDTO = new ItemDTO();
//                Iterator<Cell> cellIterator = currentRow.cellIterator();
//
//                int cellIdx = 0;
//                while (cellIterator.hasNext()) {
//                    Cell currentCell = cellIterator.next();
//                    String value = formatter.formatCellValue(currentCell);
//
//                    try {
//                        switch (cellIdx) {
//                            case 0:
//                                itemDTO.setAdditionalDescription(value);
//                                break;
//                            case 1:
//                                itemDTO.setClassValuationId(Long.parseLong(value));
//                                break;
//                            case 2:
//                                itemDTO.setColor(value);
//                                break;
//                            case 3:
//                                itemDTO.setDescription(value);
//                                break;
//                            case 4:
//                                itemDTO.setIsLot(Boolean.parseBoolean(value));
//                                break;
//                            case 5:
//                                itemDTO.setIsManagement(Boolean.parseBoolean(value));
//                                break;
//                            case 6:
//                                itemDTO.setItemCode(value);
//                                break;
//                            case 7:
//                                itemDTO.setItemGroupId(Long.parseLong(value));
//                                break;
//                            case 8:
//                                itemDTO.setItemName(value);
//                                break;
//                            case 9:
//                                itemDTO.setItemTypeId(Long.parseLong(value));
//                                break;
//                            case 10:
//                                itemDTO.setMaterial(value);
//                                break;
//                            case 11:
//                                itemDTO.setSize(value);
//                                break;
//                            case 12:
//                                itemDTO.setState(value);
//                                break;
//                            case 13:
//                                itemDTO.setStoreDays(Integer.parseInt(value));
//                                break;
//                            case 14:
//                                itemDTO.setTypePrice(Integer.parseInt(value));
//                                break;
//                            case 15:
//                                itemDTO.setWeight(value);
//                                break;
//                            case 16:
//                                itemDTO.setItemCategoryId(Long.parseLong(value));
//                                break;
////                            case 17:
////                                itemDTO.setRemId(Long.parseLong(value));
////                                break;
//                            default:
//                                break;
//                        }
//                    } catch (NumberFormatException e) {
//                        System.out.println("Lỗi khi chuyển đổi giá trị: " + value);
//                    }
//                    cellIdx++;
//                }
//                if (!ObjectUtils.isEmpty(itemDTO.getItemCode())) {
//                    itemDTOS.add(itemDTO);
//                }
//            }
//            workbook.close();
//
//        } catch (IOException | RuntimeException e) {
//            e.printStackTrace();
//            System.out.println("Có lỗi xảy ra: " + e.getMessage());
//        }
//
//        return itemDTOS;
//    }
//
//}
//
//
//
//
//
////package com.xdp.erp.accounting.service;
////
////import com.xdp.erp.accounting.dto.ExtendAccountDTO;
////import com.xdp.erp.accounting.dto.ExtendTransCoaDTO;
////import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
////import com.xdp.erp.accounting.dto.oldMd.GlTransHeaderDTO;
////import com.xdp.erp.accounting.model.GlTransHeader;
////import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
////import com.xdp.erp.accounting.request.oldMd.CreateGlTransHeader;
////import com.xdp.erp.md.share.dto.*;
////import com.xdp.erp.md.share.utils.Constants;
////import com.xdp.lib.utils.MapperUtils;
////import lombok.RequiredArgsConstructor;
////import org.apache.commons.lang3.ObjectUtils;
////import org.apache.poi.hssf.usermodel.HSSFWorkbook;
////import org.apache.poi.ss.usermodel.*;
////import org.apache.poi.xssf.usermodel.XSSFWorkbook;
////import org.slf4j.Logger;
////import org.springframework.core.io.ByteArrayResource;
////import org.springframework.http.ResponseEntity;
////import org.springframework.stereotype.Service;
////import org.springframework.web.multipart.MultipartFile;
////
////import java.io.IOException;
////import java.io.InputStream;
////import java.math.BigDecimal;
////import java.util.*;
////import java.util.concurrent.CountDownLatch;
////import java.util.concurrent.ExecutionException;
////import java.util.concurrent.ExecutorService;
////import java.util.concurrent.Future;
////import java.util.stream.Collectors;
////
////import static com.xdp.erp.accounting.utils.ExcelCommon.*;
////import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;
////
////@Service
////@RequiredArgsConstructor
////public class ImportItemService {
////    //dùng để ghi lại các tin nhắn, lỗi và thông tin khác
////    private final Logger logger = org.slf4j.LoggerFactory.getLogger(ImportItemService.class);
////
////    //Định nghĩa Header và danh sách các trường dữ liệu
////    private static final String[] HEADERS_IMPORT_TRANSACTION_HEADERS = {"id","approved_by",
////            "approved_date","description","doc_date","document_type_id",
////            "edit_from_id","exchange_rate","exchange_rate_id", "fiscal_year_id","from_currency_id","func_id","func_type",
////            "module_id","period_id","posting_date","posting_type","reference_document", "sale_person_id",
////            "sob_id","transaction_stage","transaction_type_id"};
////
////    //Định nghĩa Header và danh sách các trường dữ liệu
////    private static final String[] HEADERS_IMPORT_TRANSACTION_DETAILS = {"id","account_id",
////            "description","gl_trans_header_id","local_amount","record_type","transaction_amount","reference_item_id",
////            "segment01", "segment02", "segment03", "segment04", "segment05", "segment06",
////            "segment07", "segment08", "segment09", "segment10"};
////
////    //Định nghĩa Header và danh sách các trường dữ liệu
////    private static final String[] IMPORT_ITEM = {"id","additional_description",
////            "class_valuation_id","color","description","is_lot","is_management","item_code",
////            "segment01", "segment02", "segment03", "segment04", "segment05", "segment06",
////            "segment07", "segment08", "segment09", "segment10"};
////
////
////
////    //Tên Sheet
////    private static final String HEADER_SHEET_NAME = "gl_trans_header";
////
////    //Tên Sheet
////    private static final String DETAIL_SHEET_NAME = "gl_trans_details";
////
////
////    private static final String ITEM_SHEET_NAME = "items";
////
////
////    private final GlTransHeaderService glTransHeaderService;
////
////    private final ErpMdModuleService erpMdModuleService;
////
////    private final ExecutorService executorService;
////
////    private final GlTransHeaderRepo glTransHeaderRepo;
////
////    private final ImportLogService importLogService;
////
////
////    public void handleImportGlTrans(Long cid, String uid, MultipartFile inputFile) throws IOException, ExecutionException, InterruptedException {
////        // ghi lại thời gian bắt đầu của quá trình nhập
////        logger.info("Start import transaction at {}", System.currentTimeMillis());
////
////        // gọi importTransGL để nhập tiêu đề
////        List<GlTransHeaderDTO> glTransHeaderDTOS = importTransGL(cid, uid, inputFile);
////        logger.info("Import gl transaction done at {}", System.currentTimeMillis());
////
////        // gọi importTransDetailGl để nhập chi tiết
////        List<GlTransDetailsDTO> glTransDetailsDTOS = importTransDetailGl(cid, uid, inputFile);
////        logger.info("Import gl detail done at {}", System.currentTimeMillis());
////
////        //Get all md data
////        logger.info("Get all md data at {}", System.currentTimeMillis());
////
////        //Lấy toàn bộ Dữ liệu
////        List<DocumentTypeDTO> documentTypeDTOS = erpMdModuleService.getAllDocumentType(cid, uid);
////        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
////        Long fromCurrency = baseExchangeRate.getFromCurrency();
////        List<ExtendPeriodDTO> extendPeriodDTOS = erpMdModuleService.getAllPeriod(cid, uid);
////        List<ExtendTransCoaDTO> transCoaDTOS = erpMdModuleService.getAllExtendTransCoa(cid, uid);
////        List<ExtendAccountDTO> extendAccountDTOS = erpMdModuleService.getAllExtendAccount(cid, uid);
////        ExtendSalePersonDTO salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
////        Set<Long> accountRevenueCost = getAccountIdsByType(extendAccountDTOS, Constants.ACCOUNT_TYPE_REVENUE_COST);
////        Set<Long> accountExpense = getAccountIdsByType(extendAccountDTOS, Constants.ACCOUNT_TYPE_EXPENSE_ITEM);
////
////        logger.info("Get all md done at {}", System.currentTimeMillis());
////
////        Map<Long, Long> glIdMap = new HashMap<>();
////
////        // lặp qua danh sách các tiêu đề giao dịch và tạo các transaction GL bằng cách gọi hàm createGLTrans().
////        // Mỗi tiêu đề này được chuyển đổi thành đối tượng CreateGlTransHeader,
////        // sau đó các chi tiết giao dịch được kết hợp với mỗi tiêu đề trước khi tạo.
////        List<CreateGlTransHeader> createGlTransHeaders = new ArrayList<>();
////
////        logger.info("Starting create gl at {}", System.currentTimeMillis());
////        for (GlTransHeaderDTO glTransHeaderDTO : glTransHeaderDTOS) {
////            CreateGlTransHeader createGlTransHeader = MapperUtils.map(glTransHeaderDTO, CreateGlTransHeader.class);
////            List<GlTransDetailsDTO> items = glTransDetailsDTOS.stream().filter(dt -> dt.getGlTransHeaderId().equals(glTransHeaderDTO.getId()))
////                    .collect(Collectors.toList());
////            createGlTransHeader.setItems(items);
////
////            DocumentTypeDTO documentTypeDTO = documentTypeDTOS.stream().filter(dt -> dt.getId().equals(glTransHeaderDTO.getDocumentTypeId()))
////                    .findFirst().orElse(new DocumentTypeDTO());
////            createGlTransHeader.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());
////
////            createGlTransHeaders.add(createGlTransHeader);
////        }
////
////
////        //sử dụng ExecutorService để quản lý các luồng song song khi tạo các giao dịch
////        // Mỗi giao dịch được tạo trong một luồng riêng biệt
////        // và CountDownLatch được sử dụng để đợi cho đến khi tất cả các luồng kết thúc
////        CountDownLatch latch = new CountDownLatch(createGlTransHeaders.size());
////        for (CreateGlTransHeader createGlTransHeader : createGlTransHeaders) {
////            Future<Long> createdTransGL = executorService.submit(() ->  createGLTrans(cid, uid, createGlTransHeader,
////                    fromCurrency, extendPeriodDTOS, transCoaDTOS, extendAccountDTOS,
////                    salePersonDTO, accountRevenueCost, accountExpense, glIdMap));
////            latch.countDown();
////            glIdMap.put(createGlTransHeader.getId(), createdTransGL.get());
////        }
////        logger.info("End create gl at {}", System.currentTimeMillis());
////
////        try {
////            latch.await();
////            // All tasks are completed at this point
////            //cập nhật các tiêu đề giao dịch GL nếu cần
////            onLoopFinished(glIdMap);
////        } catch (InterruptedException e) {
////            // Handle the interruption if needed
////        }
////    }
////    private void onLoopFinished(Map<Long, Long> glIdMap) {
////        // The function to be triggered when the loop is finished
////        Set<Long> createdGlIds = new HashSet<>(glIdMap.values());
////        List<GlTransHeader> glTransHeaders = glTransHeaderService.getByListIds(createdGlIds);
////        glTransHeaders.forEach(gl -> {
////            if (gl.getEditFromId() != null) {
////                gl.setEditFromId(glIdMap.get(gl.getEditFromId()));
////                glTransHeaderRepo.save(gl);
////            }
////        });
////    }
////    private Long createGLTrans(Long cid, String uid, CreateGlTransHeader createGlTransHeader,
////                               Long fromCurrency,
////                               List<ExtendPeriodDTO> extendPeriodDTOS,
////                               List<ExtendTransCoaDTO> transCoaDTOS,
////                               List<ExtendAccountDTO> extendAccountDTOS,
////                               ExtendSalePersonDTO salePersonDTO,
////                               Set<Long> accountRevenueCost,
////                               Set<Long> accountExpense,
////                               Map<Long, Long> glIdMap) {
////        Long createdGlId = null;
////        String message = "";
////        try {
////            message = validateCreateGlTransRequest(cid, uid, createGlTransHeader,
////                    fromCurrency, extendPeriodDTOS, transCoaDTOS, extendAccountDTOS);
////            if (ObjectUtils.isEmpty(message)) {
////                message = "Success";
////                logger.info("Create gl {} at {}",createGlTransHeader.getId(), System.currentTimeMillis());
////                GlTransHeaderDTO createdGl = glTransHeaderService.createGLForImport(cid, uid, createGlTransHeader,
////                        salePersonDTO, accountRevenueCost, accountExpense);
////                createdGlId = createdGl.getId();
////                glIdMap.put(createGlTransHeader.getId(), createdGl.getId());
////            }
////        } catch (Exception e) {
////            message = "DEV_ERROR";
////        }
////        importLogService.saveImportLog(cid, uid, createGlTransHeader.getId(), createdGlId, Constants.MODULE_ID.GL.v().intValue(), message);
////        return createdGlId;
////    }
////
////
////
////
////
////    private List<ItemDTO> importExcel(Long cid, String uid, MultipartFile inputFile) throws IOException {
////        List<ItemDTO> itemDTOs = new ArrayList<>();
////        InputStream file = inputFile.getInputStream();
////        Workbook workbook;
////        workbook = new XSSFWorkbook(file);
////
////        Sheet sheet = workbook.getSheet(ITEM_SHEET_NAME);
////
////        checkHeader(sheet, IMPORT_ITEM);
////        Iterator<Row> rows = sheet.iterator();
////        int rowNumber = 0;
////        while (rows.hasNext()) {
////            Row currentRow = rows.next();
////            if (rowNumber == 0) {
////                rowNumber++;
////                continue;
////            }
////            if (!hasData(currentRow)) {
////                continue;
////            }
////            Iterator<Cell> cellInRow = currentRow.iterator();
////            //Create new transaction
////            ItemDTO itemDTO = new ItemDTO();
////            DataFormatter formatter = new DataFormatter();
////            while (cellInRow.hasNext()) {
////                Cell currentCell = cellInRow.next();
////                int cellIdx = currentCell.getColumnIndex();
////                String value = getDataFromCellString(formatter, currentCell);
////                switch (cellIdx) {
////                    case 0:
////                        itemDTO.setId(parseLong(value));
////                        break;
//////                    case 1:
//////                        itemDTO.setApprovedBy(value);
//////                        break;
//////                    case 2:
//////                        glTransHeaderDTO.setApprovedDate(parseStringToDate(value));
//////                        break;
//////                    case 3:
//////                        glTransHeaderDTO.setDescription(value);
//////                        break;
//////                    case 4:
//////                        glTransHeaderDTO.setDocDate(parseStringToDate(value));
//////                        break;
//////                    case 5:
//////                        glTransHeaderDTO.setDocumentTypeId(parseLong(value));
//////                        break;
//////                    case 6:
//////                        glTransHeaderDTO.setEditFromId(parseLong(value));
//////                        break;
//////                    case 7:
//////                        glTransHeaderDTO.setExchangeRate(parseBigDecimal(value));
//////                        break;
//////                    case 8:
//////                        glTransHeaderDTO.setExchangeRateId(parseLong(value));
//////                        break;
//////                    case 9:
//////                        glTransHeaderDTO.setFiscalYearId(parseLong(value));
//////                        break;
//////                    case 10:
//////                        glTransHeaderDTO.setCurrencyId(parseLong(value));
//////                        break;
//////                    case 11:
//////                        glTransHeaderDTO.setFuncId(parseLong(value));
//////                        break;
//////                    case 12:
//////                        glTransHeaderDTO.setFuncType(parseInteger(value));
//////                        break;
//////                    case 13:
//////                        glTransHeaderDTO.setModuleId(parseLong(value));
//////                        break;
//////                    case 14:
//////                        glTransHeaderDTO.setPeriodId(parseLong(value));
//////                        break;
//////                    case 15:
//////                        glTransHeaderDTO.setPostingDate(parseStringToDate(value));
//////                        break;
//////                    case 16:
//////                        glTransHeaderDTO.setPostingType(parseInteger(value));
//////                        break;
//////                    case 17:
//////                        glTransHeaderDTO.setReferenceDocument(value);
//////                        break;
//////                    case 18:
//////                        glTransHeaderDTO.setSalePersonId(parseLong(value));
//////                        break;
//////                    case 19:
//////                        glTransHeaderDTO.setSobId(parseLong(value));
//////                        break;
//////                    case 20:
//////                        glTransHeaderDTO.setTransactionStage(parseInteger(value));
//////                        break;
//////                    case 21:
//////                        glTransHeaderDTO.setTransactionTypeId(parseLong(value));
//////                        break;
////                    default:
////                        break;
////                }
////            }
////            if (!ObjectUtils.isEmpty(itemDTO.getId())) {
////                itemDTOs.add(itemDTO);
////            }
////        }
////        return itemDTOs;
////    }
////
////
////
////
////
////
////
////
////
////
////
////
////    private List<GlTransHeaderDTO> importTransGL(Long cid, String uid, MultipartFile inputFile) throws IOException {
////        List<GlTransHeaderDTO> glTransHeaderList = new ArrayList<>();
////        InputStream file = inputFile.getInputStream();
////        Workbook workbook;
////        workbook = new XSSFWorkbook(file);
////
////        Sheet sheet = workbook.getSheet(HEADER_SHEET_NAME);
////
////        checkHeader(sheet, HEADERS_IMPORT_TRANSACTION_HEADERS);
////        Iterator<Row> rows = sheet.iterator();
////        int rowNumber = 0;
////        while (rows.hasNext()) {
////            Row currentRow = rows.next();
////            if (rowNumber == 0) {
////                rowNumber++;
////                continue;
////            }
////            if (!hasData(currentRow)) {
////                continue;
////            }
////            Iterator<Cell> cellInRow = currentRow.iterator();
////            //Create new transaction
////            GlTransHeaderDTO glTransHeaderDTO = new GlTransHeaderDTO();
////            DataFormatter formatter = new DataFormatter();
////            while (cellInRow.hasNext()) {
////                Cell currentCell = cellInRow.next();
////                int cellIdx = currentCell.getColumnIndex();
////                String value = getDataFromCellString(formatter, currentCell);
////                switch (cellIdx) {
////                    case 0:
////                        glTransHeaderDTO.setId(parseLong(value));
////                        break;
////                    case 1:
////                        glTransHeaderDTO.setApprovedBy(value);
////                        break;
////                    case 2:
////                        glTransHeaderDTO.setApprovedDate(parseStringToDate(value));
////                        break;
////                    case 3:
////                        glTransHeaderDTO.setDescription(value);
////                        break;
////                    case 4:
////                        glTransHeaderDTO.setDocDate(parseStringToDate(value));
////                        break;
////                    case 5:
////                        glTransHeaderDTO.setDocumentTypeId(parseLong(value));
////                        break;
////                    case 6:
////                        glTransHeaderDTO.setEditFromId(parseLong(value));
////                        break;
////                    case 7:
////                        glTransHeaderDTO.setExchangeRate(parseBigDecimal(value));
////                        break;
////                    case 8:
////                        glTransHeaderDTO.setExchangeRateId(parseLong(value));
////                        break;
////                    case 9:
////                        glTransHeaderDTO.setFiscalYearId(parseLong(value));
////                        break;
////                    case 10:
////                        glTransHeaderDTO.setCurrencyId(parseLong(value));
////                        break;
////                    case 11:
////                        glTransHeaderDTO.setFuncId(parseLong(value));
////                        break;
////                    case 12:
////                        glTransHeaderDTO.setFuncType(parseInteger(value));
////                        break;
////                    case 13:
////                        glTransHeaderDTO.setModuleId(parseLong(value));
////                        break;
////                    case 14:
////                        glTransHeaderDTO.setPeriodId(parseLong(value));
////                        break;
////                    case 15:
////                        glTransHeaderDTO.setPostingDate(parseStringToDate(value));
////                        break;
////                    case 16:
////                        glTransHeaderDTO.setPostingType(parseInteger(value));
////                        break;
////                    case 17:
////                        glTransHeaderDTO.setReferenceDocument(value);
////                        break;
////                    case 18:
////                        glTransHeaderDTO.setSalePersonId(parseLong(value));
////                        break;
////                    case 19:
////                        glTransHeaderDTO.setSobId(parseLong(value));
////                        break;
////                    case 20:
////                        glTransHeaderDTO.setTransactionStage(parseInteger(value));
////                        break;
////                    case 21:
////                        glTransHeaderDTO.setTransactionTypeId(parseLong(value));
////                        break;
////                    default:
////                        break;
////                }
////            }
////            if (!ObjectUtils.isEmpty(glTransHeaderDTO.getId())) {
////                glTransHeaderList.add(glTransHeaderDTO);
////            }
////        }
////        return glTransHeaderList;
////    }
////
////
////    private List<GlTransDetailsDTO> importTransDetailGl(Long cid, String uid, MultipartFile inputFile) throws IOException {
////        List<GlTransDetailsDTO> glTransDetailsDTOS = new ArrayList<>();
////
////        boolean isXls = inputFile.getOriginalFilename().endsWith("xls");
////        InputStream file = inputFile.getInputStream();
////        Workbook workbook;
////        if (isXls) {
////            workbook = new HSSFWorkbook(file);
////        } else {
////            workbook = new XSSFWorkbook(file);
////        }
////        Sheet sheet = workbook.getSheet(DETAIL_SHEET_NAME);
////
////        checkHeader(sheet, HEADERS_IMPORT_TRANSACTION_DETAILS);
////        Iterator<Row> rows = sheet.iterator();
////        int rowNumber = 0;
////        while (rows.hasNext()) {
////            Row currentRow = rows.next();
////            if (rowNumber == 0) {
////                rowNumber++;
////                continue;
////            }
////            if (!hasData(currentRow)) {
////                continue;
////            }
////            Iterator<Cell> cellInRow = currentRow.iterator();
////            //Create new transaction
////            GlTransDetailsDTO glTransDetailsDTO = new GlTransDetailsDTO();
////            DataFormatter formatter = new DataFormatter();
////            while (cellInRow.hasNext()) {
////                Cell currentCell = cellInRow.next();
////                int cellIdx = currentCell.getColumnIndex();
////                String value = getDataFromCellString(formatter, currentCell);
////                switch (cellIdx) {
////                    case 0:
////                        glTransDetailsDTO.setId(parseLong(value));
////                        break;
////                    case 1:
////                        glTransDetailsDTO.setAccountId(parseLong(value));
////                        break;
////                    case 2:
////                        glTransDetailsDTO.setDescription(value);
////                        break;
////                    case 3:
////                        glTransDetailsDTO.setGlTransHeaderId(parseLong(value));
////                        break;
////                    case 4:
////                        glTransDetailsDTO.setLocalAmount(parseBigDecimal(value));
////                        break;
////                    case 5:
////                        glTransDetailsDTO.setRecordType(parseInteger(value));
////                        break;
////                    case 6:
////                        glTransDetailsDTO.setTransactionAmount(parseBigDecimal(value));
////                        break;
////                    case 7:
////                        glTransDetailsDTO.setReferenceItemId(parseLong(value));
////                        break;
////                    case 8:
////                        glTransDetailsDTO.setSegment01(parseLong(value));
////                        break;
////                    case 9:
////                        glTransDetailsDTO.setSegment02(parseLong(value));
////                        break;
////                    case 10:
////                        glTransDetailsDTO.setSegment03(parseLong(value));
////                        break;
////                    case 11:
////                        glTransDetailsDTO.setSegment04(parseLong(value));
////                        break;
////                    case 12:
////                        glTransDetailsDTO.setSegment05(parseLong(value));
////                        break;
////                    case 13:
////                        glTransDetailsDTO.setSegment06(parseLong(value));
////                        break;
////                    case 14:
////                        glTransDetailsDTO.setSegment07(parseLong(value));
////                        break;
////                    case 15:
////                        glTransDetailsDTO.setSegment08(parseLong(value));
////                        break;
////                    case 16:
////                        glTransDetailsDTO.setSegment09(parseLong(value));
////                        break;
////                    case 17:
////                        glTransDetailsDTO.setSegment10(parseLong(value));
////                        break;
////                    default:
////                        break;
////                }
////            }
////            if (!ObjectUtils.isEmpty(glTransDetailsDTO.getId())) {
////                glTransDetailsDTOS.add(glTransDetailsDTO);
////            }
////        }
////
////        return glTransDetailsDTOS;
////    }
////
////    //validate
////    private String validateCreateGlTransRequest(Long cid, String uid, CreateGlTransHeader request,
////                                                Long fromCurrency,
////                                                List<ExtendPeriodDTO> extendPeriodDTOS,
////                                                List<ExtendTransCoaDTO> transCoaDTOS,
////                                                List<ExtendAccountDTO> extendAccountDTOS) {
////        StringBuilder message = new StringBuilder();
////        if (Objects.isNull(request.getTransactionTypeId())) {
////            message.append(errorMessage("transaction_type_id_null")).append(";");
////        }
////        if (Objects.isNull(request.getDocumentTypeId())) {
////            message.append(errorMessage("document_type_id_null")).append(";");
////        }
////        if (Objects.isNull(request.getExchangeRateId())) {
////            message.append(errorMessage("exchange_rate_id_null")).append(";");
////        }
////        if (request.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())
////                && Objects.isNull(request.getCurrencyId())) {
////            message.append(errorMessage("from_currency_id_null")).append(";");
////        }
////        if (Objects.isNull(request.getPostingDate())) {
////            message.append(errorMessage("posting_date_null")).append(";");
////        }
////        if (Objects.isNull(request.getDocDate())) {
////            message.append(errorMessage("doc_date_null")).append(";");
////        }
////        if (Objects.isNull(request.getSobId())) {
////            message.append(errorMessage("sob_id_null")).append(";");
////        }
////        if (Objects.isNull(request.getPeriodId())) {
////            message.append(errorMessage("period_id_null")).append(";");
////        }
////        if (Objects.isNull(request.getDocumentNumber())) {
////            if (Objects.isNull(request.getInvoiceFormatId())) {
////                message.append(errorMessage("invoice_format_id_null")).append(";");
////            }
////        }
////        if (request.getExchangeRate() == null) {
////            message.append(errorMessage("exchange_rate_null")).append(";");
////        }
////        //funcTypeId
////        if (Objects.isNull(request.getFuncType())) {
////            message.append(errorMessage("func_type_id_null")).append(";");
////        } else {
////            if (!request.getFuncType().equals(Constants.FUNC_TYPE.gl.v()) && Objects.isNull(request.getFuncId())) {
////                message.append(errorMessage("func_id_not_null")).append(";");
////            }
////        }
////        //moduleId
////        if (Objects.isNull(request.getModuleId())) {
////            message.append(errorMessage("module_id_null")).append(";");
////        }
////        //postingType
////        if (Objects.isNull(request.getPostingType())) {
////            message.append(errorMessage("posting_type_null")).append(";");
////        }else {
////            List<ExtendPeriodDTO> periodDTO = extendPeriodDTOS.stream().filter(p -> p.getId().equals(request.getPeriodId())).collect(Collectors.toList());
////            for (var item : periodDTO) {
////                if (!item.getIsOpen()) {
////                    message.append(errorMessage("period_not_open")).append(";");
////                }
////            }
////        }
////        //DocumentNumberRoot
////        if (Objects.nonNull(request.getDocumentNumberRoot())) {
////            if (Objects.isNull(request.getEditFromId())){
////                message.append(errorMessage("edit_from_id_null")).append(";");
////            }
////        }
////        if (request.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
////            if (Objects.isNull(request.getFiscalYearId())) {
////                message.append(errorMessage("fiscal_year_null")).append(";");
////            }
////        }
////
////        //validate account
////        ExtendTransCoaDTO transCoaDTO = transCoaDTOS.stream().filter(p -> p.getSobId().equals(request.getSobId())
////                && p.getTransactionTypeId().equals(request.getTransactionTypeId())).findFirst().orElse(null);
////        if (transCoaDTO == null) {
////            message.append("TransCoa-not-found-with-sobId-and-transTypeId").append(";");
////        }
////
////        List<ExtendAccountDTO> accountDTOs = extendAccountDTOS.stream().filter(p -> p.getSobId().equals(request.getSobId())
////                && p.getTransactionTypeId().equals(request.getTransactionTypeId())).collect(Collectors.toList());
////        Set<Long> accountIds = accountDTOs.stream().map(ExtendAccountDTO::getId).collect(Collectors.toSet());
////
////        BigDecimal debit = BigDecimal.ZERO;
////        BigDecimal credit = BigDecimal.ZERO;
////        for (var item : request.getItems()) {
////            if(item.getAccountId() != null) {
////                if (transCoaDTO != null && transCoaDTO.getGetAllAccount() != 1) {
////                    if (!accountIds.contains(item.getAccountId())) {
////                        String msg = "account_id_"+item.getId()+"_not_exist_in_sob_and_trans_type";
////                        message.append(msg).append(";");
////                    }
////                }
////                ExtendAccountDTO accountDTO = accountDTOs.stream().filter(a -> a.getId().equals(item.getAccountId())).findFirst().orElse(null);
////                if (accountDTO != null) {
////                    if (accountDTO.getReconAccountType() != null && request.getFuncType() == 0){
////                        String msg = item.getId()+" recon-account-is-not-posting";
////                        message.append(msg).append(";");
////                    }
////                    if (!accountDTO.getCurrencyId().equals(fromCurrency)){
////                        if (!accountDTO.getCurrencyId().equals(request.getCurrencyId())){
////                            String msg = item.getId()+" currency-account-not-equals-currency-transaction";
////                            message.append(msg).append(";");
////                        }
////                    }
////                }
////            } else {
////                String msg = item.getId()+" account_id_null";
////                message.append(msg).append(";");
////            }
////
////            if (ObjectUtils.isEmpty(item.getRecordType())) {
////                String msg = item.getId()+" record_type_null";
////                message.append(msg).append(";");
////            } else {
////                //validate credit - debit = 0
////                if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
////                    if (item.getLocalAmount() != null) {
////                        debit = debit.add(item.getLocalAmount());
////                    }
////                } else {
////                    if (item.getLocalAmount() != null) {
////                        credit = credit.add(item.getLocalAmount());
////                    }
////                }
////            }
////        }
////
////        if (debit.compareTo(BigDecimal.ZERO) == 0 || credit.compareTo(BigDecimal.ZERO) == 0) {
////            message.append(errorMessage("debit_or_credit_equals_zero", request.getId().toString())).append(";");
////        }
////        if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
////            message.append(errorMessage("debit_and_credit_not_equal", request.getId().toString())).append(";");
////        }
////        return message.toString();
////    }
////
////    //Trả về một tệp mẫu (template) cho việc nhập dữ liệu giao dịch kế toán tổng hợp (GL)
////    public ResponseEntity<ByteArrayResource> getTemplateGL(Long cid, String uid) throws IOException {
////        String filename = "Template_Import_GL.xlsx";
////        return exportTemplateExample(cid, uid, filename, HEADER_SHEET_NAME, HEADERS_IMPORT_TRANSACTION_HEADERS,
////                DETAIL_SHEET_NAME, HEADERS_IMPORT_TRANSACTION_DETAILS);
////    }
////    //Lấy danh sách ID tài khoản theo loại từ danh sách các đối tượng ExtendAccountDTO
////    private Set<Long> getAccountIdsByType(List<ExtendAccountDTO> accountDTOS, Integer type) {
////        Set<Long> accountIds = new HashSet<>();
////        for (ExtendAccountDTO accountDTO : accountDTOS) {
////            if (accountDTO.getAccountType().equals(type)) {
////                accountIds.add(accountDTO.getId());
////            }
////        }
////        return accountIds;
////    }
////}
