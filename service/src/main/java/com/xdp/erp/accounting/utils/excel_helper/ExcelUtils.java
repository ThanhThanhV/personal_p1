package com.xdp.erp.accounting.utils.excel_helper;

import com.aspose.cells.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.service.export.GLAccountBalanceService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelRowDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.OutputStreamDTO;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MessageContext;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.lang.StringUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

public class ExcelUtils {

    static Logger LOGGER = LoggerFactory.getLogger(GLAccountBalanceService.class);

    public static final String FILE_PDF = "pdf";
    public static final String FILE_EXCEL = "excel";

    public static List<ExcelHeader> convertToHeaders(Map<String, ExcelHeaderDTO> renderHeaderExcel) {
        List<ExcelHeader> listHeader = new LinkedList<>();

        for (Map.Entry<String, ExcelHeaderDTO> entry : renderHeaderExcel.entrySet()) {
            String key = entry.getKey();
            ExcelHeaderDTO dto = entry.getValue();
            String locate = MessageContext.getMessage(dto.getLocate());

            // Xu ly style cua thang Header cha
            Map<String, Object> styleAlign = new LinkedHashMap<>();
            processStyleAlign(dto.getStyleAlign(), styleAlign, key);

            // Xu ly du lieu Header con
            List<ExcelHeader> children = new ArrayList<>();
            if (dto.getChildren() != null) {
                for (ExcelHeaderChildDTO childDTO : dto.getChildren()) {
                    String childKey = childDTO.getKey();
                    String childLocate = MessageContext.getMessage(childDTO.getLocate());

                    // Xu ly style cua thang Header con
                    Map<String, Object> childStyleAlign = new LinkedHashMap<>();
                    processStyleAlign(childDTO.getStyleAlign(), childStyleAlign, childKey);

                    children.add(new ExcelHeader(childKey, childLocate, childStyleAlign, childDTO.getTypeValue()));
                }
            }

            ExcelHeader header = new ExcelHeader(key, locate, styleAlign, dto.getTypeValue());
            header.setChildren(children);
            listHeader.add(header);
        }

        return listHeader;
    }

    private static void processStyleAlign(Map<String, Object> styleAlign, Map<String, Object> newStyleAlign, String key) {
        newStyleAlign.put("align", styleAlign.getOrDefault("align", StringUtils.EMPTY));

        Double defaultWidth = (Double) styleAlign.getOrDefault("width", Constants.DEFAULT_COLUMN_WIDTH);
        Object widthRow = styleAlign.getOrDefault("widthRow", Collections.emptyMap());
        if (widthRow instanceof Map) {
            Map<String, Double> widthRowMap = (Map<String, Double>) widthRow;
            Double lengthWidth = widthRowMap.get(key);
            if (lengthWidth != null) {
                newStyleAlign.put("width", lengthWidth);
            } else {
                newStyleAlign.put("width", defaultWidth);
            }
        } else {
            newStyleAlign.put("width", defaultWidth);
        }
    }

    public static void putAmountToRowData(Map<String, Object> rowData, String key, double amount) {
        rowData.put(key, ObjectUtils.isNotEmpty(amount) && amount != 0
                ? CommonUtils.formatAmount(BigDecimal.valueOf(amount))
                : BigDecimal.ZERO
        );
    }

    public static void putAmountToRowData(Map<String, Object> rowData, String key, BigDecimal amount) {
        rowData.put(key, ObjectUtils.isNotEmpty(amount) ? CommonUtils.formatAmount(amount) : StringUtils.EMPTY);
    }

    public static String formatDate(Date date) {
        if (date == null) {
            return "";
        }
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
        return sdf.format(date);
    }

    public static String getAccountNames(Map<Long, AccountDTO> accountDTOS, Set<Long> accountIds) {
        if (ObjectUtils.isEmpty(accountIds)) return "";
        return accountIds.stream()
                .map(accountDTOS::get)                // lấy AccountDTO theo id
                .filter(Objects::nonNull)              // bỏ null nếu id không tồn tại
                .map(AccountDTO::getAccountName)              // lấy name
                .filter(Objects::nonNull)              // bỏ name null (nếu có)
                .collect(Collectors.joining(", "));    // nối bằng dấu phẩy
    }


    public static String formatAmountWithParentheses1(BigDecimal amount) {
        // So am moi co ngoac
        if (amount.compareTo(BigDecimal.ZERO) > 0) {
            return CommonUtils.formatAmount(amount);
        } else if (amount.compareTo(BigDecimal.ZERO) < 0) {
            return "(" + CommonUtils.formatAmount(amount.abs()) + ")";
        } else {
            return "0";
        }
    }

    public static String formatAmountWithParentheses2(BigDecimal amount) {
        // So am moi co ngoac
        if (amount.compareTo(BigDecimal.ZERO) > 0) {
            return "(" + CommonUtils.formatAmount(amount) + ")";
        } else if (amount.compareTo(BigDecimal.ZERO) < 0) {
            return CommonUtils.formatAmount(amount.abs());
        } else {
            return "0";
        }
    }

    public static String formattedValueAmount(BigDecimal amount) {
        if (amount.doubleValue() > 0) {
            return CommonUtils.formatAmount(amount);
        } else if (amount.doubleValue() < 0) {
            return CommonUtils.formatAmount(amount.abs());
        } else {
            return StringUtils.EMPTY;
        }
    }

    public static <T> T convertJsonToDTO(String jsonData, Class<T> clazz) {
        T dto;

        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            dto = objectMapper.readValue(jsonData, clazz);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException("Error converting JSON to DTO");
        }

        return dto;
    }

    public static boolean shouldDisplayBlank(BigDecimal value) {
        return value == null || value.compareTo(BigDecimal.ZERO) == 0;
    }


    public static void createReportHeaderAspose(com.aspose.cells.Workbook workbook,
                                                Map<String, Object> headerData) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        // Style cho tiêu đề chính
        com.aspose.cells.Style titleStyle = workbook.createStyle();
        titleStyle.getFont().setName("Times New Roman");
        titleStyle.getFont().setSize(14);
        titleStyle.getFont().setBold(true);
        titleStyle.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.CENTER);
        titleStyle.setVerticalAlignment(com.aspose.cells.TextAlignmentType.CENTER);

        // Style cho label
        com.aspose.cells.Style labelStyle = workbook.createStyle();
        labelStyle.getFont().setName("Times New Roman");
        labelStyle.getFont().setSize(11);
        labelStyle.getFont().setBold(true);
        labelStyle.setHorizontalAlignment(TextAlignmentType.LEFT);

        // Style cho content
        com.aspose.cells.Style contentStyle = workbook.createStyle();
        contentStyle.getFont().setName("Times New Roman");
        contentStyle.getFont().setSize(11);

        // Style cho content in đậm (riêng dòng “ĐƠN VỊ”)
        com.aspose.cells.Style boldContentStyle = workbook.createStyle();
        boldContentStyle.copy(contentStyle);
        boldContentStyle.getFont().setBold(true);

        int currentRow = 0;

        // === Row 0: Tiêu đề chính ===
        com.aspose.cells.Cell titleCell = cells.get(currentRow, 3);
        titleCell.setValue(headerData.getOrDefault("reportTitle", "BÁO CÁO TỔNG HỢP CÔNG NỢ PHẢI TRẢ").toString());
        titleCell.setStyle(titleStyle);
        cells.merge(currentRow, 3, 1, 4); // merge D-H để canh giữa
        sheet.getCells().setRowHeight(currentRow, 25);
        currentRow += 2; // chừa 1 dòng trống sau tiêu đề

        // === Row 2: ĐƠN VỊ ===
        cells.get(currentRow, 3).setValue("ĐƠN VỊ:");
        cells.get(currentRow, 3).setStyle(labelStyle);

        cells.get(currentRow, 4).setValue(headerData.getOrDefault("companyName", "").toString());
        cells.get(currentRow, 4).setStyle(boldContentStyle);
        currentRow++;

        // === Row 3: KỲ BÁO CÁO ===
        cells.get(currentRow, 3).setValue("KỲ BÁO CÁO:");
        cells.get(currentRow, 3).setStyle(labelStyle);

        String fromDate = headerData.getOrDefault("fromDate", "").toString();
        String toDate = headerData.getOrDefault("toDate", "").toString();
        cells.get(currentRow, 4).setValue("Từ ngày hạch toán: " + fromDate + "   Đến ngày hạch toán: " + toDate);
        cells.get(currentRow, 4).setStyle(contentStyle);
        currentRow++;

        Object accountCode = headerData.get("accountCode");
        if (ObjectUtils.isNotEmpty(accountCode)) {
            // === Row 4: TÀI KHOẢN ===
            cells.get(currentRow, 3).setValue("TÀI KHOẢN:");
            cells.get(currentRow, 3).setStyle(labelStyle);

            cells.get(currentRow, 4).setValue(headerData.getOrDefault("accountCode", "").toString());
            cells.get(currentRow, 4).setStyle(contentStyle);
            currentRow++;
        }

        // === Row 5: Dòng trống sau header ===
        cells.get(currentRow, 3).setValue("");
        sheet.getCells().setRowHeight(currentRow, 10);
    }


    public static ResponseEntity<?> processExportData(MultipartFile file, Map<String, Object> listDataFieldsTemplate,
                                                      List<ExcelHeader> excelHeaders, List<ExcelRow> excelRows,
                                                      String type) throws Exception {
        InputStream inputStream = null;

        if (file != null && !file.isEmpty()) {
            try {
                inputStream = file.getInputStream();

                // XỬ LÝ FILE TEMPLATE CÓ SẴN (dùng Apache POI để replace placeholder)
                org.apache.poi.ss.usermodel.Workbook poiWorkbook = new XSSFWorkbook(inputStream);
                org.apache.poi.ss.usermodel.Sheet sheet = poiWorkbook.getSheetAt(0);

                for (org.apache.poi.ss.usermodel.Row row : sheet) {
                    for (org.apache.poi.ss.usermodel.Cell cell : row) {
                        if (cell.getCellType() == CellType.STRING) {
                            String cellValue = cell.getStringCellValue();
                            for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                                String placeholder = "${" + entry.getKey() + "}";
                                if (cellValue.contains(placeholder)) {
                                    cellValue = cellValue.replace(placeholder,
                                            entry.getValue() != null ? entry.getValue().toString() : "");
                                }
                            }
                            cell.setCellValue(cellValue);
                        }
                    }
                }

                ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
                poiWorkbook.write(updatedInputStream);
                poiWorkbook.close();
                inputStream.close();
                inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());

            } catch (Exception e) {
                LOGGER.error(e.getMessage());
                inputStream = null;
            }
        }

        // TẠO EXCEL SHEET (phần này giữ nguyên như cũ)
        ExcelSheet excelSheet = new ExcelSheet();
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");

        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        paperSetup.put("paperSize", PaperSizeType.PAPER_A_4);
        styleExcelSheet.put("paperSetup", paperSetup);

        excelSheet.setStyle(styleExcelSheet);
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(excelRows);

        List<ExcelSheet> excelSheets = List.of(excelSheet);

        // EXPORT
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

        switch (type) {
            case FILE_PDF:
                processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
                headers.setContentDispositionFormData("attachment", "example.pdf");
                break;
            case FILE_EXCEL:
                processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
                headers.setContentDispositionFormData("attachment", "example.xlsx");
                break;
            default:
                throw new BusinessException("Type not found");
        }

        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    // THAY THẾ METHOD createReportFooter BẰNG CODE NÀY
    public static void createReportFooter(com.aspose.cells.Workbook workbook,
                                          Map<String, Object> footerData,
                                          int startRow) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        // Style cho text thường
        com.aspose.cells.Style normalStyle = workbook.createStyle();
        normalStyle.getFont().setName("Times New Roman");
        normalStyle.getFont().setSize(11);
        normalStyle.setBorder(com.aspose.cells.BorderType.TOP_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        normalStyle.setBorder(com.aspose.cells.BorderType.BOTTOM_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        normalStyle.setBorder(com.aspose.cells.BorderType.LEFT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        normalStyle.setBorder(com.aspose.cells.BorderType.RIGHT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());

        // Style cho text in đậm (chỉ dùng cho title: Người lập biểu, Kế toán trưởng, Giám đốc)
        com.aspose.cells.Style boldStyle = workbook.createStyle();
        boldStyle.getFont().setName("Times New Roman");
        boldStyle.getFont().setSize(11);
        boldStyle.getFont().setBold(true);
        boldStyle.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.CENTER);
        boldStyle.setBorder(com.aspose.cells.BorderType.TOP_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        boldStyle.setBorder(com.aspose.cells.BorderType.BOTTOM_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        boldStyle.setBorder(com.aspose.cells.BorderType.LEFT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        boldStyle.setBorder(com.aspose.cells.BorderType.RIGHT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());

        // Style cho text center (ghi chú dưới)
        com.aspose.cells.Style centerStyle = workbook.createStyle();
        centerStyle.getFont().setName("Times New Roman");
        centerStyle.getFont().setSize(11);
        centerStyle.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.CENTER);
        centerStyle.setBorder(com.aspose.cells.BorderType.TOP_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        centerStyle.setBorder(com.aspose.cells.BorderType.BOTTOM_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        centerStyle.setBorder(com.aspose.cells.BorderType.LEFT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        centerStyle.setBorder(com.aspose.cells.BorderType.RIGHT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());

        int currentRow = startRow;

        // Row 1: Empty
        currentRow++;

        // Row 2: Dòng chữ ký (IN ĐẬM chỉ có title: Người lập biểu, Kế toán trưởng, Giám đốc)
        // Cột A (index 0) - Người lập biểu
        com.aspose.cells.Cell nguoiLapCell = cells.get(currentRow, 0);
        nguoiLapCell.setValue("Người lập biểu");
        nguoiLapCell.setStyle(boldStyle);

        // Cột C (index 2) - Kế toán trưởng (có gạch dưới)
        com.aspose.cells.Cell keToanCell = cells.get(currentRow, 2);
        keToanCell.setValue("Kế toán trưởng");
        com.aspose.cells.Style keToanStyle = workbook.createStyle();
        keToanStyle.getFont().setName("Times New Roman");
        keToanStyle.getFont().setSize(11);
        keToanStyle.getFont().setBold(true);
        keToanStyle.getFont().setUnderline(com.aspose.cells.FontUnderlineType.SINGLE);
        keToanStyle.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.CENTER);
        keToanStyle.setBorder(com.aspose.cells.BorderType.TOP_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        keToanStyle.setBorder(com.aspose.cells.BorderType.BOTTOM_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        keToanStyle.setBorder(com.aspose.cells.BorderType.LEFT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        keToanStyle.setBorder(com.aspose.cells.BorderType.RIGHT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        keToanCell.setStyle(keToanStyle);

        // Cột D (index 3) - Giám đốc
        com.aspose.cells.Cell giamDocCell = cells.get(currentRow, 3);
        giamDocCell.setValue("Giám đốc");
        giamDocCell.setStyle(boldStyle);

        // Cột F-I (index 5-8) - Địa điểm + Ngày (KHÔNG IN ĐẬM)
        com.aspose.cells.Cell ngayThangCell = cells.get(currentRow, 5);
        String locationDate = footerData.getOrDefault("location", "Hà nội") + ", Ngày "
                + footerData.getOrDefault("signDate", "31 tháng 10 năm 2025");
        ngayThangCell.setValue(locationDate);
        com.aspose.cells.Style dateStyle = workbook.createStyle();
        dateStyle.getFont().setName("Times New Roman");
        dateStyle.getFont().setSize(11);
        dateStyle.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.CENTER);
        dateStyle.setBorder(com.aspose.cells.BorderType.TOP_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        dateStyle.setBorder(com.aspose.cells.BorderType.BOTTOM_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        dateStyle.setBorder(com.aspose.cells.BorderType.LEFT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        dateStyle.setBorder(com.aspose.cells.BorderType.RIGHT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        ngayThangCell.setStyle(dateStyle);
        cells.merge(currentRow, 5, 1, 4); // Merge F-I
        currentRow++;

        // Row 3: Empty (khoảng trống cho chữ ký)
        currentRow++;

        // Row 4: Ghi chú dưới chữ ký
        // Cột A - (Ký, ghi rõ họ tên)
        com.aspose.cells.Cell ghiChuNguoiLap = cells.get(currentRow, 0);
        ghiChuNguoiLap.setValue("(Ký, ghi rõ họ tên)");
        ghiChuNguoiLap.setStyle(centerStyle);

        // Cột C - (Ký, ghi rõ họ tên)
        com.aspose.cells.Cell ghiChuKeToan = cells.get(currentRow, 2);
        ghiChuKeToan.setValue("(Ký, ghi rõ họ tên)");
        ghiChuKeToan.setStyle(centerStyle);

        // Cột D - (Ký, đóng dấu, ghi rõ họ tên) - KHÔNG MERGE
        com.aspose.cells.Cell ghiChuGiamDoc = cells.get(currentRow, 3);
        ghiChuGiamDoc.setValue("(Ký, đóng dấu, ghi rõ họ\ntên)"); // Xuống dòng
        ghiChuGiamDoc.setStyle(centerStyle);

        // Set wrap text cho cell Giám đốc
        com.aspose.cells.Style wrapStyle = workbook.createStyle();
        wrapStyle.getFont().setName("Times New Roman");
        wrapStyle.getFont().setSize(11);
        wrapStyle.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.CENTER);
        wrapStyle.setTextWrapped(true);
        wrapStyle.setBorder(com.aspose.cells.BorderType.TOP_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        wrapStyle.setBorder(com.aspose.cells.BorderType.BOTTOM_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        wrapStyle.setBorder(com.aspose.cells.BorderType.LEFT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        wrapStyle.setBorder(com.aspose.cells.BorderType.RIGHT_BORDER,
                com.aspose.cells.CellBorderType.NONE,
                com.aspose.cells.Color.getWhite());
        ghiChuGiamDoc.setStyle(wrapStyle);

        // Set row height để text wrap hiển thị đẹp
        sheet.getCells().setRowHeight(currentRow, 30);
    }

    // THÊM METHOD NÀY VÀO CLASS ExcelUtils
    private static void createReportFooterV2(com.aspose.cells.Workbook workbook,
                                             Map<String, Object> footerData,
                                             int startRow) throws Exception {
        com.aspose.cells.Worksheet sheet = workbook.getWorksheets().get(0);
        com.aspose.cells.Cells cells = sheet.getCells();

        // Style cho text thường
        com.aspose.cells.Style normalStyle = workbook.createStyle();
        normalStyle.getFont().setName("Times New Roman");
        normalStyle.getFont().setSize(11);

        // Style cho text in đậm
        com.aspose.cells.Style boldStyle = workbook.createStyle();
        boldStyle.getFont().setName("Times New Roman");
        boldStyle.getFont().setSize(11);
        boldStyle.getFont().setBold(true);

        // Style cho text center
        com.aspose.cells.Style centerStyle = workbook.createStyle();
        centerStyle.getFont().setName("Times New Roman");
        centerStyle.getFont().setSize(11);
        centerStyle.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.CENTER);

        int currentRow = startRow;

        // Row 1: Empty
        currentRow++;

        // Row 2: Dòng chữ ký (Người lập biểu, Kế toán trưởng, Giám đốc, Địa điểm + Ngày)
        com.aspose.cells.Cell nguoiLapCell = cells.get(currentRow, 1);
        nguoiLapCell.setValue("Người lập biểu");
        nguoiLapCell.setStyle(centerStyle);

        com.aspose.cells.Cell keToanCell = cells.get(currentRow, 2);
        keToanCell.setValue("Kế toán trưởng");
        keToanCell.setStyle(centerStyle);

        com.aspose.cells.Cell giamDocCell = cells.get(currentRow, 3);
        giamDocCell.setValue("Giám đốc");
        giamDocCell.setStyle(centerStyle);

        com.aspose.cells.Cell ngayThangCell = cells.get(currentRow, 4);
        String locationDate = footerData.getOrDefault("location", "Hà nội") + ", Ngày "
                + footerData.getOrDefault("signDate", "31 tháng 10 năm 2025");
        ngayThangCell.setValue(locationDate);
        ngayThangCell.setStyle(normalStyle);
        cells.merge(currentRow, 4, 1, 5); // Merge để text dài
        currentRow++;

        // Row 3: Empty (khoảng trống cho chữ ký)
        currentRow++;

        // Row 4: Ghi chú dưới chữ ký
        com.aspose.cells.Cell ghiChuNguoiLap = cells.get(currentRow, 1);
        ghiChuNguoiLap.setValue("(Ký, ghi rõ họ tên)");
        ghiChuNguoiLap.setStyle(centerStyle);

        com.aspose.cells.Cell ghiChuKeToan = cells.get(currentRow, 2);
        ghiChuKeToan.setValue("(Ký, ghi rõ họ tên)");
        ghiChuKeToan.setStyle(centerStyle);

        com.aspose.cells.Cell ghiChuGiamDoc = cells.get(currentRow, 3);
        ghiChuGiamDoc.setValue("(Ký, đóng dấu, ghi rõ họ tên)");
        ghiChuGiamDoc.setStyle(centerStyle);
        cells.merge(currentRow, 3, 1, 2); // Merge vì text dài hơn
    }


    public static ResponseEntity<?> processExportDataV2(MultipartFile file, Map<String, Object> listDataFieldsTemplate,
                                                        List<ExcelHeader> excelHeaders, List<ExcelRow> excelRows,
                                                        String type) throws Exception {
        InputStream inputStream = null;

        if (file != null && !file.isEmpty()) {
            try {
                inputStream = file.getInputStream();

                // XỬ LÝ FILE TEMPLATE CÓ SẴN (dùng Apache POI để replace placeholder)
                org.apache.poi.ss.usermodel.Workbook poiWorkbook = new XSSFWorkbook(inputStream);
                org.apache.poi.ss.usermodel.Sheet sheet = poiWorkbook.getSheetAt(0);

                for (org.apache.poi.ss.usermodel.Row row : sheet) {
                    for (org.apache.poi.ss.usermodel.Cell cell : row) {
                        if (cell.getCellType() == CellType.STRING) {
                            String cellValue = cell.getStringCellValue();
                            for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                                String placeholder = "${" + entry.getKey() + "}";
                                if (cellValue.contains(placeholder)) {
                                    cellValue = cellValue.replace(placeholder,
                                            entry.getValue() != null ? entry.getValue().toString() : "");
                                }
                            }
                            cell.setCellValue(cellValue);
                        }
                    }
                }

                ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
                poiWorkbook.write(updatedInputStream);
                poiWorkbook.close();
                inputStream.close();
                inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());

            } catch (Exception e) {
                LOGGER.error(e.getMessage());
                inputStream = null;
            }
        }

        // NẾU KHÔNG CÓ FILE TEMPLATE -> TẠO MỚI BẰNG ASPOSE
        if (inputStream == null) {
            com.aspose.cells.Workbook asposeWorkbook = new com.aspose.cells.Workbook();

            // TẠO HEADER REPORT bằng Aspose
            createReportHeaderAspose(asposeWorkbook, listDataFieldsTemplate);

            // Ghi ra ByteArrayOutputStream
            ByteArrayOutputStream tempOutputStream = new ByteArrayOutputStream();
            asposeWorkbook.save(tempOutputStream, com.aspose.cells.SaveFormat.XLSX);
            asposeWorkbook.dispose();

            // Chuyển thành InputStream
            inputStream = new ByteArrayInputStream(tempOutputStream.toByteArray());
        }

        // TẠO EXCEL SHEET (phần này giữ nguyên như cũ)
        ExcelSheet excelSheet = new ExcelSheet();
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");

        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        paperSetup.put("paperSize", PaperSizeType.PAPER_A_4);
        styleExcelSheet.put("paperSetup", paperSetup);

        excelSheet.setStyle(styleExcelSheet);
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(excelRows);

        List<ExcelSheet> excelSheets = List.of(excelSheet);

        // EXPORT
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream tempDataOutputStream = new ByteArrayOutputStream();


        // Export data vào Excel trước (luôn là XLSX)
        processor.createTemplate(inputStream, excelSheets, tempDataOutputStream, SaveFormat.XLSX);

        // ===== THÊM FOOTER VÀO WORKBOOK =====
        com.aspose.cells.Workbook finalWorkbook = null;
        try {
            // Load workbook đã có data
            finalWorkbook = new com.aspose.cells.Workbook(
                    new ByteArrayInputStream(tempDataOutputStream.toByteArray())
            );

            // Tính startRow cho footer
            com.aspose.cells.Worksheet sheet = finalWorkbook.getWorksheets().get(0);
            int lastDataRow = sheet.getCells().getMaxDataRow();

            // Thêm footer
            createReportFooter(finalWorkbook, listDataFieldsTemplate, lastDataRow + 1);

        } catch (Exception e) {
            LOGGER.error("Error adding footer: " + e.getMessage());
            throw e;
        }

        // ===== EXPORT RA FORMAT CUỐI CÙNG (PDF hoặc EXCEL) =====
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

        switch (type) {
            case FILE_PDF:
//                processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
//                headers.setContentDispositionFormData("attachment", "example.pdf");
                PdfSaveOptions pdfOptions = new PdfSaveOptions();
                pdfOptions.setAllColumnsInOnePagePerSheet(true);
                finalWorkbook.save(byteArrayOutputStream, pdfOptions);
                headers.setContentDispositionFormData("attachment", "example.pdf");
                break;
            case FILE_EXCEL:
                finalWorkbook.save(byteArrayOutputStream, com.aspose.cells.SaveFormat.XLSX);
                headers.setContentDispositionFormData("attachment", "example.xlsx");
//                processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
//                headers.setContentDispositionFormData("attachment", "example.xlsx");
                break;
            default:
                throw new BusinessException("Type not found");
        }

        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }


    public static OutputStreamDTO processOutputStreamDTO(MultipartFile file, Map<String, Object> listDataFieldsTemplate,
                                                         List<ExcelHeader> excelHeaders, List<ExcelRow> excelRows,
                                                         String type, String fileName, int index) throws Exception {
        InputStream inputStream = null;
        if (file != null && !file.isEmpty()) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception e) {
                LOGGER.error(e.getMessage());
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0);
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

        // Tao format List ExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();

        // Ten trung voi ten Sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");

        // Tao Style cho Sheet, cau hinh In
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        paperSetup.put("paperSize", PaperSizeType.PAPER_A_4);
        styleExcelSheet.put("paperSetup", paperSetup);

        excelSheet.setStyle(styleExcelSheet);
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(excelRows);

        List<ExcelSheet> excelSheets = List.of(excelSheet);

        // Goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        String getFileName = ObjectUtils.defaultIfNull(fileName, "example");
        String textIndex = (index == -1 ? StringUtils.EMPTY : String.valueOf(index));
        getFileName = getFileName + (ObjectUtils.isNotEmpty(textIndex) ? "_" + textIndex : StringUtils.EMPTY);

        getFileName = switch (type) {
            case FILE_PDF -> {
                processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
                yield getFileName + ".pdf";
            }
            case FILE_EXCEL -> {
                processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
                yield getFileName + ".xlsx";
            }
            default -> throw new BusinessException("Type note found");
        };

        OutputStreamDTO outputStreamDTO = new OutputStreamDTO();
        outputStreamDTO.setByteArrayOutputStream(byteArrayOutputStream);
        outputStreamDTO.setFileName(getFileName);

        return outputStreamDTO;
    }

    public static ResponseEntity<byte[]> processCreateFileZip(List<OutputStreamDTO> outputStreamDTOs, String fileName) {
        ByteArrayOutputStream zipOutputStream = new ByteArrayOutputStream();

        try (ZipArchiveOutputStream zipStream = new ZipArchiveOutputStream(zipOutputStream)) {
            for (OutputStreamDTO outputStreamDTO : outputStreamDTOs) {
                String fileNamePart = outputStreamDTO.getFileName();
                ByteArrayOutputStream fileOutputStream = outputStreamDTO.getByteArrayOutputStream();

                ZipArchiveEntry zipEntry = new ZipArchiveEntry(fileNamePart);
                zipStream.putArchiveEntry(zipEntry);
                zipStream.write(fileOutputStream.toByteArray());
                zipStream.closeArchiveEntry();
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", fileName + ".zip");

        return new ResponseEntity<>(zipOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    public static void setupExcelSheet(ExcelSheet excelSheet,
                                       List<ExcelHeader> excelHeaders,
                                       List<Map<String, Object>> listResult,
                                       Map<String, Object> styleAlign,
                                       String mergeColumnKey) {
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(
                listResult.stream().map(item -> {
                    List<String> fontStyles = ObjectUtils.isEmpty(item.get("fontStyle"))
                            ? List.of()
                            : Arrays.stream(MapUtils.getString(item, "fontStyle").split("\\s*,\\s*"))
                            .map(String::trim)
                            .toList();  // B, U, I

                    Integer mergeColumn = MapUtils.getInteger(item, "mergeColumn", 1);

                    Map<String, Object> style = Map.of(
                            "mergeColumn", mergeColumn,
                            "align", styleAlign,
                            "fontStyle", fontStyles
                    );

                    ExcelRow row = new ExcelRow();
                    row.setStyle(Map.of(mergeColumnKey, style));
                    row.setData(item);
                    return row;
                }).collect(Collectors.toList())
        );
    }

    public static Map<String, Object> customFontStyles(List<String> fontStyles, List<ExcelRowDTO> excelRowDTOs) {
        Map<String, Object> styleMap = new LinkedHashMap<>();
        if (ObjectUtils.isNotEmpty(excelRowDTOs)) {
            excelRowDTOs.forEach(row -> {
                Map<String, Object> customStyle = new HashMap<>();
                customStyle.put(Constants.ALIGN_KEY, row.getExcelStyleDTO().getAlign());
                if (ObjectUtils.isNotEmpty(fontStyles)) {
                    customStyle.put(Constants.FONT_STYLE_KEY, new ArrayList<>(fontStyles));
                }
                styleMap.put(row.getCode(), customStyle);
            });
        }

        return styleMap;
    }

    public static String getStateName(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 1:
                name = MessageContext.getMessage("report.text.state.draft");
                break;
            case 2:
                name = MessageContext.getMessage("report.text.state.pending_approve");
                break;
            case 3:
                name = MessageContext.getMessage("report.text.state.approve");
                break;
            case 4:
                name = MessageContext.getMessage("report.text.state.refuse");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getExchangeRateTypeName(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 1:
                name = MessageContext.getMessage("report.text.exchange_rate.buy_in");
                break;
            case 2:
                name = MessageContext.getMessage("report.text.exchange_rate.sold");
                break;
            case 3:
                name = MessageContext.getMessage("report.text.exchange_rate.average");
                break;
            case 4:
                name = MessageContext.getMessage("report.text.exchange_rate.reference");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getStatusName(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 0:
                name = MessageContext.getMessage("report.text.status.inactive");
                break;
            case 1:
                name = MessageContext.getMessage("report.text.status.active");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getStatusOffsettingName(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 0:
                name = MessageContext.getMessage("report.text.status.offsetting.inactive");
                break;
            case 1:
                name = MessageContext.getMessage("report.text.status.offsetting.active");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getStatusCancel(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return MessageContext.getMessage("report.text.document.normal");
        }
        switch (value) {
            case 0:
                name = MessageContext.getMessage("report.text.document.adjustment");
                break;
            case 1:
                name = MessageContext.getMessage("report.text.document.cancel");
                break;
            case 2:
                name = MessageContext.getMessage("report.text.document.cancelled");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getStatusCancel(Integer value, Long editFormId) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            if (ObjectUtils.isNotEmpty(editFormId)) {
                return MessageContext.getMessage("report.text.document.adjustment");
            }
            return MessageContext.getMessage("report.text.document.normal");
        }
        switch (value) {
            case 1:
                name = MessageContext.getMessage("report.text.document.cancel");
                break;
            case 2:
                name = MessageContext.getMessage("report.text.document.cancelled");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getClearingStatusName(Integer value) {
        // Trang thai can tru (-1: Tat ca; 0: Dong; 1: Mo)
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        name = switch (value) {
            case 0 -> MessageContext.getMessage("report.text.status.clearing.close");
            case 1 -> MessageContext.getMessage("report.text.status.clearing.open");
            default -> name;
        };
        return name;
    }

    public static String getRecordTypeName(Integer value) {
        // Hach toan (1: No; 2: Co)
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        name = switch (value) {
            case 1 -> MessageContext.getMessage("report.text.debt");
            case 2 -> MessageContext.getMessage("report.text.have");
            default -> name;
        };
        return name;
    }

    public static String getDebitStatusName(Integer value) {
        // Tinh trang no (1: No truoc han; 2: No den han; 3: No qua han)
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        name = switch (value) {
            case 1 -> MessageContext.getMessage("report.text.debt.early");
            case 2 -> MessageContext.getMessage("report.text.debt.due");
            case 3 -> MessageContext.getMessage("report.text.debt.overdue");
            default -> name;
        };
        return name;
    }

    public static String getExplain(String value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case "1":
                name = MessageContext.getMessage("report.text.explain.remainder.first_month");
                break;
            case "2":
                name = MessageContext.getMessage("report.text.explain.total_arising");
                break;
            case "3":
                name = MessageContext.getMessage("report.text.explain.remainder.last_month");
                break;
            default:
                break;
        }
        return name;
    }

    public static String getDateString(Date date) {
        return ObjectUtils.isNotEmpty(date)
                ? DateTimeUtils.formatDate(date, DateTimeUtils.FORMAT_4)
                : null;
    }

}
